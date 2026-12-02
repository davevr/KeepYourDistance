package com.keepyourdistance.game.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.Formats
import com.keepyourdistance.engine.Rules
import java.io.ByteArrayOutputStream

/** Renders a board to a shareable image (always in the light palette, for print and papers). */
fun renderBoardBitmap(board: Board, title: String, colorBlind: Boolean): Bitmap {
    val n = board.size
    val side = 1440
    val margin = 60f
    val footer = 130
    val bmp = Bitmap.createBitmap(side, side + footer, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(LightColors.bg.toArgb())
    val numbers = NumberColors(false, colorBlind)
    val cs = (side - 2 * margin) / n
    val gap = cs * 0.045f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    for (i in 0 until n * n) {
        val v = board.cells[i]
        val x = margin + i % n * cs
        val y = margin + i / n * cs
        fill.color = if (v == 0) LightColors.cellEmpty.toArgb() else numbers.tile(v).toArgb()
        canvas.drawRoundRect(RectF(x + gap, y + gap, x + cs - gap, y + cs - gap), cs * 0.17f, cs * 0.17f, fill)
        if (v != 0) {
            text.color = numbers.onTile(v).toArgb()
            text.textSize = cs * (if (v >= 10) 0.40f else 0.46f)
            canvas.drawText(v.toString(), x + cs / 2, y + cs / 2 - (text.descent() + text.ascent()) / 2, text)
        }
    }
    val v = Rules.validate(board)
    text.color = LightColors.ink.toArgb(); text.textSize = 40f; text.textAlign = Paint.Align.LEFT
    text.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    canvas.drawText("Keep Your Distance — ${title.ifEmpty { "$n × $n" }}", margin, side + 20f, text)
    text.color = LightColors.muted.toArgb(); text.textSize = 32f; text.typeface = Typeface.DEFAULT
    val state = if (v.isComplete) "complete, valid" else if (v.isValid) "valid, ${v.emptyCount} empty" else "INVALID"
    canvas.drawText("$n × $n · highest ${v.highest} · sum ${v.sum} · $state", margin, side + 72f, text)
    return bmp
}

fun copyToClipboard(context: Context, label: String, text: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

fun readText(context: Context, uri: Uri): String? = try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().take(2_000_000).toByteArray().toString(Charsets.UTF_8) }
} catch (e: Exception) {
    null
}

/** Export as JSON, CSV, plain text or PNG through the system "save file" picker (no storage permission needed). */
@Composable
fun ExportDialog(board: Board, title: String, onClose: () -> Unit) {
    val kyd = LocalKyd.current
    val context = LocalContext.current
    val colorBlind = false
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    fun write(uri: Uri?) {
        val bytes = pending
        if (uri == null || bytes == null) return
        status = try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            "Saved."
        } catch (e: Exception) {
            "Could not save the file."
        }
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { write(it) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { write(it) }
    val txt = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { write(it) }
    val png = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { write(it) }
    val base = "keep-your-distance-${board.size}x${board.size}"
    val validation = remember(board) { Formats.describe(Rules.validate(board)) }

    Dialog(onDismissRequest = onClose) {
        Column(Modifier.clip(RoundedCornerShape(24.dp)).background(kyd.surface).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Export", style = MaterialTheme.typography.headlineSmall, color = kyd.ink)
            VSpace(6.dp)
            Label("Independent validation")
            Text(validation, color = kyd.muted, fontSize = 14.sp, lineHeight = 20.sp)
            VSpace(14.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuietButton("JSON", Modifier.weight(1f)) { pending = Formats.toJson(board, title).toByteArray(); json.launch("$base.json") }
                QuietButton("CSV", Modifier.weight(1f)) { pending = Formats.toCsv(board).toByteArray(); csv.launch("$base.csv") }
            }
            VSpace(8.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuietButton("Text", Modifier.weight(1f)) { pending = Formats.toText(board).toByteArray(); txt.launch("$base.txt") }
                QuietButton("Image", Modifier.weight(1f)) {
                    val out = ByteArrayOutputStream()
                    renderBoardBitmap(board, title, colorBlind).compress(Bitmap.CompressFormat.PNG, 100, out)
                    pending = out.toByteArray(); png.launch("$base.png")
                }
            }
            VSpace(8.dp)
            QuietButton("Copy as text", Modifier.fillMaxWidth()) { copyToClipboard(context, "Keep Your Distance", Formats.toText(board)); status = "Copied." }
            status?.let { VSpace(8.dp); Text(it, color = kyd.accent, fontSize = 14.sp) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClose) { Text("Close") } }
        }
    }
}
