package com.example.sharecommute.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.sharecommute.data.*
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ErrRed = Color(0xFFB3261E)

internal fun shareText(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(i, "Share with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun statusLabel(s: String): String = when (s) {
    "pending_driver" -> "Waiting for the rider to approve"
    "accepted" -> "Joined"
    "invited" -> "Invited, waiting for an answer"
    else -> s
}

@Composable
private fun SBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
    ) { Text(text) }
}

@Composable
private fun sfc() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft,
    focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900, focusedLabelColor = Copper600,
)

@Composable
private fun SBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Cream50, RoundedCornerShape(16.dp)).border(1.dp, LineSoft, RoundedCornerShape(16.dp)).padding(12.dp),
        content = content,
    )
}

// ---------- passenger who booked the ride: invite link before the trip, ride code during the trip ----------
@Composable
fun HostShareSection(session: Session, rideId: String, status: String, pickedUp: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var joiner by remember(rideId) { mutableStateOf(false) }
    var joins by remember(rideId) { mutableStateOf<List<ShareJoin>>(emptyList()) }
    var url by remember(rideId) { mutableStateOf<String?>(null) }
    var code by remember(rideId) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    LaunchedEffect(rideId) {
        joiner = Share.isJoiner(session, rideId)
        while (!joiner) { joins = Share.joins(session, rideId); delay(4000) }
    }
    if (joiner) return

    val canInvite = !pickedUp && (status == "open" || status == "accepted")
    Spacer(Modifier.height(12.dp))
    SBox {
        Text("Share this ride", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
        Text("Everyone pays by the distance they ride. Your total never goes up when someone joins.", color = Cocoa500, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        if (canInvite) {
            val u = url
            if (u == null) {
                SBtn(if (busy) "Please wait..." else "Get invite link", enabled = !busy) {
                    scope.launch {
                        busy = true; err = ""
                        val r = Share.link(session, rideId)
                        busy = false
                        val e = r.second
                        if (e != null) err = e else url = r.first
                    }
                }
            } else {
                Text(u, color = Cocoa900, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                SBtn("Send link (WhatsApp, SMS...)") { shareText(ctx, "Join my ride on Share Commute and split the fare: " + u) }
                TextButton(onClick = { url = null }) { Text("New link for another person", color = Copper600) }
            }
        }
        if (status == "ongoing") {
            val c = code
            if (c == null) {
                SBtn(if (busy) "Please wait..." else "Get ride code", enabled = !busy) {
                    scope.launch {
                        busy = true; err = ""
                        val r = Share.liveCode(session, rideId)
                        busy = false
                        val e = r.second
                        if (e != null) err = e else code = r.first
                    }
                }
            } else {
                Text("Ride code", color = Cocoa500, fontSize = 12.sp)
                Text(c, style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp), color = Cocoa900)
                Text("Someone waiting at a stop on the route can type this code to board.", color = Cocoa500, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { code = null }) { Text("New code for another person", color = Copper600) }
                SBtn("Share code") { shareText(ctx, "Ride code " + c + ". In Share Commute tap 'Have a ride code or invite link?' and enter it.") }
            }
        }
        joins.forEach { j ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(j.name + ": " + j.from + " to " + j.to, color = Cocoa900, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Rs. " + j.fare + " | " + statusLabel(j.status), color = Copper600, fontSize = 12.sp)
                }
                if (!pickedUp) {
                    TextButton(onClick = {
                        scope.launch {
                            val e = Share.remove(session, j.id)
                            if (e != null) err = e
                            joins = Share.joins(session, rideId)
                        }
                    }) { Text("Remove", color = ErrRed) }
                }
            }
        }
        if (err.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(err, color = ErrRed, fontSize = 13.sp) }
    }
}

// ---------- rider: approve or decline joiners, see the extra passengers, ride code ----------
@Composable
fun RiderShareSection(session: Session, tripId: String, status: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var joins by remember(tripId) { mutableStateOf<List<ShareJoin>>(emptyList()) }
    var code by remember(tripId) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    LaunchedEffect(tripId) { while (true) { joins = Share.joins(session, tripId); delay(4000) } }

    val pending = joins.filter { it.status == "pending_driver" }
    val onboard = joins.filter { it.status == "accepted" }
    if (pending.isEmpty() && onboard.isEmpty() && status != "ongoing") return

    Spacer(Modifier.height(8.dp))
    SBox {
        Text("Shared ride", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
        pending.forEach { j ->
            Spacer(Modifier.height(8.dp))
            Text(j.name + " wants to join", color = Cocoa900, fontSize = 14.sp)
            Text(j.from + " to " + j.to + " | Rs. " + j.fare + (if (j.extraMin > 0) " | adds about " + j.extraMin + " min" else ""), color = Cocoa500, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                Button(
                    onClick = { scope.launch { busy = true; err = ""; val e = Share.driverAnswer(session, j.id, true); busy = false; if (e != null) err = e; joins = Share.joins(session, tripId) } },
                    enabled = !busy, shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                ) { Text("Approve") }
                OutlinedButton(
                    onClick = { scope.launch { busy = true; err = ""; val e = Share.driverAnswer(session, j.id, false); busy = false; if (e != null) err = e; joins = Share.joins(session, tripId) } },
                    enabled = !busy, shape = RoundedCornerShape(50),
                ) { Text("Decline", color = ErrRed) }
            }
        }
        if (onboard.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Extra passengers", color = Cocoa500, fontSize = 12.sp)
            onboard.forEach { j ->
                Text(j.name + ": " + j.from + " to " + j.to + " | Rs. " + j.fare, color = Cocoa900, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (status == "ongoing") {
            Spacer(Modifier.height(8.dp))
            val c = code
            if (c == null) {
                SBtn(if (busy) "Please wait..." else "Get ride code", enabled = !busy) {
                    scope.launch {
                        busy = true; err = ""
                        val r = Share.liveCode(session, tripId)
                        busy = false
                        val e = r.second
                        if (e != null) err = e else code = r.first
                    }
                }
            } else {
                Text("Ride code", color = Cocoa500, fontSize = 12.sp)
                Text(c, style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp), color = Cocoa900)
                TextButton(onClick = { code = null }) { Text("New code for another person", color = Copper600) }
                SBtn("Share code") { shareText(ctx, "Ride code " + c + ". In Share Commute tap 'Have a ride code or invite link?' and enter it.") }
            }
        }
        if (err.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(err, color = ErrRed, fontSize = 13.sp) }
    }
}

// ---------- passenger who joins with a code or a link ----------
@Composable
fun JoinPanel(session: Session, onClose: () -> Unit, onJoined: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(PendingJoin.take() ?: "") }
    var token by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<ShareInfo?>(null) }
    var from by remember { mutableStateOf<Pt?>(null) }
    var to by remember { mutableStateOf<Pt?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var preview by remember { mutableStateOf<SharePreview?>(null) }
    var joined by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    fun useMine() {
        locate(ctx) { p ->
            scope.launch {
                val n = Places.reverse(p.latitude, p.longitude) ?: "Pinned location"
                from = Pt(p.latitude, p.longitude, n)
                preview = null
            }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) useMine() }

    LaunchedEffect(query) {
        if (query.trim().length < 3) { results = emptyList(); return@LaunchedEffect }
        delay(450)
        results = Places.search(query.trim())
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Join a ride", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900, modifier = Modifier.weight(1f))
        TextButton(onClick = onClose) { Text("Close", color = Copper600) }
    }
    Spacer(Modifier.height(6.dp))

    val inf = info
    val done = joined
    if (done != null) {
        Text(if (done == "pending_driver") "Request sent" else "You joined the ride", style = MaterialTheme.typography.titleMedium, color = Cocoa900)
        Spacer(Modifier.height(4.dp))
        Text(
            if (done == "pending_driver") "The rider has to approve because the route changes a little. Your ride screen will update when they answer."
            else "Your ride screen shows your fare and the trip.",
            color = Cocoa500, fontSize = 13.sp,
        )
        Spacer(Modifier.height(10.dp))
        SBtn("Open my ride") { onJoined() }
    } else if (inf == null) {
        Text("Type the 6-character ride code or paste the invite link you were sent.", color = Cocoa500, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            input, { input = it }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            label = { Text("Ride code or link") }, colors = sfc(),
        )
        if (err.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(err, color = ErrRed, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
        SBtn(if (busy) "Checking..." else "Continue", enabled = !busy && input.trim().length >= 6) {
            scope.launch {
                busy = true; err = ""
                val t = Share.tokenFrom(input)
                val r = Share.info(session, t)
                busy = false
                val e = r.second
                if (e != null) err = e else { token = t; info = r.first }
            }
        }
    } else {
        SBox {
            Text(inf.hostName + "  |  " + (inf.rating?.let { "%.1f".format(it) } ?: "New") + " (" + inf.trips + " rides)", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
            Text("Going from " + inf.fromArea + " to " + inf.toArea, color = Cocoa500, fontSize = 13.sp)
            if (inf.womenOnly) Text("Women-only ride", color = Copper600, fontSize = 12.sp)
            if (inf.live) Text("This ride is already on the road. Pick a stop ahead of the vehicle (use my location if you are standing at it). The rider must approve.", color = Copper600, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (inf.blocked.isNotEmpty()) {
            Text(inf.blocked, color = ErrRed, fontSize = 14.sp)
        } else {
            val a = from
            val b = to
            if (a != null) Text("Pickup: " + a.label, color = Cocoa900, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (b != null) Text("Drop-off: " + b.label, color = Cocoa900, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a == null || b == null) {
                if (Config.MAPTILER_KEY.isNotBlank()) {
                    OutlinedTextField(
                        query, { query = it }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        label = { Text(if (a == null) "Search your pickup" else "Search your drop-off") }, colors = sfc(),
                    )
                    results.take(5).forEach { pl ->
                        Text(
                            pl.name, color = Cocoa900, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clickable {
                                val p = Pt(pl.lat, pl.lng, pl.name)
                                if (from == null) from = p else to = p
                                query = ""; results = emptyList(); preview = null
                            }.padding(vertical = 10.dp),
                        )
                    }
                } else {
                    Text("Place search needs the MapTiler key in Config.kt.", color = Cocoa500, fontSize = 12.sp)
                }
                if (a == null) {
                    TextButton(onClick = {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) useMine()
                        else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }) { Text("Use my location", color = Copper600) }
                }
            }
            if (a != null || b != null) {
                TextButton(onClick = { from = null; to = null; preview = null; query = ""; err = "" }) { Text("Change places", color = Copper600) }
            }
            if (a != null && b != null) {
                val pv = preview
                if (pv == null) {
                    SBtn(if (busy) "Checking..." else "Check my fare", enabled = !busy) {
                        scope.launch {
                            busy = true; err = ""
                            val r = Share.preview(session, token, a, b)
                            busy = false
                            val e = r.second
                            if (e != null) err = e else preview = r.first
                        }
                    }
                } else {
                    SBox {
                        Text("Your fare (cash)", color = Cocoa500, fontSize = 12.sp)
                        Text("Rs. " + pv.fare, style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp), color = Cocoa900)
                        Text("The host pays Rs. " + pv.hostFare + ". Ride total Rs. " + pv.total + ", split by distance.", color = Cocoa500, fontSize = 12.sp)
                        if (pv.extraMin > 0) Text("Adds about " + pv.extraMin + " min (" + "%.1f".format(pv.extraKm) + " km) to the trip.", color = Cocoa500, fontSize = 12.sp)
                        if (pv.needsDriver) Text("The rider must approve you because the route changes.", color = Copper600, fontSize = 12.sp)
                        Text("Waiting: 5 free minutes at your pickup, then a small fee per minute.", color = Cocoa500, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    SBtn(if (busy) "Joining..." else "Join this ride", enabled = !busy) {
                        scope.launch {
                            busy = true; err = ""
                            val r = Share.join(session, token, a, b)
                            busy = false
                            val e = r.second
                            if (e != null) err = e else joined = r.first ?: "accepted"
                        }
                    }
                }
            }
            if (err.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(err, color = ErrRed, fontSize = 13.sp) }
        }
    }
}