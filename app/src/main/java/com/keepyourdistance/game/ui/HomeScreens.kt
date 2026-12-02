package com.keepyourdistance.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import com.keepyourdistance.engine.Discovery
import com.keepyourdistance.engine.Grade
import com.keepyourdistance.engine.Targets
import com.keepyourdistance.game.AppViewModel
import com.keepyourdistance.game.Screen
import com.keepyourdistance.game.discovered
import com.keepyourdistance.game.done
import com.keepyourdistance.game.game
import com.keepyourdistance.game.record
import com.keepyourdistance.game.settings
import com.keepyourdistance.game.str
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ScreenColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) { content() }
    }
}

@Composable
fun HomeScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    val last = prefs.str("last")?.let { prefs.game(it) }?.takeIf { !it.isComplete && it.filled > it.locked.count { l -> l } }
    val today = remember { LocalDate.now() }
    val dailyDone = prefs.done("daily:${today.toEpochDay()}") != null
    val puzzlesDone = vm.puzzles.count { prefs.done("puzzle:${it.id}") != null }
    val stars = (2..11).sumOf { prefs.record("classic:$it")?.stars ?: 0 }
    val found = Discovery.sizes.sumOf { prefs.discovered(it).size }
    ScreenColumn {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            VSpace(28.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Keep Your\nDistance", style = MaterialTheme.typography.displaySmall, color = kyd.ink)
                    VSpace(6.dp)
                    Text("Fill the grid. Keep equal numbers apart.\nUse the lowest numbers you can.", color = kyd.muted, fontSize = 15.sp, lineHeight = 21.sp)
                }
                MiniBoard(4, intArrayOf(1, 2, 1, 3, 3, 1, 4, 1, 1, 5, 1, 2, 2, 1, 3, 1), Modifier.size(92.dp))
            }
            VSpace(22.dp)
            if (last != null) {
                Card(onClick = { vm.open(Screen.Game(last.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiniBoard(last.size, last.board.cells, Modifier.size(56.dp))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Label("Continue")
                            Text(last.title.ifEmpty { "${last.size} × ${last.size}" }, style = MaterialTheme.typography.titleMedium, color = kyd.ink)
                            Text("${last.percent}% filled · ${formatTime(last.elapsedMs)}", color = kyd.muted, fontSize = 13.sp)
                        }
                        GlyphIcon(Glyph.Chevron, kyd.muted)
                    }
                }
                VSpace(12.dp)
            }
            if (!prefs.settings().tutorialDone) {
                ModeRow("How to play", "A two-minute interactive introduction", "Start here") { vm.open(Screen.Tutorial) }
            }
            ModeRow("Classic", "Empty grids from 2 × 2 to 15 × 15", if (stars > 0) "$stars ★" else null) { vm.open(Screen.Classic) }
            ModeRow("Daily challenge", today.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), if (dailyDone) "Done" else "New") { vm.open(Screen.Daily) }
            ModeRow("Puzzles", "Some numbers are fixed. Finish the grid.", "$puzzlesDone / ${vm.puzzles.size}") { vm.open(Screen.Puzzles) }
            ModeRow("Discovery", "Collect every different optimal arrangement", if (found > 0) "$found found" else null) { vm.open(Screen.Discovery) }
            ModeRow("Research", "Large grids, open questions, import and export", null) { vm.open(Screen.Research) }
            VSpace(8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (prefs.settings().tutorialDone) QuietButton("How to play", Modifier.weight(1f)) { vm.open(Screen.Tutorial) }
                QuietButton("The mathematics", Modifier.weight(1f)) { vm.open(Screen.Learn) }
                QuietButton("Settings", Modifier.weight(1f)) { vm.open(Screen.Settings) }
            }
            VSpace(28.dp)
        }
    }
}

@Composable
private fun ModeRow(title: String, subtitle: String, badge: String?, onClick: () -> Unit) {
    val kyd = LocalKyd.current
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = kyd.ink)
                Text(subtitle, color = kyd.muted, fontSize = 14.sp, lineHeight = 19.sp)
            }
            if (badge != null) Text(badge, color = kyd.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
            GlyphIcon(Glyph.Chevron, kyd.muted)
        }
    }
}

@Composable
fun ClassicScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    ScreenColumn {
        TopBar("Classic", onBack = { vm.back() }, subtitle = "Fill an empty grid. Lower is better.")
        LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items((Targets.MIN_SIZE..Targets.MAX_CLASSIC).toList()) { n ->
                val t = Targets.of(n)
                val rec = prefs.record("classic:$n")
                val saved = prefs.game("classic:$n")
                Card(onClick = { vm.open(Screen.Game("classic:$n")) }, padding = 14.dp) {
                    Label(Targets.difficulty(n))
                    Text("$n × $n", style = MaterialTheme.typography.headlineSmall, color = kyd.ink)
                    Text(if (t.proven) "Best possible: ${t.value}" else "Best known: ≤ ${t.value}", color = kyd.muted, fontSize = 13.sp)
                    VSpace(8.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (rec != null) {
                            if (t.proven) Stars(rec.stars) else Text(
                                if (rec.highest < t.value) "Beat the bound" else if (rec.highest == t.value) "Matched" else "Finished",
                                color = kyd.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            )
                            Text("  best ${rec.highest}", color = kyd.muted, fontSize = 12.sp)
                        } else if (saved != null && saved.filled > 0 && !saved.isComplete) {
                            Text("In progress · ${saved.percent}%", color = kyd.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        } else Text("Not played", color = kyd.line, fontSize = 12.sp)
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "“Best possible” values are proven minimums. “Best known” values (12 × 12 and up) are published upper bounds: nobody knows yet whether they can be beaten.",
                    color = kyd.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(4.dp),
                )
            }
        }
    }
}

@Composable
fun DailyScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    val today = remember { LocalDate.now() }
    val fmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()) }
    ScreenColumn {
        TopBar("Daily challenge", onBack = { vm.back() }, subtitle = "One new grid every day, made on your phone")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items((0L until 60L).toList()) { back ->
                val date = today.minusDays(back)
                val id = "daily:${date.toEpochDay()}"
                val done = prefs.done(id)
                val (size, unique) = com.keepyourdistance.engine.Generator.dailyShape(date.toEpochDay())
                val open = !unique
                Card(Modifier.fillMaxWidth(), onClick = { vm.open(Screen.Game(id)) }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            if (back == 0L) Label("Today")
                            Text(date.format(fmt), style = MaterialTheme.typography.titleMedium, color = kyd.ink)
                            Text("$size × $size · " + if (open) "several solutions allowed" else "one verified solution", color = kyd.muted, fontSize = 13.sp)
                        }
                        if (done != null) {
                            GlyphIcon(Glyph.Check, kyd.good, size = 18.dp)
                            Text(" ${formatTime(done.timeMs)}", color = kyd.good, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        } else if (prefs.str("game:$id") != null) Text("In progress", color = kyd.accent, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        GlyphIcon(Glyph.Chevron, kyd.muted)
                    }
                }
            }
        }
    }
}

@Composable
fun PuzzlesScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    val numbers = LocalNumberColors.current
    ScreenColumn {
        TopBar("Puzzles", onBack = { vm.back() }, subtitle = "Each has exactly one solution")
        LazyVerticalGrid(GridCells.Adaptive(76.dp), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (level in 1..4) {
                val list = vm.puzzles.filter { it.level == level }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = if (level == 1) 0.dp else 12.dp, bottom = 2.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(Grade.label(level), style = MaterialTheme.typography.titleLarge, color = kyd.ink, modifier = Modifier.weight(1f))
                            Text("${list.count { prefs.done("puzzle:${it.id}") != null }} / ${list.size}", color = kyd.muted, fontSize = 13.sp)
                        }
                        Text(
                            when (level) {
                                1 -> "Every step is forced: some square always has only one number that fits."
                                2 -> "Now and then you must look one move ahead."
                                3 -> "Several what-if eliminations are needed."
                                else -> "Needs deeper lookahead. Bring patience."
                            }, color = kyd.muted, fontSize = 13.sp, lineHeight = 18.sp,
                        )
                    }
                }
                items(list) { p ->
                    val id = "puzzle:${p.id}"
                    val done = prefs.done(id) != null
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.clip(shape).background(kyd.surface).border(1.dp, if (done) kyd.good.copy(alpha = 0.6f) else kyd.line, shape)
                            .clickable { vm.open(Screen.Game(id)) }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MiniBoard(p.size, prefs.game(id)?.board?.cells ?: p.givens, Modifier.fillMaxWidth().aspectRatio(1f))
                        VSpace(4.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (done) GlyphIcon(Glyph.Check, kyd.good, size = 12.dp)
                            Text(" ${p.size}×${p.size} · 1–${p.maxValue}", color = kyd.muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiscoveryScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    ScreenColumn {
        TopBar("Discovery", onBack = { vm.back() }, subtitle = "How many truly different best boards are there?")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    "Finish a grid with the best possible highest number and the arrangement joins your collection. " +
                        "Boards that are just turned or mirrored copies count once. Swapping numbers is not allowed to count as the same: a 2 and a 3 obey different rules.",
                    color = kyd.muted, fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
            items(Discovery.sizes.toList()) { n ->
                val found = prefs.discovered(n)
                val total = Discovery.totalFor(n)
                Card(Modifier.fillMaxWidth(), onClick = { vm.open(Screen.Collection(n)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("$n × $n", style = MaterialTheme.typography.headlineSmall, color = kyd.ink)
                            Text("Highest number ${Targets.of(n).value}", color = kyd.muted, fontSize = 13.sp)
                            VSpace(4.dp)
                            Text(
                                if (total != null) "${found.size} of $total found" else "${found.size} found · total unknown",
                                color = if (total != null && found.size == total) kyd.good else kyd.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        found.lastOrNull()?.let { key ->
                            MiniBoard(n, key.split(",").map { it.toInt() }.toIntArray(), Modifier.size(64.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        GlyphIcon(Glyph.Chevron, kyd.muted)
                    }
                }
            }
            item {
                Text(
                    "Totals come from exhaustive computer enumeration during development (1, 1, 2, 532 and 7,751 for 2 × 2 to 6 × 6). " +
                        "For 7 × 7 nobody has counted, so no total is shown.",
                    color = kyd.muted, fontSize = 13.sp, lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
fun CollectionScreen(vm: AppViewModel, prefs: Preferences, n: Int) {
    val kyd = LocalKyd.current
    val found = prefs.discovered(n)
    val total = Discovery.totalFor(n)
    ScreenColumn {
        TopBar("$n × $n arrangements", onBack = { vm.back() },
            subtitle = if (total != null) "${found.size} of $total discovered" else "${found.size} discovered")
        LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.weight(1f), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(found.reversed()) { key ->
                MiniBoard(n, remember(key) { key.split(",").map { it.toInt() }.toIntArray() }, Modifier.fillMaxWidth().aspectRatio(1f))
            }
            if (found.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Nothing here yet. Finish this grid using nothing higher than ${Targets.of(n).value}.", color = kyd.muted, fontSize = 14.sp)
            }
            if (total != null && found.size < total) items((0 until minOf(total - found.size, 12)).toList()) {
                val shape = RoundedCornerShape(12.dp)
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).border(1.5.dp, kyd.line, shape), contentAlignment = Alignment.Center) {
                    Text("?", color = kyd.line, fontSize = 24.sp, fontFamily = Serif)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val saved = prefs.game("discovery:$n")
            PrimaryButton(if (saved != null && saved.filled > 0 && !saved.isComplete) "Continue searching" else "Search for a new one", Modifier.fillMaxWidth()) {
                vm.open(Screen.Game("discovery:$n"))
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    val s = prefs.settings()
    ScreenColumn {
        TopBar("Settings", onBack = { vm.back() })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Label("Appearance", Modifier.padding(vertical = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, name) in listOf("System", "Light", "Dark").withIndex()) {
                    if (s.theme == i) PrimaryButton(name, Modifier.weight(1f)) {} else QuietButton(name, Modifier.weight(1f)) { vm.set("set.theme", i.toString()) }
                }
            }
            VSpace(12.dp)
            Toggle("Colour-blind friendly palette", "Okabe–Ito colours. Digits are always shown, so colour is never the only cue.", s.colorBlind) { vm.set("set.cb", if (it) "1" else "0") }
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val numbers = LocalNumberColors.current
                for (v in 1..10) Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(numbers.tile(v)), contentAlignment = Alignment.Center) {
                    Text(v.toString(), color = numbers.onTile(v), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            Label("Play", Modifier.padding(top = 16.dp, bottom = 8.dp))
            Toggle("Show exclusion zones", "Shade the squares where the selected number can't go. Turn off for a harder, unassisted game.", s.assist) { vm.set("set.assist", if (it) "1" else "0") }
            Toggle("Haptic feedback", "A light tick when placing, a firmer one when a move is rejected.", s.haptics) { vm.set("set.haptics", if (it) "1" else "0") }
            Toggle("Sound effects", "Soft tones; each number has its own pitch.", s.sound) { vm.set("set.sound", if (it) "1" else "0") }
            Label("About", Modifier.padding(top = 16.dp, bottom = 8.dp))
            Text(
                "Keep Your Distance 1.0. Works fully offline. No ads, no accounts, no tracking, no permissions. Your progress is stored only on this device.",
                color = kyd.muted, fontSize = 14.sp, lineHeight = 20.sp,
            )
            VSpace(24.dp)
        }
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val kyd = LocalKyd.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = kyd.ink, fontSize = 16.sp)
            Text(subtitle, color = kyd.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Switch(checked, onChange)
    }
}
