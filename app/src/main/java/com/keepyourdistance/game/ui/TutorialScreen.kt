package com.keepyourdistance.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.GameState
import com.keepyourdistance.engine.Geometry
import com.keepyourdistance.engine.PlaceResult
import com.keepyourdistance.engine.Rules
import com.keepyourdistance.game.AppViewModel
import com.keepyourdistance.game.Screen

private class Step(
    val title: String,
    val text: String,
    val size: Int,
    val preset: Map<Int, Int> = emptyMap(),
    val numbers: IntRange,
    /** Square whose step-distances are shown as small figures, or -1. */
    val distancesFrom: Int = -1,
    val example: String? = null,
    val done: (GameState, Int) -> Boolean,
    val after: (GameState) -> String,
)

private val steps = listOf(
    Step(
        "Give them space", "Tap a square to place a 1. Then place a second 1 that doesn't touch the first.",
        size = 3, numbers = 1..1,
        done = { g, _ -> g.board.cells.count { it == 1 } >= 2 },
        after = { "Good. Two 1s may sit corner to corner, just not side by side." },
    ),
    Step(
        "Too close", "Now try it the wrong way: tap a square right next to a 1.",
        size = 3, preset = mapOf(0 to 1, 4 to 1), numbers = 1..1,
        done = { _, rejected -> rejected >= 1 },
        after = { "Blocked. The striped squares show where a 1 can't go. The dots mark squares that are free." },
    ),
    Step(
        "Bigger numbers need more room", "Here is a 2. The striped diamond around it is off limits for other 2s. Place another 2 on a free square.",
        size = 5, preset = mapOf(12 to 2), numbers = 2..2,
        done = { g, _ -> g.board.cells.count { it == 2 } >= 2 },
        after = { "Right. Two 2s must be more than 2 steps apart." },
    ),
    Step(
        "Counting steps", "Distance is counted in steps: across and up or down, never diagonally. The small figures count the steps from the 3. Place another 3 at least 4 steps away.",
        size = 5, preset = mapOf(0 to 3), numbers = 3..3, distancesFrom = 0,
        done = { g, _ -> g.board.cells.count { it == 3 } >= 2 },
        after = { "That's the whole rule: two equal numbers K must be more than K steps apart." },
    ),
    Step(
        "Fill a grid", "Fill all four squares. Different numbers never get in each other's way — only equal ones do.",
        size = 2, numbers = 1..4,
        done = { g, _ -> g.isComplete },
        after = { g -> if (g.highest <= 3) "Highest number 3 — that is the best possible for 2 × 2." else "Filled! It can also be done with nothing higher than 3. Tap a square to change it, or move on." },
    ),
    Step(
        "Four is enough", "Fill this 3 × 3 grid using only 1, 2, 3 and 4. Tip: start with as many 1s as you can.",
        size = 3, numbers = 1..4, example = "2 1 3\n1 4 1\n3 1 2",
        done = { g, _ -> g.isComplete },
        after = { "An optimal board. No one can fill 3 × 3 with less than 4." },
    ),
)

/** A short, hands-on introduction. Each step is a tiny real board. */
@Composable
fun TutorialScreen(vm: AppViewModel) {
    val kyd = LocalKyd.current
    var index by remember { mutableIntStateOf(0) }
    var version by remember { mutableIntStateOf(0) }
    var rejected by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(1) }
    var flash by remember { mutableStateOf<Flash?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val step = steps.getOrNull(index)
    val game = remember(index) {
        step?.let { s ->
            GameState(s.size, "tutorial", "tutorial", maxAllowed = s.numbers.last).also { g ->
                s.preset.forEach { (i, v) -> g.board.cells[i] = v; g.locked[i] = true }
            }
        }
    }

    fun finish(next: Screen?) {
        vm.set("set.tutorial", "1")
        vm.back()
        if (next != null) vm.open(next)
    }

    ScreenColumn {
        TopBar("How to play", onBack = { vm.back() }) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(end = 12.dp)) {
                for (i in 0..steps.size) Box(Modifier.size(7.dp).clip(CircleShape).background(if (i <= index) kyd.accent else kyd.line))
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (step == null || game == null) {
                VSpace(12.dp)
                Text("The goal", style = MaterialTheme.typography.headlineMedium, color = kyd.ink)
                VSpace(10.dp)
                Text(
                    "Fill every square while keeping your highest number as low as you can.",
                    color = kyd.ink, fontSize = 17.sp, lineHeight = 25.sp, textAlign = TextAlign.Center,
                )
                VSpace(18.dp)
                MiniBoard(4, Board.parse("1 2 1 3\n3 1 4 1\n1 5 1 2\n2 1 3 1").cells, Modifier.size(180.dp))
                VSpace(18.dp)
                Text(
                    "This 4 × 4 board uses nothing higher than 5, and that can't be beaten. Every grid size has its own best value. " +
                        "For the largest grids nobody knows it yet.\n\nIn a game: pick a number, tap a square. Tap a number again to remove it. Press and hold a number to see the space it claims. Pinch to zoom on big boards.",
                    color = kyd.muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
                )
                VSpace(22.dp)
                PrimaryButton("Play Classic", Modifier.fillMaxWidth()) { finish(Screen.Classic) }
                VSpace(8.dp)
                QuietButton("Back to the menu", Modifier.fillMaxWidth()) { finish(null) }
                VSpace(20.dp)
                return@Column
            }
            val v = version
            val done = step.done(game, rejected)
            if (selected !in step.numbers) selected = step.numbers.first
            VSpace(4.dp)
            Text(step.title, style = MaterialTheme.typography.headlineMedium, color = kyd.ink, textAlign = TextAlign.Center)
            VSpace(8.dp)
            Text(step.text, color = kyd.ink, fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center, modifier = Modifier.heightIn(min = 70.dp))
            VSpace(10.dp)
            val labels = remember(index) {
                if (step.distancesFrom < 0) null else IntArray(step.size * step.size) { Geometry.distance(step.size, step.distancesFrom, it) }
            }
            BoardView(
                size = step.size, cells = game.board.cells, locked = game.locked, version = v, selected = selected, assist = true,
                flash = flash, labels = labels, zoomable = false,
                modifier = Modifier.widthIn(max = if (step.size <= 3) 250.dp else 320.dp).fillMaxWidth(),
                onTap = { i ->
                    val r = if (game.board.cells[i] == selected) game.erase(i) else game.place(i, selected)
                    when (r) {
                        is PlaceResult.Illegal -> {
                            rejected++
                            flash = Flash(i, r.conflicts, System.nanoTime())
                            message = Rules.explain(step.size, i, r.conflicts[0], selected)
                            vm.feedback.error()
                        }
                        is PlaceResult.Placed -> { message = null; flash = null; vm.feedback.place(selected) }
                        PlaceResult.Locked -> message = "That one stays where it is."
                        else -> {}
                    }
                    version++
                },
            )
            VSpace(10.dp)
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (done) step.after(game) else message ?: ruleFor(selected),
                    color = if (done) kyd.good else if (message != null) kyd.danger else kyd.muted,
                    fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
                )
            }
            if (step.numbers.count() > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (n in step.numbers) PaletteTile(n, selected == n, null) { selected = n; message = null }
                }
                VSpace(4.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionButton(Glyph.Undo, "Undo", enabled = game.canUndo) { game.undo(); message = null; version++ }
                    ActionButton(Glyph.Restart, "Clear", enabled = game.filled > 0) { game.restart(); message = null; version++ }
                    if (step.example != null) ActionButton(Glyph.Hint, "Show me") {
                        game.restart()
                        Board.parse(step.example).cells.forEachIndexed { i, x -> game.place(i, x) }
                        message = null; version++
                    }
                }
            }
            VSpace(14.dp)
            PrimaryButton(if (index == steps.lastIndex) "Finish" else "Next", Modifier.fillMaxWidth(), enabled = done) {
                index++; rejected = 0; flash = null; message = null; version++
            }
            VSpace(6.dp)
            QuietButton("Skip the introduction", Modifier.fillMaxWidth()) { finish(null) }
            VSpace(20.dp)
        }
    }
}
