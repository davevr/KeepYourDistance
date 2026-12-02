package com.keepyourdistance.game.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.Formats
import com.keepyourdistance.engine.GameState
import com.keepyourdistance.engine.Targets
import com.keepyourdistance.game.AppViewModel
import com.keepyourdistance.game.Experiment
import com.keepyourdistance.game.Screen
import com.keepyourdistance.game.encodeExperiments
import com.keepyourdistance.game.experiments
import com.keepyourdistance.game.game
import com.keepyourdistance.game.setStr
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ResearchScreen(vm: AppViewModel, prefs: Preferences) {
    val kyd = LocalKyd.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val experiments = prefs.experiments()
    var newSize by remember { mutableIntStateOf(12) }
    var showNew by remember { mutableStateOf(false) }
    var showPaste by remember { mutableStateOf(false) }
    var imported by remember { mutableStateOf<Formats.ImportResult?>(null) }
    var deleting by remember { mutableStateOf<Experiment?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) imported = readText(context, uri)?.let { Formats.import(it) }
            ?: Formats.ImportResult(null, null, null, "Could not read that file.")
    }

    fun create(size: Int, name: String, cells: IntArray?) {
        val id = "research:" + UUID.randomUUID().toString().take(8)
        val g = GameState(size, "research", id)
        g.title = name
        cells?.copyInto(g.board.cells)
        val json = g.toJson()
        scope.launch {
            vm.store.edit {
                it.setStr("game:$id", json)
                it.setStr("research", encodeExperiments(listOf(Experiment(id, name, size)) + experiments))
            }
            vm.open(Screen.Game(id))
        }
    }

    ScreenColumn {
        TopBar("Research", onBack = { vm.back() }, subtitle = "Where the answers aren't known yet")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    "For grids of 12 × 12 and larger the best possible highest number is unknown. Published arrangements give upper bounds; " +
                        "a valid board that goes lower would be a candidate discovery. Experiment freely: every board is saved, and can be exported or imported.",
                    color = kyd.muted, fontSize = 14.sp, lineHeight = 20.sp,
                )
            }
            item {
                PrimaryButton("New experiment", Modifier.fillMaxWidth()) { showNew = true }
                VSpace(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuietButton("Import a file", Modifier.weight(1f)) { picker.launch(arrayOf("*/*")) }
                    QuietButton("Paste a grid", Modifier.weight(1f)) { showPaste = true }
                }
            }
            if (experiments.isNotEmpty()) item { Label("Your experiments", Modifier.padding(top = 8.dp)) }
            items(experiments, key = { it.id }) { e ->
                val g = prefs.game(e.id)
                val t = Targets.of(e.size)
                Card(Modifier.fillMaxWidth(), onClick = { vm.open(Screen.Game(e.id)) }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (g != null) MiniBoard(g.size, g.board.cells, Modifier.size(60.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium, color = kyd.ink, maxLines = 1)
                            Text("${e.size} × ${e.size} · ${g?.percent ?: 0}% filled", color = kyd.muted, fontSize = 13.sp)
                            if (g != null && g.highest > 0) {
                                val cmp = if (t.proven) "proven best ${t.value}" else "published ≤ ${t.value}"
                                val state = when {
                                    !g.isComplete -> ""
                                    !t.proven && g.highest < t.value -> " · beats the bound"
                                    g.highest == t.value -> if (t.proven) " · optimal" else " · matches the bound"
                                    else -> " · complete"
                                }
                                Text("Highest ${g.highest} · $cmp$state", color = if (state.isNotEmpty()) kyd.good else kyd.muted, fontSize = 13.sp)
                            }
                        }
                        Box(Modifier.size(44.dp).clip(CircleShape).clickable { deleting = e }.semantics { contentDescription = "Delete experiment" }, contentAlignment = Alignment.Center) {
                            GlyphIcon(Glyph.Close, kyd.muted, size = 18.dp)
                        }
                    }
                }
            }
            item {
                Label("Published results", Modifier.padding(top = 10.dp, bottom = 6.dp))
                Card(Modifier.fillMaxWidth(), padding = 12.dp) {
                    for (n in 10..Targets.MAX_RESEARCH) {
                        val t = Targets.of(n)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("$n × $n", color = kyd.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(if (t.proven) "= ${t.value}" else "${t.lowerBound} … ${t.value}", color = kyd.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(if (t.proven) "proven" else "open", color = if (t.proven) kyd.good else kyd.gold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    VSpace(6.dp)
                    Text(
                        "Source: OEIS A362580 (values to 11 × 11; upper bounds for 12–15 by M. Ehrenstein). Lower bound 11 holds because every larger grid contains a 10 × 10 grid. " +
                            "15 always suffices because the infinite grid needs exactly 15 (Subercaseaux & Heule, 2023).",
                        color = kyd.muted, fontSize = 12.sp, lineHeight = 17.sp,
                    )
                }
            }
        }
    }

    if (showNew) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("New experiment") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuietButton("−", enabled = newSize > 11) { newSize-- }
                        Text("$newSize × $newSize", style = MaterialTheme.typography.headlineSmall, color = kyd.ink)
                        QuietButton("+", enabled = newSize < Targets.MAX_RESEARCH) { newSize++ }
                    }
                    val t = Targets.of(newSize)
                    Text(if (t.proven) "Proven best: ${t.value}" else "Published upper bound: ${t.value}. Open question: can it be done with ${t.value - 1}?",
                        color = kyd.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name (optional)") }, singleLine = true)
                }
            },
            confirmButton = { TextButton({ showNew = false; create(newSize, name.trim().ifEmpty { "Experiment $newSize × $newSize" }, null) }) { Text("Create") } },
            dismissButton = { TextButton({ showNew = false }) { Text("Cancel") } },
        )
    }
    if (showPaste) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPaste = false },
            title = { Text("Paste an arrangement") },
            text = {
                Column {
                    Text("JSON, CSV, or rows of numbers separated by spaces. Use . or 0 for an empty square.", color = kyd.muted, fontSize = 13.sp)
                    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp).padding(top = 8.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp))
                }
            },
            confirmButton = { TextButton({ showPaste = false; imported = Formats.import(text) }) { Text("Check") } },
            dismissButton = { TextButton({ showPaste = false }) { Text("Cancel") } },
        )
    }
    imported?.let { r ->
        val b: Board? = r.board
        val v = r.validation
        Dialog(onDismissRequest = { imported = null }) {
            Column(Modifier.clip(RoundedCornerShape(24.dp)).background(kyd.surface).verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("Import check", style = MaterialTheme.typography.headlineSmall, color = kyd.ink)
                VSpace(8.dp)
                if (b == null || v == null) Text(r.error ?: "Could not import.", color = kyd.danger, fontSize = 14.sp)
                else {
                    MiniBoard(b.size, b.cells, Modifier.size(140.dp).align(Alignment.CenterHorizontally))
                    VSpace(10.dp)
                    Text(Formats.describe(v), color = kyd.ink, fontSize = 14.sp, lineHeight = 20.sp)
                    for (c in v.conflicts.take(4)) {
                        Text("• ${c.value} at ${Board.cellName(b.size, c.a)} and ${Board.cellName(b.size, c.b)} are only ${c.distance} apart.", color = kyd.danger, fontSize = 13.sp)
                    }
                    if (!v.isValid) Text("Only valid arrangements can be opened.", color = kyd.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    if (b.size < 2) Text("The grid is too small.", color = kyd.muted, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                    TextButton({ imported = null }) { Text("Close") }
                    if (b != null && v != null && v.isValid && b.size >= 2) TextButton({
                        imported = null
                        create(b.size, r.name?.take(40)?.ifBlank { null } ?: "Imported ${b.size} × ${b.size}", b.cells)
                    }) { Text("Open as experiment", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
    deleting?.let { e ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete “${e.name}”?") },
            text = { Text("This experiment will be removed from this device.") },
            confirmButton = {
                TextButton({
                    deleting = null
                    scope.launch {
                        vm.store.edit {
                            it.remove(stringPreferencesKey("game:${e.id}"))
                            it.setStr("research", encodeExperiments(experiments.filter { x -> x.id != e.id }))
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
}
