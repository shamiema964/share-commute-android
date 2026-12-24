package com.example.sharecommute.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.data.*
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.launch

// ---------- rider / member profile (same facts as the website's profile page) ----------
@Composable
fun ProfileDialog(session: Session, uid: String, onClose: () -> Unit) {
    var data by remember(uid) { mutableStateOf<ProfileData?>(null) }
    var loaded by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(uid) { data = Extra.profile(session, uid); loaded = true }
    var panel by remember(uid) { mutableStateOf("") }
    var notice by remember(uid) { mutableStateOf("") }
    var action by remember(uid) { mutableStateOf("") }
    LaunchedEffect(action) {
        if (action == "block") {
            notice = if (com.example.sharecommute.data.Safety.block(session, uid)) "Blocked. You will not see this member's requests or offers any more." else "Could not block. Please try again."
        } else if (action.startsWith("report:")) {
            notice = if (com.example.sharecommute.data.Safety.report(session, uid, action.removePrefix("report:"))) "Thank you. We will look into this report." else "Could not send the report. Please try again."
        }
        if (action.isNotEmpty()) { panel = ""; action = "" }
    }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Close", color = Copper600) } },
        dismissButton = { if (uid != session.userId) Row { TextButton(onClick = { panel = "report" }) { Text("Report", color = ErrorRed) }; TextButton(onClick = { panel = "block" }) { Text("Block", color = ErrorRed) } } },
        title = { Text(data?.firstName ?: "Profile") },
        text = {
            val d = data
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                if (notice.isNotEmpty()) { Text(notice, color = Copper600, fontSize = 13.sp); Spacer(Modifier.height(8.dp)) }
                if (panel == "report") {
                    Text("Why are you reporting this member?", color = Cocoa900, fontSize = 14.sp)
                    listOf("Unsafe or threatening behaviour", "Harassment or abuse", "Fake profile or fake review", "Something else").forEach { why ->
                        TextButton(onClick = { action = "report:" + why }, contentPadding = PaddingValues(0.dp)) { Text(why, color = Copper600) }
                    }
                    TextButton(onClick = { panel = "" }, contentPadding = PaddingValues(0.dp)) { Text("Cancel", color = Cocoa500) }
                    Spacer(Modifier.height(8.dp))
                }
                if (panel == "block") {
                    Text("Block this member? You will no longer see their requests or offers.", color = Cocoa900, fontSize = 14.sp)
                    Row {
                        TextButton(onClick = { action = "block" }) { Text("Yes, block", color = ErrorRed) }
                        TextButton(onClick = { panel = "" }) { Text("Cancel", color = Cocoa500) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (!loaded) {
                    Text("Loading profile...", color = Cocoa500, fontSize = 14.sp)
                } else if (d == null) {
                    Text("Profile not found.", color = Cocoa500, fontSize = 14.sp)
                } else {
                    val stars = if (d.avg != null) "%.1f".format(d.avg) + " stars (" + d.reviewCount + " reviews)" else "New member, no reviews yet"
                    Text(stars, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                    Text("CNIC verified | Member since " + d.since, color = Cocoa500, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Rides given: " + d.tripsDriver + "   Rides taken: " + d.tripsPassenger, color = Cocoa900, fontSize = 14.sp)
                    if (d.vehModel.isNotEmpty()) Text("Vehicle: " + d.vehModel + " (" + d.vehType + ")", color = Cocoa900, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Reviews", color = Copper600, fontSize = 12.sp)
                    if (d.reviews.isEmpty()) Text("No reviews yet.", color = Cocoa500, fontSize = 13.sp)
                    d.reviews.forEach { r ->
                        Spacer(Modifier.height(6.dp))
                        Text(r.reviewer + "  |  " + r.stars + " stars  |  " + r.date, color = Cocoa900, fontSize = 13.sp)
                        if (r.comment.isNotEmpty()) Text(r.comment, color = Cocoa500, fontSize = 13.sp)
                    }
                }
            }
        },
    )
}

// ---------- Me tab: my own rating and reviews ----------
@Composable
fun MyProfileCard(session: Session) {
    var data by remember { mutableStateOf<ProfileData?>(null) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { data = Extra.profile(session, session.userId) }
    val d = data ?: return
    Spacer(Modifier.height(10.dp))
    Column(Modifier.fillMaxWidth().background(Cream50, RoundedCornerShape(16.dp)).border(1.dp, LineSoft, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(if (d.avg != null) "Your rating: " + "%.1f".format(d.avg) + " stars (" + d.reviewCount + " reviews)" else "Your rating: new member", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
        Text("Rides given: " + d.tripsDriver + "   Rides taken: " + d.tripsPassenger, color = Cocoa500, fontSize = 13.sp)
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(0.dp)) { Text("See my reviews", color = Copper600) }
    }
    if (open) ProfileDialog(session, session.userId) { open = false }
}

// ---------- Me tab: emergency contact for SOS ----------
@Composable
fun EmergencyForm(session: Session) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val c = More.emergency(session)
        name = c?.name ?: ""
        phone = c?.phone ?: ""
    }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft,
        focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900, focusedLabelColor = Copper600,
    )
    Spacer(Modifier.height(10.dp))
    Text("Emergency contact (for SOS)", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
    Text("The SOS button sends your live location to this person on WhatsApp.", color = Cocoa500, fontSize = 12.sp)
    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }, shape = RoundedCornerShape(16.dp), colors = colors, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    OutlinedTextField(phone, { phone = it }, singleLine = true, label = { Text("WhatsApp number 03XX...") }, shape = RoundedCornerShape(16.dp), colors = colors, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    Spacer(Modifier.height(6.dp))
    Button(
        onClick = {
            scope.launch {
                if (Rides.toE164(phone) == null) { msg = "The number must look like 0300-1234567."; return@launch }
                busy = true; msg = ""
                val e = More.saveEmergency(session, name.trim(), phone.trim())
                busy = false
                msg = e ?: "Saved."
            }
        },
        enabled = !busy && name.isNotBlank() && phone.isNotBlank(), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
    ) { Text(if (busy) "Saving..." else "Save contact") }
    if (msg.isNotEmpty()) Text(msg, color = if (msg == "Saved.") Copper600 else Color(0xFFB3261E), fontSize = 13.sp)
}