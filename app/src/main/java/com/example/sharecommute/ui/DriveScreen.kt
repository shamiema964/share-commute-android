package com.example.sharecommute.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.sharecommute.data.*
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun distKm(a: GeoPoint, lat: Double, lng: Double): Double {
    val dLat = Math.toRadians(lat - a.latitude)
    val dLng = Math.toRadians(lng - a.longitude)
    val x = Math.pow(Math.sin(dLat / 2), 2.0) + Math.cos(Math.toRadians(a.latitude)) * Math.cos(Math.toRadians(lat)) * Math.pow(Math.sin(dLng / 2), 2.0)
    return 2 * 6371.0 * Math.asin(Math.sqrt(x))
}

private fun millis(iso: String?): Long? = try {
    if (iso == null) null else {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        f.parse(iso.take(19))?.time
    }
} catch (e: Exception) { null }

@Composable
private fun dfc() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft,
    focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
    cursorColor = Copper600, focusedLabelColor = Copper600, unfocusedLabelColor = Cocoa500,
    focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900,
)

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(if (checked) Color(0xFF2E9E5B) else LineSoft, androidx.compose.foundation.shape.CircleShape)); Spacer(Modifier.width(8.dp)); Text(label, Modifier.weight(1f), color = Cocoa900, style = MaterialTheme.typography.titleSmall)
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF2E9E5B), checkedThumbColor = Color.White))
    }
}

@Composable
private fun RegisterVehicle(session: Session, onDone: (VehicleInfo) -> Unit) {
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    var licNo by remember { mutableStateOf("") }
    var licExpiry by remember { mutableStateOf("") }
    var licUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var regUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val pickLic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u -> if (u != null) licUri = u }
    val pickReg = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { u -> if (u != null) regUri = u }
    var type by remember { mutableStateOf("economy") }
    var model by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val fc = dfc()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(24.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Drive with", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Cocoa900)
        Text("Share Commute.", style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Copper600)
        Spacer(Modifier.height(10.dp))
        Text("Register your vehicle once. After approval you can receive ride requests near you.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VEHICLES.forEach { v ->
                FilterChip(
                    selected = type == v.key, onClick = { type = v.key }, label = { Text(v.label, fontSize = 12.sp) }, modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Peach, selectedLabelColor = Cocoa900),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(model, { model = it }, label = { Text("Model (e.g. Suzuki Alto 2021)") }, singleLine = true, shape = RoundedCornerShape(18.dp), colors = fc, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(plate, { plate = it }, label = { Text("Number plate (e.g. LEC-22-4819)") }, singleLine = true, shape = RoundedCornerShape(18.dp), colors = fc, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Text("Driving licence", style = MaterialTheme.typography.titleMedium, color = Cocoa900)
        Text("Needed once. Our team checks it before you can take rides.", color = Cocoa500, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(licNo, { licNo = it }, label = { Text("Licence number") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(licExpiry, { licExpiry = it }, label = { Text("Expiry date (YYYY-MM-DD)") }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = fc, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { pickLic.launch("image/*") }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp)) {
            Text(if (licUri == null) "Add photo of your licence" else "Licence photo added", color = Cocoa900)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { pickReg.launch("image/*") }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp)) {
            Text(if (regUri == null) "Add photo of vehicle registration" else "Registration photo added", color = Cocoa900)
        }
        if (err.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(err, color = Color(0xFFB3261E), fontSize = 13.sp) }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                err = ""
                if (model.trim().length < 2 || plate.trim().length < 4) { err = "Enter model and plate."; return@Button }
                val expOk = try { java.time.LocalDate.parse(licExpiry.trim()).isAfter(java.time.LocalDate.now()) } catch (e: Exception) { false }
                if (licNo.trim().length < 5) { err = "Enter your driving licence number."; return@Button }
                if (!expOk) { err = "Enter a future expiry date like 2028-05-31."; return@Button }
                if (licUri == null || regUri == null) { err = "Add a photo of your licence and of the vehicle registration."; return@Button }
                scope.launch {
                    busy = true
                    val r = Licence.registerWithDocs(appCtx, session, type, model.trim(), plate.trim(), licNo.trim(), licExpiry.trim(), licUri!!, regUri!!)
                    busy = false
                    val v = r.first
                    if (v != null) onDone(v) else err = r.second ?: "Failed."
                }
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Cream50, strokeWidth = 2.dp)
            else Text("Register vehicle", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun DriveScreen(session: Session) {
    var loaded by remember { mutableStateOf(false) }
    var vehicle by remember { mutableStateOf<VehicleInfo?>(null) }
    var myName by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        vehicle = Drive.vehicle(session)
        myName = Api.profile(session).fullName ?: ""
        loaded = true
    }
    val v = vehicle
    when {
        !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Copper600) }
        v == null -> RegisterVehicle(session) { vehicle = it }
        !v.approved -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Almost", style = MaterialTheme.typography.displayLarge, color = Cocoa900)
            Text("there.", style = MaterialTheme.typography.displayLarge, color = Copper600)
            Spacer(Modifier.height(12.dp))
            Text(v.model + " (" + v.plate + ") is waiting for approval. You can go online as soon as it is approved.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            Button(onClick = { tick++ }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) {
                Text("Check again", style = MaterialTheme.typography.titleMedium)
            }
        }
        else -> DriveMain(session, v, myName)
    }
}

@Composable
private fun DriveMain(session: Session, vehicle: VehicleInfo, myName: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var online by remember { mutableStateOf(false) }
    var testMode by remember { mutableStateOf(false) }; val isDebug = (androidx.compose.ui.platform.LocalContext.current.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    var pos by remember { mutableStateOf<GeoPoint?>(null) }
    var reqs by remember { mutableStateOf<List<OpenReq>>(emptyList()) }
    var offers by remember { mutableStateOf<List<MyOffer>>(emptyList()) }
    var reviewed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var counter by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var notes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var stars by remember { mutableStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var hasPerm by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> hasPerm = ok }
    val dropTried = remember { mutableSetOf<String>() }

    val active = offers.firstOrNull { it.status == "accepted" && it.ride != null && (it.ride.status == "accepted" || it.ride.status == "ongoing") }
    val toRate = offers.firstOrNull { it.status == "accepted" && it.ride != null && it.ride.status == "done" && !reviewed.contains(it.requestId) }
    val trip = active?.ride
    val mine = reqs.filter { it.vehicleType == vehicle.type }
    var pStats by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var coRiders by remember { mutableStateOf(StopsData(null, emptyList())) }
    LaunchedEffect(mine.joinToString(",") { it.passengerId }) { pStats = More.statsFor(session, mine.map { it.passengerId }, pStats) }

    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }

    // real GPS (not in test mode)
    DisposableEffect(online, testMode, hasPerm) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { pos = GeoPoint(location.latitude, location.longitude) }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("old callback")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        if (online && !testMode && hasPerm) {
            try {
                for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                    if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 3000L, 0f, listener)
                }
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { pos = GeoPoint(it.latitude, it.longitude) }
            } catch (e: SecurityException) { }
        }
        onDispose { lm.removeUpdates(listener) }
    }
    // save my position every 5 seconds so the passenger can follow the car
    LaunchedEffect(online) {
        while (online) {
            val p = pos
            if (p != null) Drive.upsertLocation(session, p.latitude, p.longitude)
            delay(5000)
        }
    }
    // every 4 seconds: my offers/trips and nearby requests
    LaunchedEffect(Unit) {
        while (true) {
            offers = Drive.myOffers(session)
            reviewed = Drive.reviewedIds(session)
            val actv = offers.firstOrNull { it.status == "accepted" && it.ride != null && (it.ride.status == "accepted" || it.ride.status == "ongoing") }
            coRiders = if (actv != null) More.stops(session, actv.requestId) else StopsData(null, emptyList())
            val p = pos
            if (online && p != null) reqs = Drive.nearby(session, p.latitude, p.longitude, 6.0)
            else if (!online) reqs = emptyList()
            delay(4000)
        }
    }
    // the trip ends by itself near the drop-off
    LaunchedEffect(pos, trip?.id, trip?.pickupLeftAt, trip?.droppedAt, now / 5000) {
        val t = trip
        val p = pos
        if (t != null && p != null && t.pickupLeftAt != null && t.droppedAt == null && !dropTried.contains(t.id) && distKm(p, t.toLat, t.toLng) <= 0.12) {
            dropTried.add(t.id)
            Drive.upsertLocation(session, p.latitude, p.longitude)
            val e = Drive.rpc(session, "driver_drop_done", t.id)
            if (e != null) { dropTried.remove(t.id); msg = e } else msg = ""
            offers = Drive.myOffers(session)
        }
    }

    // the trip of every extra passenger ends by itself near their drop-off
    LaunchedEffect(pos, coRiders, now / 5000) {
        val p = pos
        val hid = trip?.id
        if (p != null && hid != null) {
            for (c in coRiders.riders) {
                if (c.pickupLeftAt != null && c.droppedAt == null && !dropTried.contains(c.id) && distKm(p, c.toLat, c.toLng) <= 0.12) {
                    dropTried.add(c.id)
                    Drive.upsertLocation(session, p.latitude, p.longitude)
                    val e = Drive.rpc(session, "driver_drop_done", c.id)
                    if (e != null) { dropTried.remove(c.id); msg = e } else msg = ""
                    offers = Drive.myOffers(session)
                    coRiders = More.stops(session, hid)
                }
            }
        }
    }

    fun act(fn: String, rid: String, status: String? = null) {
        scope.launch {
            busy = true; msg = ""
            val e = Drive.rpc(session, fn, rid, status)
            busy = false
            if (e != null) msg = e
            offers = Drive.myOffers(session)
        }
    }
    fun offer(r: OpenReq, fare: Int) {
        scope.launch {
            val p = pos
            val eta = if (p != null) Math.max(2, Math.round(distKm(p, r.fromLat, r.fromLng) * 1.4 / 0.4).toInt()) else 5
            val e = Drive.sendOffer(session, vehicle, myName, r, fare, eta)
            notes = notes + (r.id to (e ?: ("Offer sent: Rs. " + fare)))
            offers = Drive.myOffers(session)
        }
    }

    val selReq = reqs.firstOrNull { it.id == selected }
    val mapPickup = if (trip != null) GeoPoint(trip.fromLat, trip.fromLng) else selReq?.let { GeoPoint(it.fromLat, it.fromLng) }
    val mapDrop = if (trip != null) GeoPoint(trip.toLat, trip.toLng) else selReq?.let { GeoPoint(it.toLat, it.toLng) }
    val line = remember(trip?.id, trip?.route?.size, selReq?.id) {
        ((trip?.route ?: selReq?.route) ?: emptyList()).map { GeoPoint(it.first, it.second) }
    }

    Box(Modifier.fillMaxSize()) {
        OsmMap(mapPickup, mapDrop, pos, line, { p -> if (testMode) pos = p }, Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .heightIn(max = 540.dp).verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).background(LineSoft, RoundedCornerShape(2.dp)))
            Spacer(Modifier.height(10.dp))
            if (trip != null) {
                // ---------- active trip ----------
                val arrivedMs = millis(trip.arrivedAt)
                val pickedUp = trip.pickupLeftAt != null
                val rate = when (trip.vehicleType) { "bike", "auto" -> 10; "economy" -> 12; else -> 15 }
                val secs = if (arrivedMs != null && !pickedUp) Math.max(0L, (now - arrivedMs) / 1000) else 0L
                val waitMin = Math.min(15, Math.max(0, Math.ceil((secs - 300) / 60.0).toInt()))
                val title = when {
                    trip.droppedAt != null -> "Destination reached"
                    pickedUp -> "Trip in progress"
                    trip.arrivedAt != null -> "Waiting for passenger"
                    else -> "Go to the pickup"
                }
                Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900)
                Spacer(Modifier.height(6.dp))
                RouteLines(trip.fromLabel, trip.stopsText, trip.toLabel)
                // toggles while on a trip
                Spacer(Modifier.height(6.dp))
                ToggleLine("Go online (shares your position)", online) { on ->
                    online = on
                    if (on && !testMode && !hasPerm) launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                if (isDebug) ToggleLine("Test mode (tap the map or use the jump buttons)", testMode) { testMode = it }
                if (isDebug && pos == null) Text("Your position is not set yet. In test mode use Jump to pickup or Jump to drop-off.", color = Copper600, fontSize = 12.sp)
                Text("Fare Rs. " + (trip.finalFare ?: trip.offeredFare), color = Copper600, style = MaterialTheme.typography.titleMedium)
                RiderShareSection(session, trip.id, trip.status)
                SosRow(session, trip.id, trip.fromLabel + " to " + trip.toLabel, pos?.let { Pair(it.latitude, it.longitude) })
                TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:15"))) }) { Text("Police 15", color = Color(0xFFB3261E)) }
                val p = pos
                if (p != null && trip.droppedAt == null) {
                    val d = if (pickedUp) distKm(p, trip.toLat, trip.toLng) else distKm(p, trip.fromLat, trip.fromLng)
                    Text("%.1f".format(d) + " km to the " + (if (pickedUp) "drop-off" else "pickup"), color = Cocoa500, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                if (coRiders.riders.isNotEmpty()) {
                    StopsPanel(session, trip, coRiders, pos, now, testMode, { la, ln -> pos = GeoPoint(la, ln) }, { scope.launch { offers = Drive.myOffers(session); coRiders = More.stops(session, trip.id) } })
                } else if (trip.droppedAt != null) {
                    Button(onClick = { act("driver_set_trip_status", trip.id, "done") }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("Complete trip") }
                } else if (pickedUp) {
                    Text("The trip ends by itself when you are within about 150 m of the drop-off.", color = Cocoa500, fontSize = 13.sp)
                } else if (trip.arrivedAt != null) {
                    Text(
                        if (secs < 300) "Free waiting " + ((300 - secs) / 60) + ":" + ("%02d".format((300 - secs) % 60))
                        else "Waiting fee Rs. " + (waitMin * rate) + " so far (Rs. " + rate + "/min)",
                        color = Cocoa900, style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { act("driver_pickup_done", trip.id) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("Passenger on board") }
                    if (secs >= 600) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { act("driver_no_show", trip.id) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp)) { Text("Did not come (fee Rs. 100)", color = Color(0xFFB3261E)) }
                    }
                } else {
                    Button(onClick = { act("driver_arrived", trip.id) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("I have arrived") }
                    Spacer(Modifier.height(6.dp))
                    Text("Works only when you are within 150 m of the pickup. The first 5 minutes of waiting are free.", color = Cocoa500, fontSize = 12.sp)
                }
                if (testMode) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pos = GeoPoint(trip.fromLat, trip.fromLng) }, modifier = Modifier.weight(1f)) { Text("Jump to pickup", fontSize = 12.sp) }
                        OutlinedButton(onClick = { pos = GeoPoint(trip.toLat, trip.toLng) }, modifier = Modifier.weight(1f)) { Text("Jump to drop-off", fontSize = 12.sp) }
                    }
                }
                if (msg.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(msg, color = Color(0xFFB3261E), fontSize = 13.sp) }
            } else if (toRate != null) {
                // ---------- rate the passenger ----------
                Text("Trip completed", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900)
                Spacer(Modifier.height(8.dp))
                Text("Rate your passenger", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                Row {
                    for (i in 1..5) {
                        Icon(if (i <= stars) Icons.Filled.Star else Icons.Filled.StarBorder, null, tint = Copper600, modifier = Modifier.size(38.dp).clickable { stars = i })
                    }
                }
                OutlinedTextField(comment, { comment = it }, label = { Text("Comment (optional)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = dfc(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            busy = true; msg = ""
                            val e = TripApi.review(session, toRate.requestId, stars, comment)
                            busy = false
                            if (e != null) msg = e else { stars = 0; comment = ""; reviewed = reviewed + toRate.requestId }
                        }
                    },
                    enabled = stars > 0 && !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                ) { Text("Send rating") }
                if (msg.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(msg, color = Color(0xFFB3261E), fontSize = 13.sp) }
            } else {
                // ---------- online / offline + requests ----------
                Text("Drive mode", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900)
                Text(vehicle.model + " | " + vehicle.plate, color = Cocoa500, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                ToggleLine("Go online", online) { on ->
                    online = on
                    if (on && !testMode && !hasPerm) launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                if (isDebug) ToggleLine("Test mode (tap the map to move yourself)", testMode) { testMode = it }
                Spacer(Modifier.height(6.dp))
                val p = pos
                if (!online) {
                    Text("You are offline. Turn on Go online to see requests within 6 km.", color = Cocoa500, fontSize = 13.sp)
                } else if (p == null) {
                    Text(if (testMode) "Test mode: tap the map to set your position." else if (!hasPerm) "Allow location to receive rides." else "Getting your GPS location...", color = Copper600, fontSize = 13.sp)
                } else if (mine.isEmpty()) {
                    Text("Online. No " + vehicle.type + " requests within 6 km yet.", color = Cocoa500, fontSize = 13.sp)
                } else {
                    mine.forEach { r ->
                        val c = counter[r.id] ?: r.fare
                        val existing = offers.firstOrNull { it.requestId == r.id }
                        val note = notes[r.id] ?: existing?.let { if (it.status == "sent") "Offer sent: Rs. " + it.fare else null }
                        val sel = selected == r.id
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                .background(if (sel) Peach else Color.White, RoundedCornerShape(12.dp))
                                .border(1.dp, if (sel) Copper600 else LineSoft, RoundedCornerShape(12.dp))
                                .clickable { selected = r.id }.padding(12.dp),
                        ) {
                            RouteLines(r.fromLabel, r.stopsText, r.toLabel)
                            Text(
                                "%.1f".format(r.km) + " km trip | " + "%.1f".format(distKm(p, r.fromLat, r.fromLng)) + " km to pickup" +
                                    (if (r.womenOnly) " | Women-only" else "") + (if (r.allowShare) " | Sharing OK" else ""),
                                color = Cocoa500, fontSize = 12.sp,
                            )
                            pStats[r.passengerId]?.let { Text("Passenger: " + it, color = Cocoa500, fontSize = 12.sp) }
                            Text("Passenger offers Rs. " + r.fare, color = Copper600, style = MaterialTheme.typography.titleMedium)
                            if (note != null) Text(note, color = if (note.startsWith("Offer sent")) Cocoa900 else Color(0xFFB3261E), fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = { offer(r, r.fare) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("Accept Rs. " + r.fare) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { counter = counter + (r.id to Math.max(10, c - 10)) }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("-10") }
                                Text("  Rs. " + c + "  ", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = { counter = counter + (r.id to (c + 10)) }, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("+10") }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { offer(r, c) }, shape = RoundedCornerShape(12.dp)) { Text("Counter") }
                            }
                        }
                    }
                }
                if (msg.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(msg, color = Color(0xFFB3261E), fontSize = 13.sp) }
            }
        }
    }
}