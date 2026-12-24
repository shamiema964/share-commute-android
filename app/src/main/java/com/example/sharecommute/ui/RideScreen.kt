package com.example.sharecommute.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.sharecommute.data.*
import com.example.sharecommute.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File

// OpenStreetMap by default. If MAPTILER_KEY is filled in Config.kt, MapTiler tiles are used instead.
private fun mapTiles(): OnlineTileSourceBase {
    val key = Config.MAPTILER_KEY
    if (key.isBlank()) return TileSourceFactory.MAPNIK
    return object : OnlineTileSourceBase("MapTilerStreets", 0, 20, 256, ".png", arrayOf("https://api.maptiler.com/maps/streets-v2/256/")) {
        override fun getTileURLString(pMapTileIndex: Long): String =
            baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex) + "/" + MapTileIndex.getY(pMapTileIndex) + ".png?key=" + key
    }
}

private fun pin(map: MapView, p: GeoPoint, label: String, color: Int): Marker = Marker(map).apply {
    position = p
    title = label
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
    val fresh = icon?.constantState?.newDrawable()?.mutate()
    if (fresh != null) {
        fresh.setTint(color)
        icon = fresh
    }
}

@Composable
internal fun OsmMap(
    pickup: GeoPoint?, drop: GeoPoint?, driver: GeoPoint?, line: List<GeoPoint>, onTap: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier, focus: GeoPoint? = null,
) {
    val tap = rememberUpdatedState(onTap)
    val lastFocus = remember { arrayOf<String?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { c ->
            val conf = Configuration.getInstance()
            conf.userAgentValue = "ShareCommute/1.0 (Android)"
            conf.osmdroidBasePath = File(c.filesDir, "osmdroid")
            conf.osmdroidTileCache = File(c.cacheDir, "osmdroid_tiles")
            MapView(c).apply {
                setTileSource(mapTiles())
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.ALWAYS)
                controller.setZoom(12.5)
                controller.setCenter(GeoPoint(31.5204, 74.3587))
                overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                        if (p != null) tap.value(p)
                        return true
                    }
                    override fun longPressHelper(p: GeoPoint?): Boolean = false
                }))
            }
        },
        update = { map ->
            map.overlays.removeAll { it is Marker || it is Polyline }
            if (line.size > 1) {
                map.overlays.add(Polyline().apply {
                    setPoints(line)
                    outlinePaint.color = 0xFFB8692D.toInt()
                    outlinePaint.strokeWidth = 10f
                })
            }
            if (pickup != null) map.overlays.add(pin(map, pickup, "Pickup", 0xFFB8692D.toInt()))
            if (drop != null) map.overlays.add(pin(map, drop, "Drop-off", 0xFF2E7D32.toInt()))
            if (driver != null) map.overlays.add(pin(map, driver, "Driver", 0xFF2F1B12.toInt()))
            val fitKey = if (line.size > 1) line.size.toString() + line[0].toString() + (driver != null) else ""
            if (fitKey.isNotEmpty() && map.tag != fitKey) {
                map.tag = fitKey
                map.zoomToBoundingBox(BoundingBox.fromGeoPoints(if (driver != null) line + driver else line), true, 140)
            }
            val fk = focus?.toString()
            if (focus != null && lastFocus[0] != fk) {
                lastFocus[0] = fk
                map.controller.setZoom(15.0)
                map.controller.animateTo(focus)
            }
            map.invalidate()
        },
    )
}

private class OneShot(val cb: (GeoPoint) -> Unit) : LocationListener {
    override fun onLocationChanged(location: Location) { cb(GeoPoint(location.latitude, location.longitude)) }
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("old callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
}

// my current position: a recent last-known fix, or ask for one fresh fix
internal fun locate(ctx: Context, onFix: (GeoPoint) -> Unit) {
    try {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val last = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).mapNotNull { p ->
            try { if (lm.isProviderEnabled(p)) lm.getLastKnownLocation(p) else null } catch (e: SecurityException) { null }
        }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 10 * 60 * 1000L) {
            onFix(GeoPoint(last.latitude, last.longitude))
            return
        }
        for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
            if (lm.isProviderEnabled(p)) {
                lm.requestSingleUpdate(p, OneShot(onFix), Looper.getMainLooper())
                return
            }
        }
        if (last != null) onFix(GeoPoint(last.latitude, last.longitude))
    } catch (e: SecurityException) { }
}

private fun iconFor(key: String): ImageVector = when (key) {
    "bike" -> Icons.Filled.TwoWheeler
    "auto" -> Icons.Filled.LocalTaxi
    "economy" -> Icons.Filled.DirectionsCar
    else -> Icons.Filled.Stars
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Cocoa900, fontSize = 14.sp)
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Copper600, checkedThumbColor = Color.White))
    }
}

@Composable
private fun TripCard(
    trip: Trip?, offers: List<Offer>, eta: Int?, busy: Boolean, err: String, reviewed: Boolean, joined: JoinedTrip?, dstats: Map<String, String>, onProfile: (String) -> Unit,
    onAccept: (Offer) -> Unit, onCancel: () -> Unit, onNew: () -> Unit, onChangeVehicle: () -> Unit, onReview: (Int, String) -> Unit,
) {
    val ctx = LocalContext.current
    var stars by remember { mutableStateOf(0) }
    var comment by remember { mutableStateOf("") }
    val st = trip?.status ?: "open"
    val pickedUp = trip?.pickupLeftAt != null
    val accepted = offers.firstOrNull { it.status == "accepted" }
    val title = when {
        st == "open" -> "Searching for " + (trip?.vehicleType?.replaceFirstChar { it.uppercase() } ?: "") + " riders"
        st == "done" -> "Trip completed"
        st == "cancelled" -> "Ride cancelled"
        trip?.droppedAt != null -> "You have reached your destination"
        pickedUp -> "Trip in progress"
        trip?.arrivedAt != null -> "Your rider has arrived"
        else -> "Driver is on the way"
    }
    Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900)
    Spacer(Modifier.height(8.dp))

    if (st == "open") {
        val sent = offers.filter { it.status == "sent" }
        if (sent.isEmpty()) {
            SearchScene()
            TextButton(onClick = onChangeVehicle, enabled = !busy) { Text("Change vehicle or fare", color = Copper600) }
        } else {
            sent.forEach { o ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Cream50, RoundedCornerShape(16.dp)).border(1.dp, LineSoft, RoundedCornerShape(16.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(o.driverName, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                        Text(o.vehicle + " | " + o.plate, color = Cocoa500, fontSize = 12.sp)
                        Text("Rs. " + o.fare + "  |  " + o.etaMin + " min away", color = Copper600, fontSize = 13.sp)
                        dstats[o.id]?.let { Text(it, color = Cocoa500, fontSize = 12.sp) }
                        TextButton(onClick = { onProfile(o.id) }, contentPadding = PaddingValues(0.dp)) { Text("Rider profile and reviews", color = Copper600, fontSize = 12.sp) }
                    }
                    Button(onClick = { onAccept(o) }, enabled = !busy, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) { Text("Accept") }
                }
            }
        }
    } else if (st == "accepted" || st == "ongoing") {
        if (accepted == null && joined != null) {
            Text(joined.driverName, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
            Text(joined.vehicle + " | " + joined.plate, color = Cocoa500, fontSize = 14.sp)
        }
        if (accepted != null) {
            Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).border(1.dp, LineSoft, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(Peach, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                    Text(accepted.driverName.trim().take(1).uppercase(), color = Cocoa700, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(accepted.driverName, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                    Text(accepted.vehicle + " | " + accepted.plate, color = Cocoa500, fontSize = 13.sp)
                }
                if (eta != null && trip?.droppedAt == null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("ETA", color = Cocoa500, fontSize = 11.sp)
                        Text(eta.toString() + " min", color = Copper600, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            
        }
        if (eta != null && trip?.droppedAt == null) {
            Spacer(Modifier.height(6.dp))
            Text((if (pickedUp) "Drop-off in about " else "Rider arrives in about ") + eta + " min", color = Copper600, style = MaterialTheme.typography.titleMedium)
        }
        if (trip?.arrivedAt != null && !pickedUp) {
            Spacer(Modifier.height(6.dp))
            Text("Your rider has arrived", color = Color(0xFF2E9E5B), style = MaterialTheme.typography.titleMedium)
            Text("Please come out now. The first 5 minutes of waiting are free, then a small fee per minute applies.", color = Cocoa500, fontSize = 13.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text("Fare Rs. " + (trip?.finalFare ?: trip?.offeredFare ?: accepted?.fare ?: 0), color = Cocoa900, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:15"))) }) {
            Text("Police 15", color = Color(0xFFB3261E))
        }
    } else if (st == "done" && trip != null) {
        val base = trip.finalFare ?: trip.offeredFare
        val total = base + trip.waitFee + trip.cancelFee
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.Center) {
            Box(Modifier.size(64.dp).background(Color(0xFF2E9E5B), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                Text("\u2713", color = Color.White, fontSize = 34.sp)
            }
        }
        Text("Fare: Rs. " + base, color = Cocoa500, fontSize = 14.sp)
        if (trip.waitFee > 0) Text("Waiting: Rs. " + trip.waitFee, color = Cocoa500, fontSize = 14.sp)
        if (trip.cancelFee > 0) Text("Cancel fee: Rs. " + trip.cancelFee, color = Cocoa500, fontSize = 14.sp)
        Text("Total (cash): Rs. " + total, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp), color = Cocoa900)
        Spacer(Modifier.height(12.dp))
        if (reviewed) {
            Text("Thanks for your rating!", color = Copper600, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onProfile("driver") }, contentPadding = PaddingValues(0.dp)) { Text("Report or block this rider", color = ErrorRed) }
        } else {
            Text("Rate your rider", color = Cocoa900, style = MaterialTheme.typography.titleMedium)
            Row {
                for (i in 1..5) {
                    Icon(
                        if (i <= stars) Icons.Filled.Star else Icons.Filled.StarBorder, null,
                        tint = Copper600, modifier = Modifier.size(38.dp).clickable { stars = i },
                    )
                }
            }
            OutlinedTextField(
                comment, { comment = it }, label = { Text("Comment (optional)") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft, focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onReview(stars, comment) }, enabled = stars > 0 && !busy,
                shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
            ) { Text("Send rating") }
            TextButton(onClick = { onProfile("driver") }, contentPadding = PaddingValues(0.dp)) { Text("Report or block this rider", color = ErrorRed) }
        }
    }

    if (err.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(err, color = Color(0xFFB3261E), fontSize = 13.sp) }
    Spacer(Modifier.height(12.dp))
    if ((st == "open" || st == "accepted") && !pickedUp) {
        OutlinedButton(onClick = onCancel, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Cocoa900)) {
            Text("Cancel ride")
        }
    }
    if (st == "done" || st == "cancelled") {
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50)) {
            Text("New ride")
        }
    }
}

@Composable
fun RideScreen(session: Session) {
    val ctx = LocalContext.current
    var pickup by remember { mutableStateOf<GeoPoint?>(null) }
    var drop by remember { mutableStateOf<GeoPoint?>(null) }
    var pickupLabel by remember { mutableStateOf("Pinned location") }
    var dropLabel by remember { mutableStateOf("Pinned location") }
    var focus by remember { mutableStateOf<GeoPoint?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var route by remember { mutableStateOf<RouteInfo?>(null) }
    var vi by remember { mutableStateOf(2) }
    var pct by remember { mutableStateOf(1f) }
    var gender by remember { mutableStateOf<String?>(null) }
    var womenOnly by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var rideId by remember { mutableStateOf<String?>(null) }
    var trip by remember { mutableStateOf<Trip?>(null) }
    var offers by remember { mutableStateOf<List<Offer>>(emptyList()) }
    var driverId by remember { mutableStateOf<String?>(null) }
    var driver by remember { mutableStateOf<DriverPos?>(null) }
    var eta by remember { mutableStateOf<Int?>(null) }
    var reviewed by remember { mutableStateOf(false) }
    var shareRide by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(true) }
    var shareMax by remember { mutableStateOf(3) }
    var stops by remember { mutableStateOf<List<GeoPoint>>(emptyList()) }
    var addingStop by remember { mutableStateOf(false) }
    var stopLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var showJoin by remember { mutableStateOf(false) }
    var jt by remember { mutableStateOf<JoinedTrip?>(null) }
    var dids by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var profileFor by remember { mutableStateOf<String?>(null) }
    var petrol by remember { mutableStateOf(265.0) }
    var dstats by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val scope = rememberCoroutineScope()
    val peak = remember { isPeak() }

    fun choosePoint(p: GeoPoint, label: String?, recenter: Boolean) {
        if (addingStop && pickup != null && drop != null) {
            if (stops.size < 2) { stops = stops + p; stopLabels = stopLabels + (label ?: "Pinned location") }
            addingStop = false; query = ""; results = emptyList()
            if (recenter) focus = p
            return
        }
        val isPickup = pickup == null
        if (isPickup) { pickup = p; pickupLabel = label ?: "Pinned location" }
        else if (drop == null) { drop = p; dropLabel = label ?: "Pinned location" }
        else return
        query = ""; results = emptyList()
        if (recenter) focus = p
        if (label == null) {
            scope.launch {
                val name = Places.reverse(p.latitude, p.longitude)
                if (name != null) { if (isPickup) pickupLabel = name else dropLabel = name }
            }
        }
    }
    fun useMine() { locate(ctx) { p -> if (pickup == null) choosePoint(p, null, true) } }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) useMine() }

    LaunchedEffect(Unit) {
        gender = Api.profile(session).gender
        petrol = More.petrol(session)
        // also bring back the rating screen for a trip that finished while the app was closed
        val act = Rides.activeRide(session)
        rideId = act ?: Extra.unratedDone(session)
        return@LaunchedEffect
        rideId = Rides.activeRide(session)
    }
    LaunchedEffect(pickup, drop, stops) {
        val a = pickup
        val b = drop
        route = if (a != null && b != null) Routing.route(a.latitude, a.longitude, b.latitude, b.longitude, stops.map { Pair(it.latitude, it.longitude) }) else null
    }
    LaunchedEffect(query) {
        if (query.trim().length < 3) { results = emptyList(); return@LaunchedEffect }
        delay(450)
        results = Places.search(query.trim())
    }
    // every 4 seconds: ride status, offers, driver position
    LaunchedEffect(rideId) {
        val id = rideId ?: return@LaunchedEffect
        var checkedReview = false
        while (true) {
            val t = TripApi.trip(session, id)
            if (t != null) trip = t
            offers = Rides.offers(session, id)
            val st = t?.status ?: trip?.status
            if (st == "accepted" || st == "ongoing") {
                if (driverId == null) { driverId = TripApi.acceptedDriverId(session, id); if (driverId == null) { jt = More.joinedTrip(session, id); driverId = jt?.driverId } }
                val d = driverId
                if (d != null) TripApi.driverPos(session, d)?.let { driver = it }
            }
            if (st == "done" && !checkedReview) { reviewed = TripApi.reviewed(session, id); checkedReview = true }
            delay(4000)
        }
    }
    LaunchedEffect(PendingJoin.token, rideId) { if (PendingJoin.token != null && rideId == null) showJoin = true }
    LaunchedEffect(rideId, offers.size) {
        val rid = rideId
        if (rid != null && offers.isNotEmpty()) { dstats = More.offerStats(session, rid); dids = Extra.offerDrivers(session, rid) }
    }
    // every 15 seconds: ETA from the driver to the pickup (before the trip) or to the drop-off (during the trip)
    LaunchedEffect(rideId, trip?.status, trip?.pickupLeftAt != null, driver != null) {
        val t0 = trip
        if (rideId == null || t0 == null || driver == null || (t0.status != "accepted" && t0.status != "ongoing")) { eta = null; return@LaunchedEffect }
        while (true) {
            val d = driver
            val t = trip
            if (d != null && t != null) {
                val toDrop = t.pickupLeftAt != null
                val r2 = Routing.route(d.lat, d.lng, if (toDrop) t.toLat else t.fromLat, if (toDrop) t.toLng else t.fromLng)
                eta = Math.max(1, r2.minutes.toInt())
            }
            delay(15000)
        }
    }

    val routeLine = remember(route) { route?.line?.map { GeoPoint(it.first, it.second) } ?: emptyList() }
    val tripLine = remember(trip?.route) { trip?.route?.map { GeoPoint(it.first, it.second) } ?: emptyList() }
    val r = route
    val tp = trip
    val inRide = rideId != null
    val mapPickup = if (inRide && tp != null) GeoPoint(tp.fromLat, tp.fromLng) else pickup
    val mapDrop = if (inRide && tp != null) GeoPoint(tp.toLat, tp.toLng) else drop
    val mapDriver = driver?.let { GeoPoint(it.lat, it.lng) }
    val mapLine = if (inRide) tripLine else routeLine

    fun resetAll() {
        rideId = null; trip = null; offers = emptyList(); driverId = null; driver = null; eta = null; reviewed = false; jt = null; dstats = emptyMap()
        pickup = null; drop = null; route = null; stops = emptyList(); stopLabels = emptyList(); addingStop = false; pct = 1f; err = ""; query = ""; results = emptyList()
        pickupLabel = "Pinned location"; dropLabel = "Pinned location"
    }

    Box(Modifier.fillMaxSize()) {
        OsmMap(
            mapPickup, mapDrop, if (inRide) mapDriver else null, mapLine,
            { p -> if (rideId == null) choosePoint(p, null, false) },
            Modifier.fillMaxSize().padding(bottom = if (inRide) 312.dp else if (sheetOpen) 330.dp else 110.dp), focus,
        )
        if (!inRide && (pickup == null || drop == null)) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 52.dp).background(Color.White, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(if (pickup == null) "Tap the map to set your pickup" else "Tap the map to set your drop-off", color = Cocoa700, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .animateContentSize().heightIn(max = if (inRide) 340.dp else if (sheetOpen) 430.dp else 150.dp).verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).clickable { sheetOpen = !sheetOpen }.padding(vertical = 8.dp, horizontal = 28.dp)) { Box(Modifier.width(40.dp).height(4.dp).background(LineSoft, RoundedCornerShape(2.dp))) }
            Spacer(Modifier.height(10.dp))
            val id = rideId
            if (showJoin && id == null) {
                JoinPanel(session, onClose = { showJoin = false }, onJoined = { scope.launch { rideId = Rides.activeRide(session); showJoin = false } })
            } else if (id != null) {
                TripCard(
                    trip = trip, offers = offers, eta = eta, busy = busy, err = err, reviewed = reviewed, joined = jt, dstats = dstats, onProfile = { oid -> profileFor = dids[oid] ?: driverId },
                    onAccept = { o ->
                        scope.launch {
                            busy = true; err = ""
                            val e = Rides.acceptOffer(session, id, o)
                            busy = false
                            if (e != null) err = e else { More.recompute(session, id); TripApi.trip(session, id)?.let { trip = it } }
                        }
                    },
                    onCancel = { scope.launch { busy = true; val e = More.leaveOrCancel(session, id); busy = false; if (e != null) err = e else resetAll() } },
                    onNew = { resetAll() },
                    onChangeVehicle = {
                        scope.launch {
                            busy = true; val e = More.leaveOrCancel(session, id); busy = false
                            if (e != null) err = e else {
                                val a = pickup; val b = drop; val s = stops; val sl = stopLabels; val pl = pickupLabel; val dl = dropLabel; val rt = route
                                resetAll()
                                pickup = a; drop = b; stops = s; stopLabels = sl; pickupLabel = pl; dropLabel = dl; route = rt
                            }
                        }
                    },
                    onReview = { stars, comment -> scope.launch { busy = true; err = ""; val e = TripApi.review(session, id, stars, comment); busy = false; if (e != null) err = e else reviewed = true } },
                )
                if (tp != null && tp.status != "done" && tp.status != "cancelled") if (tp.vehicleType != "bike") HostShareSection(session, id, tp.status, tp.pickupLeftAt != null)
                if (tp != null && tp.status != "done" && tp.status != "cancelled") CandidatesSection(session, id, tp.status, tp.pickupLeftAt != null)
                if (tp != null && tp.status != "done" && tp.status != "cancelled") MyShareSection(session, id)
                if (tp != null && (tp.status == "accepted" || tp.status == "ongoing")) SosRow(session, id, "Share Commute ride " + id.take(8))
                profileFor?.let { ProfileDialog(session, it) { profileFor = null } }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Where to?", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp), color = Cocoa900)
                        val prompt = when {
                            pickup == null -> "Search or tap the map to set your pickup"
                            drop == null -> "Now search or tap your drop-off"
                            r == null -> "Finding the best road..."
                            else -> "%.1f".format(r.km) + " km  |  about " + r.minutes.toInt() + " min"
                        }
                        Text(prompt, color = Cocoa500, fontSize = 13.sp)
                    }
                    if (pickup != null) {
                        TextButton(onClick = { resetAll() }) { Text("Reset", color = Copper600) }
                    }
                }
                if (pickup != null) {
                    PlaceRow(Color(0xFF2E9E5B), "Pickup", pickupLabel)
                    stops.forEachIndexed { i, _ -> PlaceRow(Copper400, "Stop " + (i + 1), stopLabels.getOrNull(i) ?: "Pinned location") }
                if (drop != null) PlaceRow(ErrorRed, "Drop-off", dropLabel)
                }
                if (pickup != null && drop != null) {
                    stops.forEachIndexed { i, s ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Stop " + (i + 1) + " added", color = Cocoa900, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { stops = stops.filterIndexed { j, _ -> j != i }; stopLabels = stopLabels.filterIndexed { j, _ -> j != i } }) { Text("Remove", color = Copper600, fontSize = 12.sp) }
                        }
                    }
                    if (addingStop) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Search or tap the map to add a stop", color = Copper600, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { addingStop = false }) { Text("Cancel", color = Cocoa500) }
                        }
                    } else if (stops.size < 2) {
                        TextButton(onClick = { addingStop = true }, contentPadding = PaddingValues(0.dp)) { Text("+ Add a stop (up to 2)", color = Copper600) }
                    }
                }
                if (pickup == null || drop == null || addingStop) {
                    Spacer(Modifier.height(8.dp))
                    if (Config.MAPTILER_KEY.isNotBlank()) {
                        OutlinedTextField(
                            query, { query = it }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (pickup == null) "Search pickup" else if (drop == null) "Search drop-off" else "Search stop") },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Copper600, unfocusedBorderColor = LineSoft, focusedTextColor = Cocoa900, unfocusedTextColor = Cocoa900, focusedLabelColor = Copper600),
                        )
                        results.take(5).forEach { pl ->
                            Text(
                                pl.name, color = Cocoa900, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().clickable { choosePoint(GeoPoint(pl.lat, pl.lng), pl.name, true) }.padding(vertical = 10.dp),
                            )
                        }
                    }
                    if (pickup == null) {
                        TextButton(onClick = {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) useMine()
                            else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }) { Text("Use my location", color = Copper600) }
                    TextButton(onClick = { showJoin = true }) { Text("Have a ride code or invite link?", color = Copper600) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VEHICLES.forEachIndexed { i, v ->
                        val sel = i == vi
                        Column(
                            Modifier.weight(1f)
                                .background(if (sel) Peach else Color.White, RoundedCornerShape(12.dp))
                                .border(if (sel) 2.dp else 1.dp, if (sel) Copper600 else LineSoft, RoundedCornerShape(12.dp))
                                .clickable { vi = i; pct = 1f }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(iconFor(v.key), null, tint = if (sel) Cocoa700 else Cocoa500, modifier = Modifier.size(24.dp))
                            Text(v.label, fontSize = 12.sp, color = Cocoa900, style = MaterialTheme.typography.labelLarge)
                            if (r != null) Text("Rs. " + recommendedFare(r.km, v, peak, petrol), fontSize = 12.sp, color = Cocoa500)
                        }
                    }
                }
                if (r != null) {
                    val spec = VEHICLES[vi]
                    val rec = recommendedFare(r.km, spec, peak, petrol)
                    val offer = round10((rec * pct).toDouble())
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Suggested Rs. " + rec + (if (peak) " (rush hour)" else ""), color = Cocoa700, style = MaterialTheme.typography.labelLarge, modifier = Modifier.background(Peach, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("Your offer", color = Cocoa500, fontSize = 13.sp)
                            Text("Rs. " + offer, style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp), color = Cocoa900)
                        }
                        Box(Modifier.size(150.dp)) { key(spec.glb) { Vehicle3D(spec.glb, Modifier.fillMaxSize(), scale = previewScale(spec.key)) } }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { pct = Math.max(round10((rec * 0.75f).toDouble()), offer - 10).toFloat() / rec }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("- Rs. 10", color = Cocoa900) }
                        OutlinedButton(onClick = { pct = Math.min(round10((rec * 1.6f).toDouble()), offer + 10).toFloat() / rec }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("+ Rs. 10", color = Cocoa900) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("min Rs. " + round10((rec * 0.75f).toDouble()), color = Cocoa500, fontSize = 12.sp)
                        Text("max Rs. " + round10((rec * 1.6f).toDouble()), color = Cocoa500, fontSize = 12.sp)
                    }
                    if (gender == "Female") SwitchRow("Women-only (female rider and passengers)", womenOnly) { womenOnly = it }
                    if (spec.key != "bike") SwitchRow("Share this ride (up to 3 people, fare split by distance)", shareRide) { shareRide = it }
                    if (shareRide && spec.key != "bike") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("People in the ride", Modifier.weight(1f), color = Cocoa900, fontSize = 14.sp)
                            FilterChip(selected = shareMax == 2, onClick = { shareMax = 2 }, label = { Text("2") })
                            FilterChip(selected = shareMax == 3, onClick = { shareMax = 3 }, label = { Text("3") })
                        }
                    }
                    if (err.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(err, color = Color(0xFFB3261E), fontSize = 13.sp) }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true; err = ""
                                val g = gender
                                val a = pickup
                                val b = drop
                                if (g == null || a == null || b == null) { err = "Verify your CNIC first."; busy = false; return@launch }
                                val res = Rides.createRide(session, g, womenOnly && g == "Female", a.latitude, a.longitude, b.latitude, b.longitude, r, spec.key, rec, offer, shareRide && spec.key != "bike", pickupLabel, dropLabel, shareMax, stopLabels.joinToString(" | "))
                                busy = false
                                val e = res.second
                                if (e != null) err = e else { trip = null; offers = emptyList(); driverId = null; driver = null; reviewed = false; rideId = res.first }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Cocoa700, contentColor = Cream50),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Cream50, strokeWidth = 2.dp)
                        else Text("Request ride", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

private fun previewScale(key: String): Float = when (key) {
    "bike" -> 2.4f
    "auto" -> 2.2f
    "premium" -> 2.2f
    else -> 1.8f
}

@Composable
private fun PlaceRow(dot: Color, caption: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(dot, androidx.compose.foundation.shape.CircleShape))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(caption, color = Cocoa500, fontSize = 11.sp)
            Text(text, color = Cocoa900, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}