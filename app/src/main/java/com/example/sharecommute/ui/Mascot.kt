package com.example.sharecommute.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.sharecommute.R
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay

// searching: you on the left, a rider on the right, signals travelling between you
@Composable
fun SearchScene() {
    val move = rememberInfiniteTransition(label = "search")
    val wave by move.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "wave")
    val bob by move.animateFloat(-1f, 1f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val lines = listOf("Sending your ride to riders within 6 km", "Offers will appear here, you choose", "Check the number plate before you sit")
    var i by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(3500); i = (i + 1) % lines.size } }
    val me = AVATARS.firstOrNull { it.first == AvatarStore.current }?.second ?: R.drawable.avatar_peace
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(me), null, Modifier.size(84.dp).graphicsLayer { translationY = bob * 3.dp.toPx() }.clip(CircleShape).background(Peach).padding(8.dp), contentScale = ContentScale.Fit)
            Canvas(Modifier.weight(1f).height(48.dp)) {
                val y = size.height / 2
                drawLine(LineSoft, Offset(8.dp.toPx(), y), Offset(size.width - 8.dp.toPx(), y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f)))
                for (k in 0..3) {
                    val p = (wave + k / 4f) % 1f
                    val a = Math.sin(Math.PI * p).toFloat()
                    drawCircle(Copper400.copy(alpha = a), (4f + 4f * a).dp.toPx(), Offset(8.dp.toPx() + p * (size.width - 16.dp.toPx()), y))
                }
            }
            Image(painterResource(R.drawable.mascot_drive), null, Modifier.size(84.dp).graphicsLayer { translationY = -bob * 3.dp.toPx() }.clip(CircleShape).background(Peach).padding(8.dp), contentScale = ContentScale.Fit)
        }
        Crossfade(i, label = "tip") { n -> Text(lines[n], color = Cocoa500, style = MaterialTheme.typography.bodyMedium) }
    }
}