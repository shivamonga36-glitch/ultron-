package com.ultron.assistant

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Spinning dotted globe with two orbit rings. It beats while ULTRON speaks. */
@Composable
fun AiCore(diameter: Dp, mode: Mode, speaking: Boolean) {
    val color by animateColorAsState(mode.color, tween(600), label = "color")
    val motion = rememberInfiniteTransition(label = "core")
    val turn by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "turn")
    val beat by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing)), label = "beat")
    Canvas(Modifier.size(diameter)) {
        val r = size.minDimension / 2
        val pulse = if (speaking) 1f + 0.07f * sin(beat * 2 * PI).toFloat() else 1f
        val globe = r * 0.66f * pulse
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent)), radius = r)
        // Golden-angle spiral spreads the dots evenly over a sphere.
        for (i in 0 until 260) {
            val y = 1f - 2f * (i + 0.5f) / 260
            val ring = sqrt(1f - y * y)
            val angle = i * 2.399963f + turn * 2 * PI.toFloat()
            val depth = (sin(angle) * ring + 1f) / 2f
            drawCircle(
                lerp(color, Color.White, 0.5f).copy(alpha = 0.2f + 0.8f * depth),
                radius = (0.8f + depth).dp.toPx(),
                center = center + Offset(cos(angle) * ring, y) * globe,
            )
        }
        val wide = r * 0.95f
        val flat = r * 0.3f * (0.6f + 0.4f * abs(cos(turn * 2 * PI.toFloat())))
        for (tilt in listOf(-18f, 24f)) {
            rotate(tilt) {
                drawOval(color, center - Offset(wide, flat), Size(wide * 2, flat * 2), style = Stroke(2.dp.toPx()))
            }
        }
    }
}
