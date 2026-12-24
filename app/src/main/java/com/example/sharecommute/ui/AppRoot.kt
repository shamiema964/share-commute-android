package com.example.sharecommute.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import com.example.sharecommute.data.*
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun RoleScreen(onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("How will you use it?", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { onPick("passenger") }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("I am a passenger") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { onPick("rider") }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("I am a driver", color = Cocoa900) }
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { SessionStore(ctx) }
    val prefs = remember { ctx.getSharedPreferences("app", Context.MODE_PRIVATE) }
    var session by remember { mutableStateOf<Session?>(store.load()) }
    var mode by remember { mutableStateOf(prefs.getString("mode", "passenger") ?: "passenger") }
    fun setMode(m: String) { mode = m; prefs.edit().putString("mode", m).apply() }

    // refresh on start, then every 40 minutes of real time (also after the phone has slept)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val s = session
            if (s != null && System.currentTimeMillis() - last > 40 * 60 * 1000L) {
                val fresh = Api.refresh(s.refreshToken)
                if (fresh != null) {
                    last = System.currentTimeMillis()
                    if (session === s) { s.accessToken = fresh.accessToken; s.refreshToken = fresh.refreshToken; store.save(s) }
                }
            }
            delay(60 * 1000L)
        }
    }

    LaunchedEffect(session?.userId) { AvatarStore.current = session?.userId?.let { AvatarStore.get(ctx, it) } ?: "" }
    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(session?.userId) {
        val s = session ?: return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        Push.register(ctx, s)
    }
    val nav = rememberNavController()
    fun go(route: String) { nav.navigate(route) { popUpTo("welcome") { inclusive = true } } }
    fun signedIn(s: Session) { store.save(s); session = s }
    fun loggedIn(s: Session) {
        signedIn(s)
        scope.launch { setMode(if (Drive.vehicle(s) != null) "rider" else "passenger"); go("gate") }
    }
    fun logout() {
        session?.let { old -> scope.launch { Push.unregister(ctx, old) } }; store.clear(); session = null
        nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } }
    }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val link = GoogleAuth.callback
    LaunchedEffect(link, route) {
        if (link == null || route == null || route == "splash") return@LaunchedEffect
        GoogleAuth.callback = null
        if (session != null) return@LaunchedEffect
        scope.launch {
            val r = GoogleAuth.finish(ctx, link) ?: return@launch
            val s = r.session
            if (s == null) { Toast.makeText(ctx, r.message ?: "Google sign-in failed.", Toast.LENGTH_LONG).show(); return@launch }
            val p = Api.profile(s)
            if (p.error != null) Toast.makeText(ctx, p.error, Toast.LENGTH_LONG).show()
            else if (p.gender == null) { signedIn(s); nav.navigate("role") }
            else loggedIn(s)
        }
    }

    NavHost(
        nav, startDestination = "splash",
        enterTransition = { androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { it / 5 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300)) },
        popExitTransition = { androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(250)) { it / 5 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250)) },
    ) {
        composable("splash") {
            SplashScreen { nav.navigate(if (session != null) "gate" else "welcome") { popUpTo("splash") { inclusive = true } } }
        }
        composable("welcome") {
            WelcomeScreen(
                onSignUp = { nav.navigate("role") },
                onLogin = { nav.navigate("login") },
                onGoogle = { GoogleAuth.start(ctx) },
            )
        }
        composable("role") {
            RoleScreen { m -> setMode(m); if (session != null) go("gate") else nav.navigate("signup") }
        }
        composable("login") { AuthScreen(false) { loggedIn(it) } }
        composable("signup") { AuthScreen(true) { signedIn(it); go("gate") } }
        composable("gate") {
            session?.let { cur ->
                GateScreen(
                    session = cur,
                    onSession = { fresh -> store.save(fresh); session = fresh },
                    onApproved = { nav.navigate("main") { popUpTo("gate") { inclusive = true } } },
                    onLogout = { logout() },
                )
            }
        }
        composable("main") {
            session?.let { cur -> MainShell(cur, mode, { setMode(if (mode == "rider") "passenger" else "rider") }) { logout() } }
        }
    }
}