package com.keepyourdistance.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.Discovery
import com.keepyourdistance.engine.GameState
import com.keepyourdistance.engine.Generator
import com.keepyourdistance.engine.HintAnalysis
import com.keepyourdistance.engine.Hints
import com.keepyourdistance.engine.PlaceResult
import com.keepyourdistance.engine.Puzzle
import com.keepyourdistance.engine.Rules
import com.keepyourdistance.engine.Score
import com.keepyourdistance.engine.Scoring
import com.keepyourdistance.engine.SolveLimits
import com.keepyourdistance.engine.Target
import com.keepyourdistance.engine.Targets
import com.keepyourdistance.game.ui.Flash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class HintUi(val analysis: HintAnalysis, val level: Int, val version: Int)

class Completion(
    val score: Score,
    val newBest: Boolean,
    val previousBest: Record?,
    /** Discovery: true = a new arrangement, false = seen before, null = not applicable. */
    val discoveryNew: Boolean?,
    val discoveryCount: Int,
)

/** Game logic behind the game screen: owns one [GameState], autosaves, runs hints off the main thread. */
class GameController(val id: String, private val vm: AppViewModel) {
    var game by mutableStateOf<GameState?>(null)
        private set
    var version by mutableIntStateOf(0)
        private set
    var selected by mutableIntStateOf(1)
    var paletteMax by mutableIntStateOf(4)
        private set
    var inspect by mutableIntStateOf(-1)
    var flash by mutableStateOf<Flash?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var hint by mutableStateOf<HintUi?>(null)
        private set
    var hintBusy by mutableStateOf(false)
        private set
    var completion by mutableStateOf<Completion?>(null)
    var elapsed by mutableLongStateOf(0L)
        private set
    var puzzle by mutableStateOf<Puzzle?>(null)
        private set
    var failed by mutableStateOf(false)
        private set

    private val scope = vm.viewModelScope
    private var hintJob: Job? = null

    val target: Target? get() = game?.let { Targets.of(it.size) }
    val capped: Boolean get() = (game?.maxAllowed ?: 0) > 0

    /** The limit hints reason about: the puzzle's limit, else the target (or what is already on the board). */
    private fun hintCap(g: GameState): Int = if (g.maxAllowed > 0) g.maxAllowed else maxOf(Targets.of(g.size).value, g.highest)

    fun load() {
        scope.launch {
            val prefs = vm.store.data.first()
            val loaded = withContext(Dispatchers.Default) {
                val p = puzzleFor(id)
                val g = prefs.game(id) ?: create(id, p)
                g to p
            }
            val g = loaded.first
            if (g == null) { failed = true; return@launch }
            puzzle = loaded.second
            paletteMax = if (g.maxAllowed > 0) g.maxAllowed else (maxOf(Targets.of(g.size).value, g.highest) + 1).coerceAtMost(62)
            elapsed = g.elapsedMs
            game = g
            if (g.isComplete) message = "Solved. Tap Restart to play this one again."
        }
    }

    private fun puzzleFor(id: String): Puzzle? = when {
        id.startsWith("daily:") -> Generator.daily(id.substringAfter(':').toLong())
        id.startsWith("puzzle:") -> vm.puzzles.firstOrNull { it.id == id.substringAfter(':') }
        else -> null
    }

    private fun create(id: String, p: Puzzle?): GameState? {
        val arg = id.substringAfter(':')
        return when (id.substringBefore(':')) {
            "classic" -> GameState(arg.toInt(), "classic", id).apply { title = "Classic ${arg} × ${arg}" }
            "discovery" -> GameState(arg.toInt(), "discovery", id).apply { title = "Discovery ${arg} × ${arg}" }
            "daily" -> p?.let {
                GameState(it.size, "daily", id, it.maxValue, it.givens).apply {
                    title = LocalDate.ofEpochDay(arg.toLong()).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
                }
            }
            "puzzle" -> p?.let {
                GameState(it.size, "puzzle", id, it.maxValue, it.givens).apply { title = "Puzzle ${it.id.removePrefix("p").trimStart('0')}" }
            }
            else -> null // research games are always created (and saved) by the Research screen
        }
    }

    fun save() {
        val g = game ?: return
        g.elapsedMs = elapsed
        val json = g.toJson() // serialise now, on the main thread; only the write is async
        val gid = g.id
        scope.launch { vm.store.edit { it.setStr("game:$gid", json); it.setStr("last", gid) } }
    }

    /** Called once a second while the game screen is visible. */
    fun tick() {
        val g = game ?: return
        if (g.completedAt == 0L && !g.isComplete) elapsed += 1000
    }

    private fun changed() {
        version++
        hintJob?.cancel(); hintBusy = false
        hint = null
        save()
    }

    fun select(value: Int) {
        // Tapping the current choice again clears it, hiding its zones and highlights.
        selected = if (selected == value) 0 else value
        inspect = -1
        message = null
    }

    fun extendPalette() {
        val g = game ?: return
        if (paletteMax < minOf(62, maxOf(g.size * g.size, 4))) paletteMax++
        selected = paletteMax
    }

    fun tap(index: Int) {
        val g = game ?: return
        inspect = -1
        val result = when {
            selected == -1 -> g.erase(index)
            selected <= 0 -> PlaceResult.Unchanged
            g.board.cells[index] == selected -> g.erase(index) // tapping a number with itself removes it
            else -> g.place(index, selected)
        }
        when (result) {
            is PlaceResult.Placed -> {
                message = null
                flash = null
                if (g.board.cells[index] == 0) vm.feedback.erase() else vm.feedback.place(selected)
                changed()
                if (g.isComplete) onComplete(g)
            }
            is PlaceResult.Illegal -> {
                flash = Flash(index, result.conflicts, System.nanoTime())
                val first = Rules.explain(g.size, index, result.conflicts[0], selected)
                message = if (result.conflicts.size > 1) "$first (${result.conflicts.size - 1} more too close.)" else first
                vm.feedback.error()
            }
            PlaceResult.Locked -> { message = "That square is part of the puzzle and can't be changed."; vm.feedback.error() }
            PlaceResult.AboveLimit -> message = "This puzzle only allows numbers up to ${g.maxAllowed}."
            PlaceResult.Unchanged -> if (selected == 0) message = "Pick a number below, then tap a square."
        }
    }

    /** Long-press: inspect a placed number (shows its own exclusion zone) and pick it up as the selection. */
    fun longPress(index: Int) {
        val g = game ?: return
        val v = g.board.cells[index]
        if (v == 0) return
        if (inspect == index) { inspect = -1; return }
        inspect = index
        if (v <= paletteMax) selected = v
        val reach = if (v == 1) "1 step" else "$v steps"
        message = "This $v keeps other ${v}s more than $reach away."
    }

    fun undo() { if (game?.undo() == true) { message = null; completion = null; changed() } }
    fun redo() { val g = game ?: return; if (g.redo()) { changed(); if (g.isComplete) onComplete(g) } }

    fun restart() {
        val g = game ?: return
        g.restart()
        elapsed = 0
        completion = null
        message = null
        inspect = -1
        changed()
    }

    private fun onComplete(g: GameState) {
        val score = Scoring.score(g.board) ?: return // never award an incomplete or invalid board
        g.completedAt = System.currentTimeMillis()
        g.elapsedMs = elapsed
        vm.feedback.complete()
        val json = g.toJson()
        scope.launch {
            val prefs = vm.store.data.first()
            val recordKey = when (g.mode) {
                "research" -> "research:${g.size}"
                "daily", "puzzle" -> g.id
                else -> "classic:${g.size}"
            }
            val mine = Record(score.highest, score.sum, elapsed, if (score.target.proven) score.stars else 0)
            val old = prefs.record(recordKey)
            val better = old == null || Scoring.better(mine.highest, mine.sum, mine.timeMs, old.highest, old.sum, old.timeMs)
            var discNew: Boolean? = null
            var discCount = 0
            val key = if (g.mode == "classic" || g.mode == "discovery") Discovery.keyFor(g.board) else null
            val known = prefs.discovered(g.size)
            if (key != null && g.size in Discovery.sizes) {
                discNew = key !in known
                discCount = known.size + if (discNew) 1 else 0
            }
            vm.store.edit {
                if (better) it.setStr("rec:$recordKey", mine.encode())
                if (g.mode == "daily" || g.mode == "puzzle") {
                    val prev = Record.decode(prefs.str("done:${g.id}"))
                    if (prev == null || mine.timeMs < prev.timeMs) it.setStr("done:${g.id}", mine.encode())
                }
                if (discNew == true) it.setStr("disc:${g.size}", (known + key!!).joinToString("|"))
                it.setStr("game:${g.id}", json)
            }
            completion = Completion(score, better, old, discNew, discCount)
        }
    }

    // ---- hints ----

    fun requestHint() {
        val g = game ?: return
        if (g.isComplete || hintBusy) return
        val h = hint
        if (h != null && h.version == version) {
            if (h.level < 4 && h.analysis.cell >= 0) {
                hint = HintUi(h.analysis, h.level + 1, version)
                g.hintsUsed++
                save()
            }
            return
        }
        hintBusy = true
        message = null
        inspect = -1
        val board = g.board.copy()
        val locked = g.locked.copyOf()
        val cap = hintCap(g)
        val recent = g.recentCells()
        val v = version
        hintJob = scope.launch {
            val a = withContext(Dispatchers.Default) {
                val job = coroutineContext[Job]
                val stop = { job?.isActive == false }
                Hints.analyze(
                    board, locked, cap, SolveLimits(timeoutMs = 1500, cancelled = stop),
                    valueLimits = SolveLimits(timeoutMs = 350, cancelled = stop), culpritOrder = recent,
                )
            }
            if (v == version) {
                hintBusy = false
                hint = HintUi(a, 1, v)
                g.hintsUsed++
                save()
            }
        }
    }

    fun dismissHint() { hintJob?.cancel(); hintBusy = false; hint = null }

    fun applyHint() {
        val h = hint ?: return
        val a = h.analysis
        if (a.cell >= 0 && a.suggestedValue > 0) {
            selected = a.suggestedValue
            tap(a.cell)
        } else if (a.culprit >= 0) {
            val keep = selected
            selected = -1
            tap(a.culprit)
            selected = keep
        }
    }

    fun hintCapNow(): Int = game?.let { hintCap(it) } ?: 0

    fun board(): Board? = game?.board
}
