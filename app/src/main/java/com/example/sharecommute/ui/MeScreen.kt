package com.example.sharecommute.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.data.Account
import com.example.sharecommute.data.Api
import com.example.sharecommute.data.Config
import com.example.sharecommute.data.Session
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun MeScreen(session: Session, onLogout: () -> Unit, modeLabel: String = "", onSwitchMode: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var cnic by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var askOut by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val p = Api.profile(session)
        name = p.fullName ?: ""
        gender = p.gender ?: ""
        cnic = p.cnicStatus ?: ""
    }
    fun open(path: String) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Config.API_BASE + path))) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(24.dp)) {
        Spacer(Modifier.height(8.dp))
        Text("You", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
        Spacer(Modifier.height(10.dp))
        if (name.isNotEmpty()) Text(name, style = MaterialTheme.typography.titleMedium, color = Cocoa900)
        Text("Signed in as " + session.email, color = Cocoa500, fontSize = 14.sp)
        if (gender.isNotEmpty()) Text("Gender: " + gender, color = Cocoa500, fontSize = 14.sp)
        if (cnic.isNotEmpty()) Text("CNIC: " + cnic, color = Cocoa500, fontSize = 14.sp)
        MyProfileCard(session)
        EmergencyForm(session)
        Spacer(Modifier.height(20.dp))
        TextButton(onClick = { open("/safety") }) { Text("Safety tips", color = Copper600) }
        TextButton(onClick = { open("/privacy") }) { Text("Privacy policy", color = Copper600) }
        TextButton(onClick = { open("/story") }) { Text("Our story", color = Copper600) }
        if (modeLabel.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onSwitchMode, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text(modeLabel) }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { askOut = true }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(50),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Cocoa900),
        ) { Text("Log out", style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { confirm = true }, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)) {
            Text("Delete my account", color = Color(0xFFB3261E))
        }
        if (err.isNotEmpty()) Text(err, color = Color(0xFFB3261E), fontSize = 13.sp)
    }
    if (askOut) {
        AlertDialog(
            onDismissRequest = { askOut = false },
            title = { Text("Log out?") },
            text = { Text("You will need to log in again.") },
            confirmButton = { TextButton(onClick = { askOut = false; onLogout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { askOut = false }) { Text("Cancel") } },
        )
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirm = false },
            title = { Text("Delete your account?") },
            text = { Text("This removes your profile, trips and ratings for good. You cannot undo it.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    scope.launch {
                        busy = true; err = ""
                        val e = Account.delete(session)
                        busy = false
                        confirm = false
                        if (e != null) err = e else onLogout()
                    }
                }) { Text("Delete", color = Color(0xFFB3261E)) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}