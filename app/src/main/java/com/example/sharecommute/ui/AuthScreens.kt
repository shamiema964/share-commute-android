package com.example.sharecommute.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.data.Api
import com.example.sharecommute.data.Rides
import com.example.sharecommute.data.Session
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.launch

@Composable
private fun SoftPage(content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Cream50)
            .background(Brush.radialGradient(listOf(Peach.copy(alpha = 0.75f), Color.Transparent), center = Offset(80f, 160f), radius = 1100f)),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            content = content,
        )
    }
}

@Composable
private fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.example.sharecommute.R.drawable.logo_pin), null, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("Share Commute", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp), color = Cocoa900)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft,
    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
    cursorColor = Copper600, focusedLabelColor = Copper600, unfocusedLabelColor = Cocoa500,
    focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900,
)

// ---------- Login: Mobile (SMS code) or Email (password) ----------
@Composable
fun AuthScreen(isSignUp: Boolean, onDone: (Session) -> Unit) {
    var mode by remember { mutableStateOf("phone") }
    val signup = isSignUp
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val fc = fieldColors()
    val chipColors = FilterChipDefaults.filterChipColors(selectedContainerColor = Peach, selectedLabelColor = Cocoa900)

    SoftPage {
        Brand()
        Spacer(Modifier.height(28.dp))
        if (mode == "phone") {
            Text(if (signup) "Sign up with" else "Log in with", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Cocoa900)
            Text("your mobile.", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Copper600)
        } else {
            Text(if (signup) "Join the" else "Welcome", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Cocoa900)
            Text(if (signup) "commute." else "back.", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Copper600)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == "phone", onClick = { mode = "phone"; msg = "" }, label = { Text("Mobile") }, border = androidx.compose.foundation.BorderStroke(1.dp, LineSoft), colors = chipColors)
            FilterChip(selected = mode == "email", onClick = { mode = "email"; msg = "" }, label = { Text("Email") }, border = androidx.compose.foundation.BorderStroke(1.dp, LineSoft), colors = chipColors)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (mode == "phone") "We text you a 6-digit code. No password. Same account as the website."
            else if (signup) "Create your account with email and a password." else "Log in with your email and password.",
            color = Cocoa500, style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(20.dp))

        if (mode == "phone") {
            OutlinedTextField(
                phone, { phone = it }, label = { Text("Mobile (0300-1234567)") }, singleLine = true, enabled = !sent,
                shape = RoundedCornerShape(12.dp), colors = fc,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
            )
            if (sent) {
                Spacer(Modifier.height(12.dp))
                CodeBoxes(code) { code = it }
            }
        } else {
            if (signup) {
                OutlinedTextField(name, { name = it }, label = { Text("Full name") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
            }
            OutlinedTextField(
                email, { email = it }, label = { Text("Email") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                pass, { pass = it }, label = { Text("Password") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
            )
        }

        if (msg.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(msg, color = if (msg.startsWith("Code sent")) Cocoa500 else Color(0xFFB3261E), fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                msg = ""
                if (mode == "phone") {
                    val e164 = Rides.toE164(phone)
                    if (e164 == null) { msg = "Enter a valid number like 0300-1234567."; return@Button }
                    scope.launch {
                        busy = true
                        if (!sent) {
                            val e = Rides.sendOtp(e164, signup)
                            if (e != null) msg = (if (e.contains("Signups not allowed", true)) "No account found. Please sign up first." else e) else { sent = true; msg = "Code sent by SMS to " + e164 }
                        } else {
                            val r = Rides.verifyOtp(e164, code.trim())
                            val s = r.session
                            if (s != null) onDone(s) else msg = r.message ?: "Wrong or expired code."
                        }
                        busy = false
                    }
                } else {
                    if (!email.contains("@")) { msg = "Enter a valid email."; return@Button }
                    if (pass.length < 6) { msg = "Password must be at least 6 characters."; return@Button }
                    if (signup && name.isBlank()) { msg = "Enter your full name."; return@Button }
                    scope.launch {
                        busy = true
                        val r = if (signup) Api.signUp(email.trim(), pass, name.trim()) else Api.signIn(email.trim(), pass)
                        busy = false
                        val s = r.session
                        if (s != null) onDone(s) else msg = if (r.message?.contains("Invalid login", true) == true) "Wrong email or password. No account yet? Please sign up." else r.message ?: "Could not continue."
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Cream50, strokeWidth = 2.dp)
            else Text(
                if (mode == "phone") (if (sent) "Verify code" else "Send code") else (if (signup) "Create account" else "Log in"),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (mode == "phone" && sent) {
            TextButton(onClick = { sent = false; code = ""; msg = "" }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Change number", color = Copper600) }
        }

    }
}
// ---------- Gate: profile check, CNIC form when gender is not set yet ----------
@Composable
fun GateScreen(session: Session, onSession: (Session) -> Unit, onApproved: () -> Unit, onLogout: () -> Unit) {
    var state by remember { mutableStateOf("loading") }
    var info by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var cnic by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val fc = fieldColors()

    LaunchedEffect(tick) {
        state = "loading"
        var s = session
        var r = Api.profile(s)
        if (r.unauthorized) {
            val fresh = Api.refresh(s.refreshToken)
            if (fresh != null) { s = fresh; onSession(fresh); r = Api.profile(s) }
        }
        val err = r.error
        if (err != null) { state = "error"; info = err }
        else if (r.gender == null) { state = "cnic"; if (name.isBlank()) name = r.fullName ?: "" }
        else if (r.cnicStatus == "approved") onApproved()
        else { state = "pending"; status = r.cnicStatus ?: "pending" }
    }

    SoftPage {
        Brand()
        Spacer(Modifier.height(40.dp))
        when (state) {
            "loading" -> Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Copper600) }
            "error" -> {
                Text("Hmm.", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
                Spacer(Modifier.height(8.dp))
                Text(info, color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { tick++ }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("Try again") }
                TextButton(onClick = onLogout) { Text("Log out", color = Copper600) }
            }
            "cnic" -> {
                Text("Verify your", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Cocoa900)
                Text("CNIC.", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Copper600)
                Spacer(Modifier.height(10.dp))
                Text("Needed once. It decides which rides you can see (male or female). We store only a secure hash, never the number.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Full name (as on CNIC)") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    cnic, { cnic = it }, label = { Text("CNIC 35202-1234567-1") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                if (msg.isNotEmpty()) { Spacer(Modifier.height(10.dp)); Text(msg, color = Color(0xFFB3261E), fontSize = 13.sp) }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        msg = ""
                        if (cnic.filter { it.isDigit() }.length != 13) { msg = "CNIC must be 13 digits."; return@Button }
                        if (name.trim().length < 3) { msg = "Enter your full name."; return@Button }
                        scope.launch {
                            busy = true
                            val e = Rides.submitCnic(session, cnic, name.trim())
                            busy = false
                            if (e != null) msg = e else tick++
                        }
                    },
                    enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Cream50, strokeWidth = 2.dp)
                    else Text("Verify", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onLogout, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Log out", color = Copper600) }
            }
            else -> {
                Text("Almost", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
                Text("there.", style = MaterialTheme.typography.displayLarge, color = Copper600)
                Spacer(Modifier.height(12.dp))
                Text("Your CNIC is under review (" + status + "). You can book once it is approved.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { tick++ }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) {
                    Text("Check again", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onApproved, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Skip for now (testing)", color = Copper600) }
                TextButton(onClick = onLogout, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Log out", color = Copper600) }
            }
        }
    }
}

// six boxes for the SMS code; one hidden text field underneath does the typing
@Composable
private fun CodeBoxes(code: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        value = code, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(6)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.focusRequester(focus),
        decorationBox = { inner ->
            Box {
                Box(Modifier.size(1.dp)) { inner() }
                Row(Modifier.fillMaxWidth().clickable { focus.requestFocus() }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 6) {
                        val on = i == code.length
                        Box(
                            Modifier.weight(1f).height(56.dp).background(Color.White, RoundedCornerShape(12.dp))
                                .border(if (on) 2.dp else 1.dp, if (on) Copper600 else LineSoft, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Text(code.getOrNull(i)?.toString() ?: "", style = MaterialTheme.typography.titleLarge, color = Cocoa900) }
                    }
                }
            }
        },
    )
}