
package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class JoinedTrip(val driverId: String, val driverName: String, val vehicle: String, val plate: String, val tripStatus: String)
data class CoRider(
    val id: String, val name: String, val fromLabel: String, val toLabel: String,
    val fromLat: Double, val fromLng: Double, val toLat: Double, val toLng: Double,
    val status: String, val arrivedAt: String?, val pickupLeftAt: String?, val droppedAt: String?, val order: Int?, val fare: Int?,
)
data class StopsData(val hostOrder: Int?, val riders: List<CoRider>)
data class MyJoin(val id: String, val status: String, val fare: Int, val extraMin: Int)
data class Cand(val id: String, val fromLabel: String, val toLabel: String, val overlap: Int, val detourKm: Double)
data class Contact(val name: String, val phone: String, val fullName: String)

// Extra website features: co-passenger stops, joiner driver details, suggested passengers, ratings, SOS contact, petrol price.
object More {
    private const val NET = "Could not reach the server. Check your internet."
    private const val GENERIC = "Something went wrong. Please try again."

    private fun req(method: String, url: String, s: Session?, body: String?, prefer: String? = null): Pair<Int, String> = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 25000
        c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "application/json")
        if (s != null) c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        if (prefer != null) c.setRequestProperty("Prefer", prefer)
        if (body != null) {
            c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        Pair(code, text)
    } catch (e: Exception) { Pair(-1, "") }

    private fun get(s: Session, path: String): String? {
        val (code, text) = req("GET", Config.SUPABASE_URL + "/rest/v1/" + path, s, null)
        return if (code in 200..299) text else null
    }

    private fun rpc(s: Session, fn: String, body: JSONObject): String? {
        val (code, text) = req("POST", Config.SUPABASE_URL + "/rest/v1/rpc/" + fn, s, body.toString())
        return if (code in 200..299) text else null
    }

    // website API (/api/share/<action>): returns an error text or null
    private fun api(s: Session, action: String, body: JSONObject): String? {
        val (code, text) = req("POST", Config.API_BASE + "/api/share/" + action, s, body.toString())
        if (code == -1) return NET
        val j = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
        return if (code in 200..299 && j.optBoolean("ok", true)) null else j.optString("error").ifBlank { GENERIC }
    }

    private fun str(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).ifBlank { null }
    private fun intOrNull(o: JSONObject, k: String): Int? = if (o.isNull(k)) null else o.optInt(k)
    private fun ms(t: String?): Long = try { java.time.OffsetDateTime.parse(t).toInstant().toEpochMilli() } catch (e: Exception) { System.currentTimeMillis() }

    // ---------- joiner: who is my driver? ----------
    suspend fun joinedTrip(s: Session, rideId: String): JoinedTrip? = withContext(Dispatchers.IO) {
        val t = rpc(s, "my_joined_trip", JSONObject().put("rid", rideId)) ?: return@withContext null
        try {
            val a = JSONArray(t)
            if (a.length() == 0) null else a.getJSONObject(0).let {
                JoinedTrip(it.optString("driver_id"), it.optString("driver_name"), it.optString("vehicle_label"), it.optString("plate"), it.optString("trip_status"))
            }
        } catch (e: Exception) { null }
    }

    // ---------- rider: every passenger on the vehicle, in pickup order ----------
    suspend fun stops(s: Session, hostId: String): StopsData = withContext(Dispatchers.IO) {
        val none = StopsData(null, emptyList())
        val jt = get(s, "share_joins?host_request_id=eq." + hostId + "&status=eq.accepted&select=joiner_request_id,joiner_first_name,share_fare") ?: return@withContext none
        try {
            val ja = JSONArray(jt)
            if (ja.length() == 0) return@withContext none
            val names = HashMap<String, String>()
            val fares = HashMap<String, Int>()
            val ids = ArrayList<String>()
            for (i in 0 until ja.length()) {
                val o = ja.getJSONObject(i)
                val id = o.optString("joiner_request_id")
                ids.add(id)
                names[id] = o.optString("joiner_first_name").ifBlank { "Passenger" }
                if (!o.isNull("share_fare")) fares[id] = o.optInt("share_fare")
            }
            val all = ids + hostId
            val cols = "id,from_label,to_label,from_lat,from_lng,to_lat,to_lng,status,arrived_at,pickup_left_at,dropped_at,pickup_order,final_fare"
            val rt = get(s, "ride_requests?id=in.(" + all.joinToString(",") + ")&select=" + cols) ?: return@withContext none
            val ra = JSONArray(rt)
            var hostOrder: Int? = null
            val riders = ArrayList<CoRider>()
            for (i in 0 until ra.length()) {
                val o = ra.getJSONObject(i)
                val id = o.optString("id")
                val order = intOrNull(o, "pickup_order")
                if (id == hostId) { hostOrder = order; continue }
                if (o.optString("status") == "cancelled") continue
                riders.add(
                    CoRider(
                        id, names[id] ?: "Passenger", o.optString("from_label"), o.optString("to_label"),
                        o.optDouble("from_lat"), o.optDouble("from_lng"), o.optDouble("to_lat"), o.optDouble("to_lng"),
                        o.optString("status"), str(o, "arrived_at"), str(o, "pickup_left_at"), str(o, "dropped_at"), order,
                        intOrNull(o, "final_fare") ?: fares[id],
                    ),
                )
            }
            StopsData(hostOrder, riders)
        } catch (e: Exception) { none }
    }

    // ---------- passenger: my own share state (invited / waiting for the rider / joined) ----------
    suspend fun myJoin(s: Session, rideId: String): MyJoin? = withContext(Dispatchers.IO) {
        val t = get(s, "share_joins?joiner_request_id=eq." + rideId + "&status=in.(invited,pending_driver,accepted)&limit=1&select=id,status,share_fare,extra_min") ?: return@withContext null
        try {
            val a = JSONArray(t)
            if (a.length() == 0) null else a.getJSONObject(0).let { MyJoin(it.optString("id"), it.optString("status"), it.optInt("share_fare"), it.optInt("extra_min")) }
        } catch (e: Exception) { null }
    }

    suspend fun answer(s: Session, joinId: String, accept: Boolean): String? = withContext(Dispatchers.IO) {
        api(s, "answer", JSONObject().put("joinId", joinId).put("accept", accept))
    }

    suspend fun invite(s: Session, hostId: String, joinerId: String): String? = withContext(Dispatchers.IO) {
        api(s, "invite", JSONObject().put("hostRequestId", hostId).put("joinerRequestId", joinerId))
    }

    // the fare split is recomputed on the server after the passenger accepts an offer
    suspend fun recompute(s: Session, requestId: String) = withContext(Dispatchers.IO) {
        api(s, "recompute", JSONObject().put("requestId", requestId))
        Unit
    }

    // a joined passenger leaves the shared ride (server recomputes the split); anybody else just cancels
    suspend fun leaveOrCancel(s: Session, rideId: String): String? {
        val mj = myJoin(s, rideId)
        if (mj != null && mj.status != "invited") return withContext(Dispatchers.IO) { api(s, "remove", JSONObject().put("joinId", mj.id)) }
        return Rides.cancel(s, rideId)
    }

    // ---------- host: other passengers on the same road (same rules as the website) ----------
    private fun segKm(plat: Double, plng: Double, alat: Double, alng: Double, blat: Double, blng: Double): Pair<Double, Double> {
        val kx = 111.32 * Math.cos(Math.toRadians(alat))
        val ky = 110.57
        val ax = alng * kx; val ay = alat * ky; val bx = blng * kx; val by = blat * ky; val px = plng * kx; val py = plat * ky
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else Math.max(0.0, Math.min(1.0, ((px - ax) * dx + (py - ay) * dy) / len2))
        return Pair(Math.hypot(px - (ax + t * dx), py - (ay + t * dy)), t)
    }

    private fun onLine(line: List<Pair<Double, Double>>, lat: Double, lng: Double): Pair<Double, Double> {
        var best = Double.MAX_VALUE
        var pos = 0.0
        for (i in 0 until line.size - 1) {
            val d = segKm(lat, lng, line[i].first, line[i].second, line[i + 1].first, line[i + 1].second)
            if (d.first < best) { best = d.first; pos = i + d.second }
        }
        return Pair(best, pos)
    }

    suspend fun candidates(s: Session, hostId: String): List<Cand> = withContext(Dispatchers.IO) {
        val ht = get(s, "ride_requests?id=eq." + hostId + "&select=route,depart_at,allow_share") ?: return@withContext emptyList<Cand>()
        try {
            val h = JSONArray(ht).optJSONObject(0) ?: return@withContext emptyList<Cand>()
            if (!h.optBoolean("allow_share")) return@withContext emptyList<Cand>()
            val ra = h.optJSONArray("route") ?: return@withContext emptyList<Cand>()
            val line = ArrayList<Pair<Double, Double>>()
            for (i in 0 until ra.length()) ra.optJSONObject(i)?.let { line.add(Pair(it.getDouble("lat"), it.getDouble("lng"))) }
            if (line.size < 2) return@withContext emptyList<Cand>()
            val departA = ms(h.optString("depart_at"))
            val ct = rpc(s, "share_candidates", JSONObject().put("host", hostId)) ?: return@withContext emptyList<Cand>()
            val ca = JSONArray(ct)
            val found = ArrayList<Cand>()
            for (i in 0 until ca.length()) {
                val c = ca.getJSONObject(i)
                if (Math.abs(ms(c.optString("depart_at")) - departA) > 20 * 60_000L) continue
                val pu = onLine(line, c.optDouble("from_lat"), c.optDouble("from_lng"))
                val dr = onLine(line, c.optDouble("to_lat"), c.optDouble("to_lng"))
                if (pu.first > 1.2 || dr.first > 1.2) continue
                if (pu.second >= dr.second) continue
                val detour = Math.round((pu.first + dr.first) * 2 * 10) / 10.0
                val overlap = Math.max(0, Math.round(100 - ((pu.first + dr.first) / (2 * 1.2)) * 60).toInt())
                found.add(Cand(c.optString("id"), c.optString("from_label"), c.optString("to_label"), overlap, detour))
            }
            found.sortedByDescending { it.overlap }.take(2)
        } catch (e: Exception) { emptyList() }
    }

    // ---------- ratings shown next to a person ----------
    suspend fun statsText(s: Session, uid: String): String = withContext(Dispatchers.IO) {
        val t = rpc(s, "user_stats", JSONObject().put("uid", uid)) ?: return@withContext ""
        try {
            val a = JSONArray(t)
            if (a.length() == 0) "" else {
                val o = a.getJSONObject(0)
                val rc = o.optInt("review_count")
                val trips = o.optInt("trips_driver") + o.optInt("trips_passenger")
                val stars = if (rc > 0 && !o.isNull("avg_stars")) "%.1f".format(o.optDouble("avg_stars")) + " stars (" + rc + ")" else "New member"
                stars + " | " + trips + " rides"
            }
        } catch (e: Exception) { "" }
    }

    suspend fun statsFor(s: Session, uids: List<String>, have: Map<String, String>): Map<String, String> {
        val out = HashMap(have)
        for (u in uids.distinct()) if (!out.containsKey(u)) { val t = statsText(s, u); if (t.isNotEmpty()) out[u] = t }
        return out
    }

    // offer id -> "4.8 stars (12) | 30 rides" for the riders who sent offers
    suspend fun offerStats(s: Session, rideId: String): Map<String, String> {
        val t = withContext(Dispatchers.IO) { get(s, "offers?request_id=eq." + rideId + "&status=in.(sent,accepted)&select=id,driver_id") } ?: return emptyMap()
        val out = HashMap<String, String>()
        try {
            val a = JSONArray(t)
            val cache = HashMap<String, String>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val d = o.optString("driver_id")
                val txt = cache.getOrPut(d) { statsText(s, d) }
                if (txt.isNotEmpty()) out[o.optString("id")] = txt
            }
        } catch (e: Exception) { }
        return out
    }

    // ---------- petrol price for the recommended fare ----------
    suspend fun petrol(s: Session): Double = withContext(Dispatchers.IO) {
        val t = get(s, "fuel_prices?select=petrol_pkr&order=created_at.desc&limit=1") ?: return@withContext 265.0
        try {
            val a = JSONArray(t)
            val v = if (a.length() == 0) 265.0 else a.getJSONObject(0).optDouble("petrol_pkr", 265.0)
            if (v in 150.0..600.0) v else 265.0
        } catch (e: Exception) { 265.0 }
    }

    // ---------- SOS ----------
    suspend fun emergency(s: Session): Contact? = withContext(Dispatchers.IO) {
        val t = get(s, "profiles?id=eq." + s.userId + "&select=emergency_name,emergency_phone,full_name") ?: return@withContext null
        try {
            val a = JSONArray(t)
            if (a.length() == 0) null else a.getJSONObject(0).let { Contact(if (it.isNull("emergency_name")) "" else it.optString("emergency_name"), if (it.isNull("emergency_phone")) "" else it.optString("emergency_phone"), if (it.isNull("full_name")) "" else it.optString("full_name")) }
        } catch (e: Exception) { null }
    }

    suspend fun saveEmergency(s: Session, name: String, phone: String): String? = withContext(Dispatchers.IO) {
        val (code, text) = req("PATCH", Config.SUPABASE_URL + "/rest/v1/profiles?id=eq." + s.userId, s, JSONObject().put("emergency_name", name).put("emergency_phone", phone).toString(), "return=minimal")
        if (code in 200..299) null else if (code == -1) NET else (try { JSONObject(text).optString("message").ifBlank { GENERIC } } catch (e: Exception) { GENERIC })
    }

    suspend fun logSos(s: Session, rideId: String, lat: Double?, lng: Double?) = withContext(Dispatchers.IO) {
        val b = JSONObject().put("user_id", s.userId).put("request_id", rideId)
        if (lat != null && lng != null) b.put("lat", lat).put("lng", lng)
        req("POST", Config.SUPABASE_URL + "/rest/v1/sos_events", s, b.toString(), "return=minimal")
        Unit
    }
}