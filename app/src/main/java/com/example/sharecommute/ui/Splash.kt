package com.example.sharecommute.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.sharecommute.R
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay

// the capybara pops in, bobs gently, the name slides up
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val pop = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val move = rememberInfiniteTransition(label = "splash")
    val ring by move.animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "ring")
    val bob by move.animateFloat(-1f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 180f))
        words.animateTo(1f, tween(450))
        delay(900)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Cream50), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) { drawCircle(Copper400.copy(alpha = (1f - ring) * 0.30f * pop.value), size.minDimension / 2 * (0.55f + ring * 0.45f), center) }
                Image(painterResource(R.drawable.mascot_drive), null, Modifier.size(180.dp).scale(pop.value).graphicsLayer { translationY = bob * 4.dp.toPx() })
            }
            Column(Modifier.graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 20.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Share Commute", style = MaterialTheme.typography.headlineMedium, color = Cocoa900)
                Spacer(Modifier.height(6.dp))
                Text("Ride Together. Travel Better.", color = Copper600, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}