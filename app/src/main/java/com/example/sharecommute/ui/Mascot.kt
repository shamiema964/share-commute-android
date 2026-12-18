package com.example.sharecommute.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay

// Sawi, the Share Commute car. u = one hundredth of the car width.
private fun DrawScope.sawi(cx: Float, cy: Float, u: Float, eye: Float) {
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float, c: androidx.compose.ui.graphics.Color) =
        drawRoundRect(c, Offset(cx + x * u, cy + y * u), Size(w * u, h * u), CornerRadius(r * u))
    box(-30f, -34f, 60f, 40f, 22f, Copper600)
    box(-50f, -14f, 100f, 40f, 18f, Cocoa700)
    for (x in listOf(-28f, 28f)) {
        drawCircle(Cocoa900, 12f * u, Offset(cx + x * u, cy + 27f * u))
        drawCircle(Cream50, 4f * u, Offset(cx + x * u, cy + 27f * u))
    }
    for (x in listOf(-13f, 13f)) {
        drawOval(Cream50, Offset(cx + (x - 9f) * u, cy + (-18f - 11f * eye) * u), Size(18f * u, 22f * eye * u))
        drawCircle(Cocoa900, 4.5f * u * eye, Offset(cx + (x + 2f) * u, cy - 17f * u))
    }
    drawArc(Cream50, 20f, 140f, false, Offset(cx - 11f * u, cy - 4f * u), Size(22f * u, 16f * u), style = Stroke(3f * u))
}

@Composable
fun SearchScene() {
    val move = rememberInfiniteTransition(label = "search")
    val wave by move.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "wave")
    val bob by move.animateFloat(-1f, 1f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val eye by move.animateFloat(1f, 1f, infiniteRepeatable(keyframes { durationMillis = 3200; 1f at 0; 1f at 2900; 0.1f at 3000; 1f at 3100 }), label = "eye")
    val lines = listOf("Sending your ride to riders within 6 km", "Offers will appear here, you choose", "Check the number plate before you sit")
    var i by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(3500); i = (i + 1) % lines.size } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(170.dp)) {
            val max = size.minDimension / 2
            for (k in 0..2) {
                val p = (wave + k / 3f) % 1f
                drawCircle(Copper600.copy(alpha = (1f - p) * 0.28f), max * p, center)
            }
            sawi(center.x, center.y + bob * 3.dp.toPx(), max / 100f, eye)
        }
        Crossfade(i, label = "tip") { n -> Text(lines[n], color = Cocoa500, style = MaterialTheme.typography.bodyMedium) }
    }
}