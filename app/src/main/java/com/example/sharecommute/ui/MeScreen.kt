package com.example.sharecommute.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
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
    var profErr by remember { mutableStateOf("") }
    var cnic by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var askOut by remember { mutableStateOf(false) }
    val avCtx = androidx.compose.ui.platform.LocalContext.current
    var avatarId by remember { mutableStateOf(AvatarStore.get(avCtx, session.userId)) }
    var pickAvatar by remember { mutableStateOf(false) }
    if (pickAvatar) AvatarPicker(avatarId, { avatarId = it; AvatarStore.set(avCtx, session.userId, it); pickAvatar = false }) { pickAvatar = false }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val p = Api.profile(session); profErr = p.error ?: ""
        name = p.fullName ?: ""
        gender = p.gender ?: ""
        cnic = p.cnicStatus ?: ""
    }
    fun open(path: String) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Config.API_BASE + path))) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(24.dp)) {
        Spacer(Modifier.height(8.dp))
        Box(Modifier.align(Alignment.CenterHorizontally).size(96.dp).background(Peach, CircleShape).clickable { pickAvatar = true }, contentAlignment = Alignment.Center) {
            if (avatarId == "") Text(if (name.isNotEmpty()) name.trim().first().uppercase() else "U", style = MaterialTheme.typography.displaySmall, color = Cocoa700) else AvatarImage(avatarId, 96.dp)
        }
        Spacer(Modifier.height(10.dp))
        if (name.isNotEmpty()) Text(name, style = MaterialTheme.typography.titleLarge, color = Cocoa900, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text("Signed in as " + session.email, color = Cocoa500, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (gender.isNotEmpty()) Text("Gender: " + gender, color = Cocoa500, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (cnic.isNotEmpty()) Text("CNIC: " + cnic, color = Cocoa500, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (profErr.isNotEmpty()) Text(profErr, color = ErrorRed, fontSize = 13.sp)
        MyProfileCard(session)
        BlockedMembers(session)
        EmergencyForm(session)
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).border(1.dp, LineSoft, RoundedCornerShape(12.dp))) {
            LinkRow("Safety tips") { open("/safety") }
            LinkRow("Privacy policy") { open("/privacy") }
            LinkRow("Our story") { open("/story") }
        }
        
        
        if (modeLabel.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onSwitchMode, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text(modeLabel) }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { askOut = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Cocoa900),
        ) { Text("Log out", style = MaterialTheme.typography.titleMedium) }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { confirm = true }, modifier = Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)) {
            Text("Delete my account", color = ErrorRed, style = MaterialTheme.typography.titleSmall)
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

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Cocoa900, style = MaterialTheme.typography.bodyLarge)
        Text(">", color = Cocoa500, style = MaterialTheme.typography.titleMedium)
    }
}