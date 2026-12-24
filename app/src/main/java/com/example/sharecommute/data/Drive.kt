package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class VehicleInfo(val id: String, val type: String, val model: String, val plate: String, val approved: Boolean)
data class OpenReq(
    val id: String, val passengerId: String, val fromLabel: String, val toLabel: String,
    val fromLat: Double, val fromLng: Double, val toLat: Double, val toLng: Double,
    val km: Double, val vehicleType: String, val fare: Int, val allowShare: Boolean, val womenOnly: Boolean,
    val route: List<Pair<Double, Double>>, val stopsText: String = "",
)
data class DriverTrip(
    val id: String, val fromLabel: String, val toLabel: String,
    val fromLat: Double, val fromLng: Double, val toLat: Double, val toLng: Double,
    val route: List<Pair<Double, Double>>, val status: String, val passengerId: String, val offeredFare: Int,
    val arrivedAt: String?, val pickupLeftAt: String?, val droppedAt: String?, val waitFee: Int, val finalFare: Int?, val vehicleType: String, val stopsText: String = "",
)
data class MyOffer(val id: String, val requestId: String, val fare: Int, val status: String, val ride: DriverTrip?)

object Drive {
    private const val NET = "Could not reach the server. Check your internet."

    private fun http(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 20000
        for ((k, v) in headers) c.setRequestProperty(k, v)
        if (body != null) {
            c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        return Pair(code, text)
    }

    private fun hdr(token: String, prefer: String? = null): Map<String, String> {
        val h = mutableMapOf("apikey" to Config.SUPABASE_ANON_KEY, "Content-Type" to "application/json", "Accept" to "application/json", "Authorization" to "Bearer " + token)
        if (prefer != null) h["Prefer"] = prefer
        return h
    }

    private fun msg(text: String): String = try {
        val j = JSONObject(text)
        j.optString("message").ifBlank { j.optString("error").ifBlank { "Something went wrong." } }
    } catch (e: Exception) { "Something went wrong." }

    private fun opt(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).ifBlank { null }

    private fun parseRoute(a: JSONArray?): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        if (a != null) for (i in 0 until a.length()) {
            val p = a.optJSONObject(i)
            if (p != null) out.add(Pair(p.getDouble("lat"), p.getDouble("lng")))
        }
        return out
    }

    private fun parseVehicle(o: JSONObject) = VehicleInfo(o.optString("id"), o.optString("type"), o.optString("model"), o.optString("plate"), o.optBoolean("approved"))

    suspend fun vehicle(s: Session): VehicleInfo? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/vehicles?driver_id=eq." + s.userId + "&limit=1&select=id,type,model,plate,approved", hdr(s.accessToken), null)
            if (code !in 200..299) null else {
                val a = JSONArray(text)
                if (a.length() == 0) null else parseVehicle(a.getJSONObject(0))
            }
        } catch (e: Exception) { null }
    }

    suspend fun register(s: Session, type: String, model: String, plate: String): Pair<VehicleInfo?, String?> = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("type", type).put("model", model).put("plate", plate).toString()
            val (code, text) = http("POST", Config.API_BASE + "/api/register-vehicle", hdr(s.accessToken), body)
            if (code in 200..299) Pair(parseVehicle(JSONObject(text).getJSONObject("vehicle")), null) else Pair(null, msg(text))
        } catch (e: Exception) { Pair(null, NET) }
    }

    suspend fun upsertLocation(s: Session, lat: Double, lng: Double) = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("driver_id", s.userId).put("lat", lat).put("lng", lng)
                .put("updated_at", java.time.Instant.now().toString()).toString()
            http("POST", Config.SUPABASE_URL + "/rest/v1/driver_locations", hdr(s.accessToken, "resolution=merge-duplicates,return=minimal"), body)
        } catch (e: Exception) { }
    }

    suspend fun nearby(s: Session, lat: Double, lng: Double, km: Double): List<OpenReq> {
        val blocked = Safety.blockedIds(s)
        return nearbyAll(s, lat, lng, km).filter { it.passengerId !in blocked }
    }

    private suspend fun nearbyAll(s: Session, lat: Double, lng: Double, km: Double): List<OpenReq> = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("lat", lat).put("lng", lng).put("km", km).toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/rest/v1/rpc/open_requests_near", hdr(s.accessToken), body)
            if (code !in 200..299) emptyList() else {
                val a = JSONArray(text)
                (0 until a.length()).map {
                    val o = a.getJSONObject(it)
                    OpenReq(
                        o.optString("id"), o.optString("passenger_id"), o.optString("from_label"), o.optString("to_label"),
                        o.optDouble("from_lat"), o.optDouble("from_lng"), o.optDouble("to_lat"), o.optDouble("to_lng"),
                        o.optDouble("distance_km", 0.0), o.optString("vehicle_type"), o.optInt("offered_fare"),
                        o.optBoolean("allow_share"), o.optBoolean("women_only"), parseRoute(o.optJSONArray("route")), stopsText = o.optString("stops_text"),
                    )
                }
            }
        } catch (e: Exception) { emptyList() }
    }

    suspend fun myOffers(s: Session): List<MyOffer> = withContext(Dispatchers.IO) {
        try {
            val cols = "id,request_id,fare,status,ride_requests(id,from_label,to_label,stops_text,from_lat,from_lng,to_lat,to_lng,route,status,passenger_id,offered_fare,arrived_at,pickup_left_at,dropped_at,wait_fee,final_fare,vehicle_type)"
            val url = Config.SUPABASE_URL + "/rest/v1/offers?driver_id=eq." + s.userId + "&order=created_at.desc&limit=15&select=" + cols
            val (code, text) = http("GET", url, hdr(s.accessToken), null)
            if (code !in 200..299) emptyList() else {
                val a = JSONArray(text)
                (0 until a.length()).map {
                    val o = a.getJSONObject(it)
                    val r = o.optJSONObject("ride_requests")
                    val trip = if (r == null) null else DriverTrip(
                        r.optString("id"), r.optString("from_label"), r.optString("to_label"),
                        r.optDouble("from_lat"), r.optDouble("from_lng"), r.optDouble("to_lat"), r.optDouble("to_lng"),
                        parseRoute(r.optJSONArray("route")), r.optString("status"), r.optString("passenger_id"), r.optInt("offered_fare"),
                        opt(r, "arrived_at"), opt(r, "pickup_left_at"), opt(r, "dropped_at"), r.optInt("wait_fee"),
                        if (r.isNull("final_fare")) null else r.optInt("final_fare"), r.optString("vehicle_type"), stopsText = r.optString("stops_text"),
                    )
                    MyOffer(o.optString("id"), o.optString("request_id"), o.optInt("fare"), o.optString("status"), trip)
                }
            }
        } catch (e: Exception) { emptyList() }
    }

    suspend fun reviewedIds(s: Session): Set<String> = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/reviews?from_user=eq." + s.userId + "&select=request_id", hdr(s.accessToken), null)
            if (code !in 200..299) emptySet() else {
                val a = JSONArray(text)
                (0 until a.length()).map { a.getJSONObject(it).optString("request_id") }.toSet()
            }
        } catch (e: Exception) { emptySet() }
    }

    suspend fun sendOffer(s: Session, v: VehicleInfo, name: String, r: OpenReq, fare: Int, etaMin: Int): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("request_id", r.id).put("driver_id", s.userId).put("vehicle_id", v.id)
                .put("driver_name", name).put("vehicle_label", v.model).put("plate", v.plate)
                .put("fare", fare).put("eta_min", etaMin).put("status", "sent").toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/rest/v1/offers?on_conflict=request_id,driver_id", hdr(s.accessToken, "resolution=merge-duplicates,return=minimal"), body)
            if (code in 200..299) null
            else if (code == 403 || text.contains("42501")) "Too far from this pickup (max 6 km), or your live location is old. Move closer and keep location on."
            else msg(text)
        } catch (e: Exception) { NET }
    }

    // driver_arrived, driver_pickup_done, driver_no_show, driver_drop_done, driver_set_trip_status
    suspend fun rpc(s: Session, fn: String, rid: String, newStatus: String? = null): String? = withContext(Dispatchers.IO) {
        try {
            val b = JSONObject().put("rid", rid)
            if (newStatus != null) b.put("new_status", newStatus)
            val (code, text) = http("POST", Config.SUPABASE_URL + "/rest/v1/rpc/" + fn, hdr(s.accessToken), b.toString())
            if (code in 200..299) null else msg(text)
        } catch (e: Exception) { NET }
    }
}