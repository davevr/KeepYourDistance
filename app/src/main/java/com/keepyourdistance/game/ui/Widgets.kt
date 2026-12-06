package com.keepyourdistance.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph { Back, Undo, Redo, Eraser, Hint, Restart, More, Zones, Check, Star, StarOutline, Plus, Chevron, Close }

/** Small hand-drawn line icons, so the app needs no icon library. */
@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 24f
        val stroke = Stroke(1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(build: Path.() -> Unit) = drawPath(Path().apply(build), tint, style = stroke)
        fun P(x: Float, y: Float) = Offset(x * u, y * u)
        when (glyph) {
            Glyph.Back -> p { moveTo(14.5f * u, 5 * u); lineTo(7.5f * u, 12 * u); lineTo(14.5f * u, 19 * u) }
            Glyph.Chevron -> p { moveTo(9.5f * u, 6 * u); lineTo(15.5f * u, 12 * u); lineTo(9.5f * u, 18 * u) }
            Glyph.Undo, Glyph.Redo -> {
                fun x(v: Float) = (if (glyph == Glyph.Undo) v else 24 - v) * u
                p { moveTo(x(8.5f), 6 * u); lineTo(x(4f), 10.5f * u); lineTo(x(8.5f), 15 * u) }
                p {
                    moveTo(x(4.5f), 10.5f * u); lineTo(x(14.5f), 10.5f * u)
                    cubicTo(x(21.5f), 10.5f * u, x(21.5f), 19 * u, x(14.5f), 19 * u); lineTo(x(10f), 19 * u)
                }
            }
            Glyph.Eraser -> {
                rotate(-45f, P(12f, 11f)) {
                    drawRoundRect(tint, P(4.5f, 7f), Size(15 * u, 8.5f * u), androidx.compose.ui.geometry.CornerRadius(2 * u), style = stroke)
                    drawLine(tint, P(10.5f, 7f), P(10.5f, 15.5f), stroke.width)
                }
                drawLine(tint, P(9f, 20.5f), P(20f, 20.5f), stroke.width, StrokeCap.Round)
            }
            Glyph.Hint -> {
                p {
                    addArc(Rect(P(6.5f, 3f), Size(11 * u, 11 * u)), 135f, 270f)
                    moveTo(8.1f * u, 12.4f * u); lineTo(9.5f * u, 16 * u); lineTo(14.5f * u, 16 * u); lineTo(15.9f * u, 12.4f * u)
                }
                drawLine(tint, P(10f, 19f), P(14f, 19f), stroke.width, StrokeCap.Round)
                drawLine(tint, P(11f, 21.5f), P(13f, 21.5f), stroke.width, StrokeCap.Round)
            }
            Glyph.Restart -> {
                p { addArc(Rect(P(4.5f, 4.5f), Size(15 * u, 15 * u)), -50f, 300f) }
                p { moveTo(16.2f * u, 2.6f * u); lineTo(17.2f * u, 6.6f * u); lineTo(13.2f * u, 7.4f * u) }
            }
            Glyph.More -> for (x in listOf(5.5f, 12f, 18.5f)) drawCircle(tint, 1.7f * u, P(x, 12f))
            Glyph.Zones -> {
                p { moveTo(12 * u, 3 * u); lineTo(21 * u, 12 * u); lineTo(12 * u, 21 * u); lineTo(3 * u, 12 * u); close() }
                drawCircle(tint, 2.2f * u, P(12f, 12f))
            }
            Glyph.Check -> p { moveTo(5 * u, 12.5f * u); lineTo(10 * u, 17.5f * u); lineTo(19 * u, 7 * u) }
            Glyph.Plus -> { drawLine(tint, P(12f, 5.5f), P(12f, 18.5f), stroke.width, StrokeCap.Round); drawLine(tint, P(5.5f, 12f), P(18.5f, 12f), stroke.width, StrokeCap.Round) }
            Glyph.Close -> { drawLine(tint, P(6f, 6f), P(18f, 18f), stroke.width, StrokeCap.Round); drawLine(tint, P(18f, 6f), P(6f, 18f), stroke.width, StrokeCap.Round) }
            Glyph.Star, Glyph.StarOutline -> {
                val path = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 9.5f else 4.2f
                    val a = -PI / 2 + i * PI / 5
                    val x = (12 + r * cos(a)).toFloat() * u
                    val y = (12.6f + r * sin(a)).toFloat() * u
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                if (glyph == Glyph.Star) drawPath(path, tint) else drawPath(path, tint, style = Stroke(1.5f * u, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun Stars(count: Int, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val kyd = LocalKyd.current
    Row(modifier.semantics { contentDescription = "$count of 3 stars" }, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..3) GlyphIcon(if (i <= count) Glyph.Star else Glyph.StarOutline, if (i <= count) kyd.gold else kyd.line, size = size)
    }
}

/** Screen header: back button, serif title, optional trailing content. */
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    val kyd = LocalKyd.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.Back, kyd.ink) }
        } else Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = kyd.ink, maxLines = 1)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = kyd.muted, maxLines = 1)
        }
        trailing()
        Spacer(Modifier.width(8.dp))
    }
}

/** A quiet card. */
@Composable
fun Card(
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val kyd = LocalKyd.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(kyd.surface).border(1.dp, kyd.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
        content = content,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val kyd = LocalKyd.current
    // Fade by colour, not Modifier.alpha: a graphics layer after background() dropped the fill when enabled flipped.
    val fade = if (enabled) 1f else 0.4f
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50)).background(kyd.accent.copy(alpha = fade))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = kyd.onAccent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center) }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val kyd = LocalKyd.current
    val shape = RoundedCornerShape(50)
    val fade = if (enabled) 1f else 0.4f
    Box(
        modifier.heightIn(min = 48.dp).clip(shape).border(1.dp, kyd.line.copy(alpha = fade), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = kyd.ink.copy(alpha = fade), fontWeight = FontWeight.Medium, fontSize = 15.sp, textAlign = TextAlign.Center) }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = LocalKyd.current.muted)
}

/** A mini, non-interactive rendering of a board, used for collections and previews. */
@Composable
fun MiniBoard(size: Int, cells: IntArray, modifier: Modifier = Modifier, showDigits: Boolean = false) {
    val kyd = LocalKyd.current
    val numbers = LocalNumberColors.current
    Canvas(modifier) {
        val cs = minOf(this.size.width, this.size.height) / size
        val gap = (cs * 0.06f).coerceAtLeast(0.5f)
        for (i in 0 until size * size) {
            val v = cells[i]
            drawRoundRect(
                if (v == 0) kyd.cellEmpty else numbers.tile(v), Offset(i % size * cs + gap, i / size * cs + gap),
                Size(cs - 2 * gap, cs - 2 * gap), androidx.compose.ui.geometry.CornerRadius(cs * 0.18f),
            )
        }
    }
}

fun formatTime(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
