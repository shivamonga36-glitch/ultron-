package com.ultron.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

val Black = Color(0xFF050505)
val Red = Color(0xFFD0021B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Red, onPrimary = Color.White)) { UltronApp() }
        }
    }
}

@Composable
fun AiCore() {
    val pulse by rememberInfiniteTransition(label = "core").animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse",
    )
    Canvas(Modifier.size(220.dp)) {
        val r = size.minDimension / 2
        drawCircle(
            Brush.radialGradient(listOf(Red.copy(alpha = 0.6f), Color.Transparent)),
            radius = r * pulse,
        )
        drawCircle(Red, radius = r * 0.55f * pulse, style = Stroke(4.dp.toPx()))
        drawCircle(Color(0xFFFF2A3C), radius = r * 0.2f * pulse)
    }
}
