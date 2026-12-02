package com.keepyourdistance.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.GameState
import com.keepyourdistance.engine.Outcome
import com.keepyourdistance.engine.Rules
import com.keepyourdistance.engine.SolveStatus
import com.keepyourdistance.engine.Targets
import com.keepyourdistance.engine.Verdict
import com.keepyourdistance.game.AppViewModel
import com.keepyourdistance.game.Completion
import com.keepyourdistance.game.GameController
import com.keepyourdistance.game.HintUi
import com.keepyourdistance.game.Settings
import com.keepyourdistance.game.settings
import kotlinx.coroutines.delay

@Composable
fun GameScreen(vm: AppViewModel, id: String) {
    val kyd = LocalKyd.current
    val c = remember(id) { vm.controllerFor(id) }
    val prefs by vm.prefs.collectAsState()
    val settings = prefs?.settings() ?: Settings()
    val g = c.game
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(c, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { delay(1000); c.tick() }
        }
    }
    DisposableEffect(c) { onDispose { c.save() } }

    if (g == null) {
        Column(Modifier.fillMaxSize()) {
            TopBar("", onBack = { vm.back() })
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (c.failed) Text("This game could not be opened.", color = kyd.muted)
                else CircularProgressIndicator(color = kyd.accent, strokeWidth = 2.dp)
            }
        }
        return
    }
    var confirmRestart by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val version = c.version // read so that edits recompose this screen
    val counts = remember(version, c.paletteMax, settings.assist) {
        if (!settings.assist) null else IntArray(c.paletteMax + 1).also { out ->
            for (v in 1..c.paletteMax) {
                val z = Rules.exclusionCounts(g.board, v)
                out[v] = g.board.cells.indices.count { g.board.cells[it] == 0 && z[it] == 0 }
            }
        }
    }

    val header: @Composable () -> Unit = {
        TopBar(g.title.ifEmpty { "${g.size} × ${g.size}" }, onBack = { vm.back() }, subtitle = subtitle(c, g)) {
            Text(formatTime(c.elapsed), color = kyd.muted, fontSize = 15.sp, modifier = Modifier.padding(end = 4.dp))
            Box {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable { menu = true }.semantics { contentDescription = "More options" },
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(Glyph.More, kyd.ink) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (settings.assist) "Hide exclusion zones" else "Show exclusion zones") },
                        onClick = { menu = false; vm.set("set.assist", if (settings.assist) "0" else "1") },
                    )
                    DropdownMenuItem(text = { Text("Export or share…") }, onClick = { menu = false; showExport = true })
                    DropdownMenuItem(text = { Text("Restart") }, onClick = { menu = false; confirmRestart = true })
                }
            }
        }
    }
    val board: @Composable (Modifier) -> Unit = { m ->
        BoxWithConstraints(m, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            BoardView(
                size = g.size, cells = g.board.cells, locked = g.locked, version = version,
                selected = c.selected, assist = settings.assist, inspect = c.inspect,
                hintCell = c.hint?.let { h -> if (h.analysis.cell >= 0) h.analysis.cell else h.analysis.culprit } ?: -1,
                flash = c.flash, modifier = Modifier.size(side),
                onTap = c::tap, onLongPress = c::longPress,
            )
        }
    }
    val actions: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            ActionButton(Glyph.Undo, "Undo", enabled = g.canUndo, onClick = c::undo)
            ActionButton(Glyph.Redo, "Redo", enabled = g.canRedo, onClick = c::redo)
            ActionButton(Glyph.Eraser, "Erase", active = c.selected == -1, onClick = { c.select(-1) })
            ActionButton(Glyph.Hint, "Hint", enabled = !g.isComplete, active = c.hint != null || c.hintBusy, onClick = c::requestHint)
            ActionButton(Glyph.Restart, "Restart", enabled = g.filled > g.locked.count { it }, onClick = { confirmRestart = true })
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panel = minOf(maxWidth * 0.46f, 420.dp)
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                board(Modifier.fillMaxHeight().weight(1f).padding(12.dp))
                Column(Modifier.width(panel).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    header()
                    StatsRow(c, g)
                    InfoArea(c, g)
                    PaletteGrid(c, g, counts)
                    VSpace(8.dp)
                    actions()
                    VSpace(8.dp)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                StatsRow(c, g)
                board(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 8.dp))
                InfoArea(c, g)
                PaletteRow(c, g, counts)
                VSpace(6.dp)
                actions()
                VSpace(10.dp)
            }
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Restart?") },
            text = { Text(if (g.locked.any { it }) "Your numbers will be cleared. The puzzle's own numbers stay." else "The board will be cleared and the clock reset.") },
            confirmButton = { TextButton({ confirmRestart = false; c.restart() }) { Text("Restart") } },
            dismissButton = { TextButton({ confirmRestart = false }) { Text("Cancel") } },
        )
    }
    if (showExport) ExportDialog(g.board, g.title) { showExport = false }
    c.completion?.let { done ->
        CompletionDialog(c, g, done, onAgain = { c.restart() }, onDone = { c.completion = null; vm.back() }, onDismiss = { c.completion = null })
    }
}

private fun subtitle(c: GameController, g: GameState): String = when (g.mode) {
    "daily", "puzzle" -> {
        val p = c.puzzle
        val uniq = if (p == null) "" else if (p.unique) " · one solution" else " · several solutions"
        val level = if (p != null && p.unique) "${com.keepyourdistance.engine.Grade.label(p.level)} · " else ""
        "${level}Use 1–${g.maxAllowed}$uniq"
    }
    "research" -> "Research · ${g.size} × ${g.size}"
    "discovery" -> "Find a new optimal arrangement"
    else -> Targets.difficulty(g.size)
}

@Composable
private fun StatsRow(c: GameController, g: GameState) {
    val kyd = LocalKyd.current
    val t = Targets.of(g.size)
    val high = g.highest
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        val goal = if (g.maxAllowed > 0) g.maxAllowed else t.value
        Stat("Highest", if (high == 0) "–" else high.toString(), Modifier.weight(1f),
            color = if (high == 0) kyd.muted else if (high <= goal) kyd.good else kyd.ink)
        if (g.maxAllowed > 0) Stat("Limit", g.maxAllowed.toString(), Modifier.weight(1f))
        else Stat(if (t.proven) "Best possible" else "Best known", if (t.proven) t.value.toString() else "≤ ${t.value}", Modifier.weight(1f))
        Stat("Filled", "${g.percent}%", Modifier.weight(1f))
        Stat("Sum", g.sum.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color = LocalKyd.current.ink) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Label(label)
    }
}

/** The line under the board: hint, feedback about a rejected tap, or the rule for the selected number. */
@Composable
private fun InfoArea(c: GameController, g: GameState) {
    val kyd = LocalKyd.current
    Box(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        val h = c.hint
        val msg = c.message
        when {
            c.hintBusy -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = kyd.accent, strokeWidth = 2.dp)
                Text("  Thinking…", color = kyd.muted, fontSize = 14.sp)
                TextButton(c::dismissHint) { Text("Cancel") }
            }
            h != null -> HintCard(c, g, h)
            msg != null -> Text(msg, color = if (c.flash != null && msg.startsWith("Too close")) kyd.danger else kyd.ink,
                fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            else -> Text(ruleFor(c.selected), color = kyd.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

fun ruleFor(selected: Int): String = when {
    selected == -1 -> "Eraser: tap a number to remove it."
    selected <= 0 -> "Pick a number, then tap a square."
    selected == 1 -> "1s can't touch side by side. Diagonal is fine."
    else -> "${selected}s must be more than $selected steps apart."
}

@Composable
private fun HintCard(c: GameController, g: GameState, h: HintUi) {
    val kyd = LocalKyd.current
    val a = h.analysis
    val n = g.size
    val cap = a.maxValue
    fun name(i: Int) = Board.cellName(n, i)
    val lines = ArrayList<String>()
    var action: String? = null
    var more = false
    when {
        a.status == SolveStatus.UNSATISFIABLE -> {
            lines += "This board can no longer be finished with numbers up to $cap."
            if (a.culprit >= 0) { lines += "The ${g.board.cells[a.culprit]} at ${name(a.culprit)} is in the way."; action = "Remove it" }
            else lines += "Undo a few moves and try another way."
        }
        a.cell < 0 -> lines += "Nothing to suggest here."
        else -> {
            val unknown = a.status == SolveStatus.UNKNOWN
            lines += "Look at ${name(a.cell)}, the highlighted square." + if (unknown) " (The board is too big to check fully in time, so this is local advice only.)" else ""
            if (h.level >= 2) lines += if (a.locallyLegal.isEmpty()) "No number up to $cap fits there right now."
            else "Fits there right now: ${a.locallyLegal.joinToString(", ")}."
            if (h.level >= 3) {
                val dead = a.reports.filter { it.verdict == Verdict.DEAD_END }.map { it.value }
                if (dead.isNotEmpty()) lines += "${dead.joinToString(", ")} would fit, but then the board can't be finished within $cap."
                lines += when {
                    a.forcedValue > 0 -> "So ${name(a.cell)} must be ${a.forcedValue}."
                    a.reports.count { it.verdict == Verdict.POSSIBLE } > 1 ->
                        "Not forced: ${a.reports.filter { it.verdict == Verdict.POSSIBLE }.joinToString(", ") { it.value.toString() }} can each lead to a full board."
                    else -> "I couldn't establish a forced number here."
                }
            }
            if (h.level >= 4) {
                if (a.suggestedValue > 0) { lines += if (unknown) "Only ${a.suggestedValue} fits there." else "A complete board exists with ${a.suggestedValue} there."; action = "Place ${a.suggestedValue}" }
                else lines += "I can't verify a completion from here, so I won't guess."
            }
            more = h.level < 4
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(kyd.surface).border(1.dp, kyd.line, shape).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 2.dp)) {
        for (line in lines.takeLast(2)) Text(line, color = kyd.ink, fontSize = 14.sp, lineHeight = 19.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(c::dismissHint) { Text("Close") }
            if (more) TextButton(c::requestHint) { Text("Tell me more") }
            if (action != null) TextButton(c::applyHint) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun PaletteTile(value: Int, selected: Boolean, count: Int?, onClick: () -> Unit) {
    val kyd = LocalKyd.current
    val numbers = LocalNumberColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.padding(top = if (selected) 0.dp else 4.dp).size(if (selected) 50.dp else 44.dp)
                .clip(shape).background(numbers.tile(value))
                .then(if (selected) Modifier.border(2.5.dp, kyd.ink, shape) else Modifier)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Number $value" + if (selected) ", selected" else "" },
            contentAlignment = Alignment.Center,
        ) {
            Text(value.toString(), color = numbers.onTile(value), fontSize = if (selected) 22.sp else 19.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        }
        if (count != null) Text(
            if (count == 0) "·" else count.toString(), fontSize = 11.sp, lineHeight = 13.sp,
            color = if (count == 0) kyd.line else kyd.muted, modifier = Modifier.semantics { contentDescription = "$count free squares" },
        )
    }
}

@Composable
private fun ExtendTile(onClick: () -> Unit) {
    val kyd = LocalKyd.current
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.width(52.dp).padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier.size(44.dp).clip(shape).border(1.5.dp, kyd.line, shape).clickable(onClick = onClick)
                .semantics { contentDescription = "Add a higher number" },
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(Glyph.Plus, kyd.muted, size = 18.dp) }
    }
}

@Composable
private fun PaletteRow(c: GameController, g: GameState, counts: IntArray?) {
    LazyRow(Modifier.fillMaxWidth().height(68.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items(c.paletteMax) { i ->
            val v = i + 1
            PaletteTile(v, c.selected == v, counts?.getOrNull(v)) { c.select(v) }
        }
        if (g.maxAllowed == 0) item { ExtendTile(c::extendPalette) }
    }
}

@Composable
private fun PaletteGrid(c: GameController, g: GameState, counts: IntArray?) {
    val rows = (c.paletteMax + 1 + 5) / 6
    LazyVerticalGrid(GridCells.Fixed(6), Modifier.fillMaxWidth().height((rows * 68).dp).padding(horizontal = 12.dp), userScrollEnabled = false) {
        items(c.paletteMax) { i ->
            val v = i + 1
            PaletteTile(v, c.selected == v, counts?.getOrNull(v)) { c.select(v) }
        }
        if (g.maxAllowed == 0) item { ExtendTile(c::extendPalette) }
    }
}

@Composable
fun ActionButton(glyph: Glyph, label: String, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    val kyd = LocalKyd.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.width(64.dp).heightIn(min = 52.dp).clip(shape)
            .background(if (active) kyd.accent.copy(alpha = 0.14f) else Color.Transparent)
            .alpha(if (enabled) 1f else 0.32f)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlyphIcon(glyph, if (active) kyd.accent else kyd.ink)
        Text(label, fontSize = 11.sp, color = if (active) kyd.accent else kyd.muted, lineHeight = 14.sp)
    }
}

@Composable
private fun CompletionDialog(c: GameController, g: GameState, done: Completion, onAgain: () -> Unit, onDone: () -> Unit, onDismiss: () -> Unit) {
    val kyd = LocalKyd.current
    val s = done.score
    val t = s.target
    val n = g.size
    val nn = "$n\u00A0×\u00A0$n"
    val puzzle = g.maxAllowed > 0
    val (title, body) = when {
        puzzle -> "Solved" to "Every square filled, nothing higher than ${g.maxAllowed}."
        s.outcome == Outcome.OPTIMAL -> "Optimal" to "Highest number ${s.highest} — proven to be the best possible on a $nn grid."
        s.outcome == Outcome.BEATS_BOUND -> "A candidate discovery" to
            "You filled a $nn grid with nothing higher than ${s.highest}. The best published result is ${t.value}.\n\n" +
            "The app has checked every pair of squares and the board is valid. That makes it a candidate mathematical result, not an established one: it needs independent verification. Use Export in the menu to save it, and consider sending it to the OEIS (sequence A362580)."
        s.outcome == Outcome.MATCHES_BOUND -> "Matches the best known" to
            "Highest number ${s.highest} — equal to the best published result for $nn. Nobody has proved that ${t.value - 1} is impossible."
        t.proven -> "Complete" to "Highest number ${s.highest}. The best possible is ${t.value} — can you get closer?"
        else -> "Complete" to "Highest number ${s.highest}. The best published result is ${t.value}."
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(24.dp)).background(kyd.surface).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!puzzle && t.proven) { Stars(s.stars, size = 30.dp); VSpace(10.dp) }
            Text(title, style = MaterialTheme.typography.headlineMedium, color = kyd.ink, textAlign = TextAlign.Center)
            VSpace(8.dp)
            Text(body, color = kyd.muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            VSpace(16.dp)
            Row(Modifier.fillMaxWidth()) {
                Stat("Highest", s.highest.toString(), Modifier.weight(1f))
                Stat("Sum", s.sum.toString(), Modifier.weight(1f))
                Stat("Time", formatTime(g.elapsedMs), Modifier.weight(1f))
            }
            VSpace(10.dp)
            Row(Modifier.fillMaxWidth()) {
                Stat("Moves", g.moves.toString(), Modifier.weight(1f))
                Stat("Undos", g.undoCount.toString(), Modifier.weight(1f))
                Stat("Hints", g.hintsUsed.toString(), Modifier.weight(1f))
            }
            val notes = ArrayList<String>()
            if (done.newBest && done.previousBest != null) notes += "New personal best (was ${done.previousBest.highest}, sum ${done.previousBest.sum})."
            else if (done.newBest && !puzzle) notes += "First finish on this grid — that's your personal best."
            when (done.discoveryNew) {
                true -> notes += "New arrangement collected: ${done.discoveryCount}" +
                    (com.keepyourdistance.engine.Discovery.totalFor(n)?.let { " of $it" } ?: "") + " for $n × $n."
                false -> notes += "You already have this arrangement (turned or mirrored boards count as the same)."
                null -> {}
            }
            if (notes.isNotEmpty()) {
                VSpace(14.dp)
                for (note in notes) Text(note, color = kyd.accent, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
            }
            VSpace(20.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuietButton("Play again", onClick = onAgain)
                PrimaryButton("Done", onClick = onDone)
            }
            TextButton(onDismiss) { Text("Look at the board") }
        }
    }
}
