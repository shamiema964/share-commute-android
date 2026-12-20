package com.example.sharecommute.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import org.osmdroid.util.GeoPoint

private val Red2 = Color(0xFFB3261E)

@Composable
private fun PBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Cream50, RoundedCornerShape(16.dp)).border(1.dp, LineSoft, RoundedCornerShape(16.dp)).padding(12.dp),
        content = content,
    )
}

@Composable
private fun PBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
    ) { Text(text) }
}

@Composable
private fun pfc() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft,
    focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900, focusedLabelColor = Copper600,
)

private fun shortLbl(s: String): String = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(2).joinToString(", ")

private fun shMillis(s: String?): Long? =
    if (s == null) null else try { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() } catch (e: Exception) { null }

private fun shDist(a: GeoPoint, lat: Double, lng: Double): Double {
    val dLat = Math.toRadians(lat - a.latitude)
    val dLng = Math.toRadians(lng - a.longitude)
    val x = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(a.latitude)) * Math.cos(Math.toRadians(lat)) * Math.sin(dLng / 2) * Math.sin(dLng / 2)
    return 2 * 6371.0 * Math.asin(Math.sqrt(x))
}

private fun navigateTo(ctx: Context, lat: Double, lng: Double) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng))) } catch (e: Exception) { }
}

private data class Stop(
    val id: String, val name: String, val fromLabel: String, val toLabel: String,
    val fromLat: Double, val fromLng: Double, val toLat: Double, val toLng: Double,
    val order: Int?, val arrivedAt: String?, val pickupLeftAt: String?, val droppedAt: String?, val fare: Int?, val isHost: Boolean,
)

// ---------- rider: every passenger on the vehicle, in pickup order ----------
@Composable
fun StopsPanel(
    session: Session, host: DriverTrip, data: StopsData, pos: GeoPoint?, now: Long, testMode: Boolean,
    onJump: (Double, Double) -> Unit, onChanged: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val rate = when (host.vehicleType) { "bike", "auto" -> 10; "economy" -> 12; else -> 15 }

    val stops = ArrayList<Stop>()
    stops.add(Stop(host.id, "Booking passenger", host.fromLabel, host.toLabel, host.fromLat, host.fromLng, host.toLat, host.toLng, data.hostOrder, host.arrivedAt, host.pickupLeftAt, host.droppedAt, host.finalFare ?: host.offeredFare, true))
    data.riders.forEach { c ->
        stops.add(Stop(c.id, c.name, c.fromLabel, c.toLabel, c.fromLat, c.fromLng, c.toLat, c.toLng, c.order, c.arrivedAt, c.pickupLeftAt, c.droppedAt, c.fare, false))
    }
    val sorted = stops.sortedBy { it.order ?: 99 }
    val nextId = sorted.firstOrNull { it.pickupLeftAt == null }?.id
    val total = sorted.sumOf { it.fare ?: 0 }

    fun act(fn: String, id: String) {
        scope.launch {
            busy = true; msg = ""
            val e = Drive.rpc(session, fn, id)
            busy = false
            if (e != null) msg = e
            onChanged()
        }
    }

    Text("Stops in order", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
    Text("Ride total Rs. " + total + ". Each passenger pays the amount shown (cash).", color = Cocoa500, fontSize = 12.sp)
    sorted.forEachIndexed { i, s ->
        val pickedUp = s.pickupLeftAt != null
        Spacer(Modifier.height(8.dp))
        PBox {
            Text("Stop " + (i + 1) + ": " + s.name + (if (s.id == nextId) "  (next)" else ""), color = Cocoa900, style = MaterialTheme.typography.titleMedium)
            Text("Pickup: " + shortLbl(s.fromLabel), color = Cocoa500, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Drop-off: " + shortLbl(s.toLabel), color = Cocoa500, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (s.fare != null) Text("Pays Rs. " + s.fare, color = Copper600, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            if (s.droppedAt != null) {
                Text("Dropped off", color = Copper600, fontSize = 13.sp)
            } else if (pickedUp) {
                if (pos != null) Text("%.1f".format(shDist(pos, s.toLat, s.toLng)) + " km to the drop-off. It ends by itself within 150 m.", color = Cocoa500, fontSize = 12.sp)
                Row {
                    TextButton(onClick = { navigateTo(ctx, s.toLat, s.toLng) }) { Text("Navigate to drop-off", color = Copper600) }
                    if (testMode) TextButton(onClick = { onJump(s.toLat, s.toLng) }) { Text("Jump to drop-off", color = Copper600) }
                }
            } else {
                val arrivedMs = shMillis(s.arrivedAt)
                val secs = if (arrivedMs != null) Math.max(0L, (now - arrivedMs) / 1000) else 0L
                val waitMin = Math.min(15, Math.max(0, Math.ceil((secs - 300) / 60.0).toInt()))
                if (s.arrivedAt != null) {
                    Text(
                        if (secs < 300) "Free waiting " + ((300 - secs) / 60) + ":" + ("%02d".format((300 - secs) % 60))
                        else "Waiting fee Rs. " + (waitMin * rate) + " so far (Rs. " + rate + "/min)",
                        color = Cocoa900, style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    PBtn("Passenger on board", enabled = !busy) { act("driver_pickup_done", s.id) }
                    if (secs >= 600) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { act("driver_no_show", s.id) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
                            Text("Did not come (fee Rs. 100)", color = Red2)
                        }
                    }
                } else {
                    PBtn("I have arrived at " + s.name + "'s pickup", enabled = !busy) { act("driver_arrived", s.id) }
                    Text("Works only within 150 m of this pickup. The first 5 minutes of waiting are free.", color = Cocoa500, fontSize = 12.sp)
                }
                Row {
                    TextButton(onClick = { navigateTo(ctx, s.fromLat, s.fromLng) }) { Text("Navigate to pickup", color = Copper600) }
                    if (testMode) TextButton(onClick = { onJump(s.fromLat, s.fromLng) }) { Text("Jump to pickup", color = Copper600) }
                }
            }
        }
    }
    if (msg.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(msg, color = Red2, fontSize = 13.sp) }
}

// ---------- host: other passengers on the same road ----------
@Composable
fun CandidatesSection(session: Session, rideId: String, status: String, pickedUp: Boolean) {
    val scope = rememberCoroutineScope()
    var joiner by remember(rideId) { mutableStateOf(false) }
    var cands by remember(rideId) { mutableStateOf<List<Cand>>(emptyList()) }
    var invited by remember(rideId) { mutableStateOf<Set<String>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    LaunchedEffect(rideId) {
        joiner = Share.isJoiner(session, rideId)
        while (!joiner) {
            cands = More.candidates(session, rideId)
            delay(15000)
        }
    }
    val canInvite = !pickedUp && (status == "open" || status == "accepted")
    if (joiner || !canInvite || cands.isEmpty()) return

    Spacer(Modifier.height(10.dp))
    PBox {
        Text("People going your way", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
        Text("Invite them and the fare is split by distance. Your total never goes up.", color = Cocoa500, fontSize = 12.sp)
        cands.forEach { c ->
            Spacer(Modifier.height(8.dp))
            Text(shortLbl(c.fromLabel) + " to " + shortLbl(c.toLabel), color = Cocoa900, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(c.overlap.toString() + "% on your route | about " + c.detourKm + " km detour", color = Cocoa500, fontSize = 12.sp)
            if (invited.contains(c.id)) {
                Text("Invite sent, waiting for them", color = Copper600, fontSize = 12.sp)
            } else {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            busy = true; msg = ""
                            val e = More.invite(session, rideId, c.id)
                            busy = false
                            if (e != null) msg = e else invited = invited + c.id
                        }
                    },
                    enabled = !busy, shape = RoundedCornerShape(12.dp),
                ) { Text("Invite", color = Cocoa900) }
            }
        }
        if (msg.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(msg, color = Copper600, fontSize = 13.sp) }
    }
}

// ---------- passenger: my own share state (invite from a rider / waiting for approval / joined) ----------
@Composable
fun MyShareSection(session: Session, rideId: String) {
    val scope = rememberCoroutineScope()
    var mj by remember(rideId) { mutableStateOf<MyJoin?>(null) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(rideId) { while (true) { mj = More.myJoin(session, rideId); delay(4000) } }
    val j = mj ?: return

    Spacer(Modifier.height(10.dp))
    PBox {
        when (j.status) {
            "invited" -> {
                Text("Someone is going your way", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                Text("A rider's passenger invited you to share. Your fare would be Rs. " + j.fare + ", split by distance." + (if (j.extraMin > 0) " Adds about " + j.extraMin + " min." else ""), color = Cocoa500, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { scope.launch { busy = true; msg = ""; val e = More.answer(session, j.id, true); busy = false; if (e != null) msg = e } },
                        enabled = !busy, shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                    ) { Text("Join and share") }
                    OutlinedButton(
                        onClick = { scope.launch { busy = true; msg = ""; val e = More.answer(session, j.id, false); busy = false; if (e != null) msg = e } },
                        enabled = !busy, shape = RoundedCornerShape(12.dp),
                    ) { Text("No, ride solo", color = Cocoa900) }
                }
            }
            "pending_driver" -> {
                Text("Waiting for the rider to approve you", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                Text("Your fare would be Rs. " + j.fare + ". The rider has to approve because the route changes a little.", color = Cocoa500, fontSize = 13.sp)
            }
            else -> {
                Text("Shared ride", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                Text("Your fare is Rs. " + j.fare + ", split by the distance you ride. You never pay more than riding alone.", color = Cocoa500, fontSize = 13.sp)
            }
        }
        if (msg.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(msg, color = Red2, fontSize = 13.sp) }
    }
}

private fun lastKnown(ctx: Context): Pair<Double, Double>? {
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    return try {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        if (l == null) null else Pair(l.latitude, l.longitude)
    } catch (e: Exception) { null }
}

// ---------- SOS: WhatsApp the emergency contact with the live location, plus police and rescue ----------
@Composable
fun SosRow(session: Session, rideId: String, tripText: String, known: Pair<Double, Double>? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var contact by remember { mutableStateOf<Contact?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        contact = More.emergency(session)
        name = contact?.name ?: ""
        phone = contact?.phone ?: ""
        loaded = true
        if (contact == null || contact?.phone.isNullOrBlank()) editing = true
    }

    fun dial(n: String) { try { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + n))) } catch (e: Exception) { } }

    fun sendSos() {
        scope.launch {
            val c = contact
            if (c == null || c.phone.isBlank()) { msg = "Add an emergency contact first."; editing = true; return@launch }
            val e164 = Rides.toE164(c.phone)
            if (e164 == null) { msg = "The emergency number must look like 0300-1234567."; editing = true; return@launch }
            val loc = known ?: lastKnown(ctx)
            More.logSos(session, rideId, loc?.first, loc?.second)
            val maps = if (loc != null) "https://maps.google.com/?q=" + loc.first + "," + loc.second else "(location unavailable)"
            val who = c.fullName.ifBlank { "your contact" }
            val text = "EMERGENCY from " + who + " (Share Commute).\nI need help now.\nLocation: " + maps + "\n" + tripText + "\nPlease call me or contact police 15."
            val url = "https://wa.me/" + e164.removePrefix("+") + "?text=" + Uri.encode(text)
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); msg = "" } catch (e: Exception) { msg = "Could not open WhatsApp." }
        }
    }

    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = { sendSos() }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Red2, contentColor = Color.White)) { Text("SOS") }
        OutlinedButton(onClick = { dial("1122") }, shape = RoundedCornerShape(12.dp)) { Text("Rescue 1122", color = Red2, fontSize = 12.sp) }
    }
    if (loaded && !editing && contact != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Emergency contact: " + (contact?.name ?: "") + " " + (contact?.phone ?: ""), color = Cocoa500, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = { editing = true }) { Text("Change", color = Copper600, fontSize = 12.sp) }
        }
    }
    if (editing) {
        Text("SOS sends your live location to this person on WhatsApp.", color = Cocoa500, fontSize = 12.sp)
        OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Emergency contact name") }, shape = RoundedCornerShape(16.dp), colors = pfc(), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        OutlinedTextField(phone, { phone = it }, singleLine = true, label = { Text("WhatsApp number 03XX...") }, shape = RoundedCornerShape(16.dp), colors = pfc(), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        Spacer(Modifier.height(6.dp))
        PBtn(if (busy) "Saving..." else "Save contact", enabled = !busy && name.isNotBlank() && phone.isNotBlank()) {
            scope.launch {
                if (Rides.toE164(phone) == null) { msg = "The number must look like 0300-1234567."; return@launch }
                busy = true; msg = ""
                val e = More.saveEmergency(session, name.trim(), phone.trim())
                busy = false
                if (e != null) msg = e else { contact = Contact(name.trim(), phone.trim(), contact?.fullName ?: ""); editing = false }
            }
        }
    }
    if (msg.isNotEmpty()) Text(msg, color = Red2, fontSize = 12.sp)
}