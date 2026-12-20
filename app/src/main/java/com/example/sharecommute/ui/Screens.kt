package com.example.sharecommute.ui

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.sharecommute.data.Api
import com.example.sharecommute.data.Session
import com.example.sharecommute.data.SessionStore
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay

private const val CAR = "car_scene.glb"

@Composable
private fun PageBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .background(Cream50)
            .background(Brush.radialGradient(listOf(Peach.copy(alpha = 0.75f), Color.Transparent), center = Offset(80f, 160f), radius = 1100f)),
        content = content,
    )
}

@Composable
private fun CheckItem(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CheckCircle, null, tint = Copper600, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = Cocoa500, fontSize = 11.sp, maxLines = 1)
    }
}

// ---------- Welcome: Find a ride (passenger) or Offer a ride (rider) ----------
@Composable
fun WelcomeScreen(onSignUp: () -> Unit, onLogin: () -> Unit, onGoogle: () -> Unit) {
    PageBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.example.sharecommute.R.drawable.logo_pin), null, modifier = Modifier.size(40.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Share Commute", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp), color = Cocoa900)
            }
            Spacer(Modifier.height(24.dp))
            Row(
                Modifier.background(Color.White, RoundedCornerShape(50)).border(1.dp, LineSoft, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Copper600, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("SMART CARPOOLING FOR PAKISTAN", color = Copper600, fontSize = 11.sp, letterSpacing = 1.2.sp, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(18.dp))
            Text("Share the ride.", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
            Text("Split the fuel.", style = MaterialTheme.typography.displayLarge, color = Copper600)
            Spacer(Modifier.height(14.dp))
            Text("Commute with verified people on your route. Students, professionals and neighbours, all in one place.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))

            Box(Modifier.fillMaxWidth().height(330.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val r = size.minDimension * 0.5f
                    drawCircle(Peach.copy(alpha = 0.5f), radius = r * 0.72f, center = c)
                    drawCircle(Copper400.copy(alpha = 0.55f), radius = r * 0.95f, center = c, style = Stroke(width = 1.5.dp.toPx()))
                    drawCircle(LineSoft, radius = r * 0.72f, center = c, style = Stroke(width = 1.dp.toPx()))
                }
                Vehicle3D(CAR, Modifier.fillMaxSize(), scale = 2.3f)
            }
            Text("Drag to rotate", color = Cocoa500, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onSignUp, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                ) {
                    Text("Sign up", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.ArrowForward, null, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onLogin, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LineSoft),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Cocoa900),
                ) { Text("Log in", style = MaterialTheme.typography.titleMedium) }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onGoogle, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, LineSoft), colors = ButtonDefaults.outlinedButtonColors(contentColor = Cocoa900)) {
                Text("Continue with Google", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CheckItem("CNIC verified")
                CheckItem("Women-only option")
                CheckItem("Split in PKR")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ---------- Shell with bottom bar: different tabs for passenger and rider ----------
private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val passengerTabs = listOf(
    Tab("ride", "Ride", Icons.Filled.DirectionsCar),
    Tab("trips", "Trips", Icons.Filled.History),
    Tab("me", "Me", Icons.Filled.Person),
)
private val riderTabs = listOf(
    Tab("drive", "Drive", Icons.Filled.Speed),
    Tab("me", "Me", Icons.Filled.Person),
)

@Composable
fun MainShell(session: Session, mode: String, onSwitch: () -> Unit, onLogout: () -> Unit) {
    val tabs = if (mode == "rider") riderTabs else passengerTabs
    key(mode) {
        val nav = rememberNavController()
        val back by nav.currentBackStackEntryAsState()
        Scaffold(
            containerColor = Cream50,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = back?.destination?.route == tab.route,
                            onClick = { nav.navigate(tab.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { Icon(tab.icon, tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Cocoa700, indicatorColor = Peach, selectedTextColor = Cocoa900, unselectedIconColor = Cocoa500, unselectedTextColor = Cocoa500),
                        )
                    }
                }
            },
        ) { pad ->
            NavHost(nav, startDestination = tabs.first().route, modifier = Modifier.padding(pad), enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) }, exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) }) {
                composable("ride") { RideScreen(session) }
                composable("trips") { TripsScreen(session) }
                composable("drive") { DriveScreen(session) }
                composable("me") {
                    MeScreen(
                        session, onLogout,
                        if (mode == "rider") "Switch to Find a ride (passenger)" else "Switch to Offer a ride (driver)",
                        onSwitch,
                    )
                }
            }
        }
    }
}

// ---------- Root: splash -> welcome -> login -> gate -> app ----------
