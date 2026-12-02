package com.keepyourdistance.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keepyourdistance.engine.Board
import com.keepyourdistance.engine.Rules
import kotlin.math.abs
import kotlin.math.min

/** A rejected tap: the square tapped and the equal numbers that are too close. */
class Flash(val cell: Int, val conflicts: List<Int>, val stamp: Long)

/**
 * The board. Draws tiles, the exclusion zones of the selected number, inspection, hints and conflict
 * feedback. Two fingers zoom, dragging pans; only a clean tap places a number.
 */
@Composable
fun BoardView(
    size: Int,
    cells: IntArray,
    locked: BooleanArray,
    version: Int,
    selected: Int,
    assist: Boolean,
    modifier: Modifier = Modifier,
    inspect: Int = -1,
    hintCell: Int = -1,
    flash: Flash? = null,
    labels: IntArray? = null,
    zoomable: Boolean = true,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit = {},
) {
    val kyd = LocalKyd.current
    val numbers = LocalNumberColors.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    var side by remember { mutableFloatStateOf(0f) }
    var scale by remember(size) { mutableFloatStateOf(1f) }
    var offset by remember(size) { mutableStateOf(Offset.Zero) }
    val cs = if (side > 0) side / size else 0f
    val maxScale = if (cs > 0) (with(density) { 54.dp.toPx() } / cs).coerceIn(1f, 6f) else 1f
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)

    val zone = remember(version, selected, assist, size) {
        if (assist && selected > 0) Rules.exclusionCounts(Board(size, cells), selected) else null
    }
    val textCache = remember(cs, numbers, kyd) { HashMap<Int, TextLayoutResult>() }

    val flashAlpha = remember { Animatable(0f) }
    LaunchedEffect(flash?.stamp) {
        if (flash != null) {
            flashAlpha.snapTo(1f)
            flashAlpha.animateTo(0f, tween(durationMillis = 900, delayMillis = 1100))
        }
    }
    val pulse = if (hintCell >= 0) {
        val t = rememberInfiniteTransition(label = "hint")
        t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "hintAlpha").value
    } else 1f

    fun clamp(o: Offset, s: Float): Offset {
        val minX = side - side * s
        return Offset(o.x.coerceIn(minX, 0f), o.y.coerceIn(minX, 0f))
    }

    fun cellAt(p: Offset): Int {
        if (cs <= 0f) return -1
        val x = (p.x - offset.x) / scale
        val y = (p.y - offset.y) / scale
        val c = (x / cs).toInt()
        val r = (y / cs).toInt()
        return if (x < 0 || y < 0 || c !in 0 until size || r !in 0 until size) -1 else r * size + c
    }

    Box(modifier.aspectRatio(1f)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .clipToBounds()
                .onSizeChanged { side = min(it.width, it.height).toFloat() }
                .semantics { contentDescription = "Game board, $size by $size" }
                .pointerInput(size) {
                    detectTapGestures(
                        onTap = { p -> cellAt(p).let { if (it >= 0) tap(it) } },
                        onLongPress = { p -> cellAt(p).let { if (it >= 0) longPress(it) } },
                    )
                }
                .pointerInput(size, zoomable) {
                    // Runs before the tap detector and consumes drags and pinches, so they never place a number.
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        if (!zoomable) return@detectTransformGestures
                        val ns = (scale * zoom).coerceIn(1f, maxScale)
                        val o = (offset - centroid) * (ns / scale) + centroid + pan
                        scale = ns
                        offset = clamp(o, ns)
                    }
                }
        ) {
            if (cs <= 0f) return@Canvas
            val gap = (cs * 0.045f).coerceAtLeast(1f)
            val corner = CornerRadius(cs * 0.17f)
            val tile = Size(cs - 2 * gap, cs - 2 * gap)
            val fontPx = cs * 0.46f

            fun layout(v: Int, bold: Boolean, small: Boolean = false, color: Color): TextLayoutResult {
                val key = v * 8 + (if (bold) 1 else 0) + (if (small) 2 else 0) + (if (color == kyd.muted) 4 else 0)
                return textCache.getOrPut(key) {
                    val px = if (small) cs * 0.24f else if (v >= 10) fontPx * 0.86f else fontPx
                    measurer.measure(
                        v.toString(),
                        TextStyle(
                            color = color, fontSize = (px / density.density / density.fontScale).sp,
                            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }

            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                for (i in 0 until size * size) {
                    val r = i / size
                    val c = i % size
                    val tl = Offset(c * cs + gap, r * cs + gap)
                    val v = cells[i]
                    drawRoundRect(if (v == 0) kyd.cellEmpty else numbers.tile(v), tl, tile, corner)
                    if (v != 0) {
                        val t = layout(v, locked[i], color = numbers.onTile(v))
                        drawText(t, topLeft = Offset(tl.x + (tile.width - t.size.width) / 2, tl.y + (tile.height - t.size.height) / 2))
                        if (locked[i]) {
                            // Clues carry a small corner mark (and bolder digits) so they read as fixed.
                            drawCircle(numbers.onTile(v).copy(alpha = 0.55f), cs * 0.045f, Offset(tl.x + tile.width - cs * 0.14f, tl.y + cs * 0.14f))
                        }
                    } else if (labels != null && labels[i] > 0) {
                        val t = layout(labels[i], false, small = true, color = kyd.muted)
                        drawText(t, topLeft = Offset(tl.x + (tile.width - t.size.width) / 2, tl.y + (tile.height - t.size.height) / 2))
                    }
                    if (zone != null && v != selected) {
                        val n = zone[i]
                        if (n > 0) {
                            if (v == 0) hatch(tl, tile, cs, kyd.ink.copy(alpha = if (kyd.dark) 0.30f else 0.20f), n > 1)
                            else drawRoundRect(kyd.bg.copy(alpha = 0.42f), tl, tile, corner)
                        } else if (v == 0) {
                            drawCircle(numbers.strong(selected).copy(alpha = 0.55f), cs * 0.055f, Offset(tl.x + tile.width / 2, tl.y + tile.height / 2))
                        }
                    }
                }
                // Diamond outlines and emphasis for every existing copy of the selected number.
                if (zone != null) {
                    val strong = numbers.strong(selected)
                    val w = (cs * 0.06f).coerceIn(2f, 7f)
                    for (i in 0 until size * size) if (cells[i] == selected) diamond(size, cs, i, selected, strong.copy(alpha = 0.6f), w * 0.6f)
                    for (i in 0 until size * size) if (cells[i] == selected) ring(i, size, cs, gap, corner, kyd.ink, w)
                }
                if (inspect >= 0 && cells[inspect] > 0) {
                    val w = (cs * 0.06f).coerceIn(2f, 7f)
                    val k = cells[inspect]
                    for (j in 0 until size * size) {
                        if (j != inspect && abs(j / size - inspect / size) + abs(j % size - inspect % size) <= k) {
                            drawRoundRect(numbers.tile(k).copy(alpha = 0.38f), Offset(j % size * cs + gap, j / size * cs + gap), tile, corner)
                        }
                    }
                    diamond(size, cs, inspect, k, kyd.ink, w)
                    ring(inspect, size, cs, gap, corner, kyd.ink, w)
                }
                if (hintCell >= 0) ring(hintCell, size, cs, gap, corner, kyd.accent.copy(alpha = pulse), (cs * 0.09f).coerceIn(3f, 9f))
                val fa = flashAlpha.value
                if (flash != null && fa > 0f) {
                    val red = kyd.danger.copy(alpha = fa)
                    val w = (cs * 0.07f).coerceIn(3f, 8f)
                    fun center(i: Int) = Offset(i % size * cs + cs / 2, i / size * cs + cs / 2)
                    for (j in flash.conflicts) {
                        drawLine(red, center(flash.cell), center(j), w, StrokeCap.Round)
                        ring(j, size, cs, gap, corner, red, w)
                    }
                    ring(flash.cell, size, cs, gap, corner, red, w)
                }
            }
        }
        if (scale > 1.02f) {
            Text(
                "Reset zoom",
                color = kyd.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.TopEnd).padding(8.dp)
                    .clip(RoundedCornerShape(50)).background(kyd.accent.copy(alpha = 0.9f))
                    .clickable { scale = 1f; offset = Offset.Zero }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

private fun DrawScope.ring(i: Int, size: Int, cs: Float, gap: Float, corner: CornerRadius, color: Color, width: Float) {
    val inset = gap + width / 2
    drawRoundRect(
        color, Offset(i % size * cs + inset, i / size * cs + inset), Size(cs - 2 * inset, cs - 2 * inset),
        corner, style = Stroke(width),
    )
}

/** Diagonal shading for squares where the selected number may not go; cross-hatched where zones overlap. */
private fun DrawScope.hatch(tl: Offset, tile: Size, cs: Float, color: Color, cross: Boolean) {
    val step = cs / 4.2f
    val w = (cs * 0.028f).coerceAtLeast(1f)
    clipRect(tl.x, tl.y, tl.x + tile.width, tl.y + tile.height) {
        drawRect(color.copy(alpha = color.alpha * 0.28f), tl, tile)
        var x = -tile.height
        while (x < tile.width) {
            drawLine(color, Offset(tl.x + x, tl.y + tile.height), Offset(tl.x + x + tile.height, tl.y), w)
            if (cross) drawLine(color, Offset(tl.x + x, tl.y), Offset(tl.x + x + tile.height, tl.y + tile.height), w)
            x += step
        }
    }
}

/** Stair-step outline of the set of squares within distance k of the centre square (clipped by the board). */
private fun DrawScope.diamond(size: Int, cs: Float, center: Int, k: Int, color: Color, width: Float) {
    val r0 = center / size
    val c0 = center % size
    for (r in maxOf(0, r0 - k)..minOf(size - 1, r0 + k)) {
        val rem = k - abs(r - r0)
        for (c in maxOf(0, c0 - rem)..minOf(size - 1, c0 + rem)) {
            val x = c * cs
            val y = r * cs
            fun outside(rr: Int, cc: Int) = abs(rr - r0) + abs(cc - c0) > k
            if (outside(r - 1, c)) drawLine(color, Offset(x, y), Offset(x + cs, y), width, StrokeCap.Round)
            if (outside(r + 1, c)) drawLine(color, Offset(x, y + cs), Offset(x + cs, y + cs), width, StrokeCap.Round)
            if (outside(r, c - 1)) drawLine(color, Offset(x, y), Offset(x, y + cs), width, StrokeCap.Round)
            if (outside(r, c + 1)) drawLine(color, Offset(x + cs, y), Offset(x + cs, y + cs), width, StrokeCap.Round)
        }
    }
}
