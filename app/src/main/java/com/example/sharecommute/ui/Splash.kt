package com.example.sharecommute.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay

// logo pops, the car drives into it, then the name slides up
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val pop = remember { Animatable(0f) }
    val drive = remember { Animatable(-1f) }
    val words = remember { Animatable(0f) }
    val ring by rememberInfiniteTransition(label = "ring").animateFloat(0f, 1f, infiniteRepeatable(tween(1200)), label = "r")
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 200f))
        drive.animateTo(0f, tween(600, easing = FastOutSlowInEasing))
        words.animateTo(1f, tween(450))
        delay(700)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Cream50), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(120.dp).graphicsLayer { val k = 1f + ring * 0.55f; scaleX = k; scaleY = k; alpha = 1f - ring }.background(Peach, CircleShape))
                Box(Modifier.size(120.dp).scale(pop.value).clip(CircleShape).background(Cocoa700), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.DirectionsCar, null, tint = Cream50, modifier = Modifier.size(64.dp).graphicsLayer { translationX = drive.value * 130.dp.toPx() })
                }
            }
            Column(Modifier.graphicsLayer { alpha = words.value; translationY = (1f - words.value) * 20.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Share Commute", style = MaterialTheme.typography.headlineMedium, color = Cocoa900)
                Spacer(Modifier.height(6.dp))
                Text("Same road. Split the fuel.", color = Copper600, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}