package com.ultron.assistant

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Full-screen animation shown for about two seconds after a mode change. Tap to skip. */
@Composable
fun Intro(mode: Mode, done: () -> Unit) {
    val time = remember(mode) { Animatable(0f) }
    LaunchedEffect(mode) {
        time.animateTo(1f, tween(2000, easing = LinearEasing))
        done()
    }
    Box(Modifier.fillMaxSize().background(Black).clickable(onClick = done), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            when (mode) {
                Mode.ULTRON -> polygons(mode.color, t)
                Mode.NOVA -> rings(mode.color, t)
                Mode.TARA -> waves(mode.color, t)
                Mode.SHIKARI -> tendrils(mode.color, t)
                Mode.PARI -> hearts(mode.color, t)
            }
        }
        Text(
            mode.title, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 10.sp, modifier = Modifier.padding(start = 10.dp),
        )
    }
}

private const val TURN = (2 * PI).toFloat()

private fun DrawScope.polar(radius: Float, angle: Float) = center + Offset(cos(angle), sin(angle)) * radius

private fun DrawScope.polygons(color: Color, t: Float) {
    for (i in 0 until 6) {
        val radius = size.minDimension * ((t + i / 6f) % 1f) * 0.8f
        val path = Path()
        for (side in 0..6) {
            val p = polar(radius, side * TURN / 6 + t * (if (i % 2 == 0) 2f else -2f))
            if (side == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(3.dp.toPx()))
    }
}

private fun DrawScope.rings(color: Color, t: Float) {
    for (i in 1..4) {
        val radius = size.minDimension * 0.11f * i
        drawArc(
            color, startAngle = t * 360f * (if (i % 2 == 0) i else -i), sweepAngle = 250f, useCenter = false,
            topLeft = center - Offset(radius, radius), size = Size(radius * 2, radius * 2),
            style = Stroke((6 - i).dp.toPx()),
        )
    }
}

private fun DrawScope.waves(color: Color, t: Float) {
    val bar = size.width / 48
    for (i in 0 until 48) {
        val x = bar * (i + 0.5f)
        val top = size.height * (0.28f + 0.08f * sin(i * 0.3f + t * TURN * 2))
        val length = size.height * (0.1f + 0.08f * sin(i * 0.7f - t * TURN * 3))
        drawLine(color.copy(alpha = 0.7f), Offset(x, top - length), Offset(x, top), bar * 0.5f)
        drawLine(color.copy(alpha = 0.3f), Offset(x, size.height - top), Offset(x, size.height - top + length), bar * 0.5f)
    }
}

private fun DrawScope.tendrils(color: Color, t: Float) {
    val grow = minOf(1f, t * 1.6f)
    for (i in 0 until 14) {
        val angle = i * TURN / 14
        val reach = size.maxDimension * 0.55f
        val start = polar(reach, angle)
        val middle = polar(reach * (1f - 0.4f * grow), angle + 0.35f * sin(t * TURN + i))
        val tip = polar(reach * (1f - 0.7f * grow), angle)
        val path = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(middle.x, middle.y, tip.x, tip.y)
        }
        drawPath(path, color, style = Stroke((4 + i % 4 * 3).dp.toPx()))
    }
}

private fun DrawScope.hearts(color: Color, t: Float) {
    for (i in 0 until 28) {
        val x = size.width * ((i * 0.618f) % 1f)
        val y = size.height * (1f - ((t * 0.7f + i * 0.137f) % 1f))
        val s = (8 + i % 5 * 4).dp.toPx()
        val path = Path().apply {
            moveTo(x, y + s)
            cubicTo(x - s * 1.6f, y, x - s * 0.8f, y - s, x, y - s * 0.3f)
            cubicTo(x + s * 0.8f, y - s, x + s * 1.6f, y, x, y + s)
        }
        drawPath(path, color.copy(alpha = 0.35f + i % 3 * 0.3f))
    }
}
