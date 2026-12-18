package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Trip(
    val status: String,
    val offeredFare: Int,
    val finalFare: Int?,
    val acceptedOffer: String?,
    val fromLat: Double, val fromLng: Double, val toLat: Double, val toLng: Double,
    val route: List<Pair<Double, Double>>,
    val arrivedAt: String?, val pickupLeftAt: String?, val droppedAt: String?,
    val waitFee: Int, val cancelFee: Int, val vehicleType: String = "",
)
data class DriverPos(val lat: Double, val lng: Double, val updatedAt: String)

object TripApi {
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

    private fun hdr(token: String): Map<String, String> =
        mapOf("apikey" to Config.SUPABASE_ANON_KEY, "Content-Type" to "application/json", "Accept" to "application/json", "Authorization" to "Bearer " + token)

    private fun str(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.optString(k).ifBlank { null }

    suspend fun trip(s: Session, id: String): Trip? = withContext(Dispatchers.IO) {
        try {
            val cols = "status,offered_fare,final_fare,accepted_offer,from_lat,from_lng,to_lat,to_lng,route,arrived_at,pickup_left_at,dropped_at,wait_fee,cancel_fee,vehicle_type"
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/ride_requests?id=eq." + id + "&select=" + cols, hdr(s.accessToken), null)
            if (code !in 200..299) return@withContext null
            val a = JSONArray(text)
            if (a.length() == 0) return@withContext null
            val o = a.getJSONObject(0)
            val line = ArrayList<Pair<Double, Double>>()
            val ra = o.optJSONArray("route")
            if (ra != null) for (i in 0 until ra.length()) {
                val p = ra.optJSONObject(i)
                if (p != null) line.add(Pair(p.getDouble("lat"), p.getDouble("lng")))
            }
            Trip(
                status = o.optString("status"),
                offeredFare = o.optInt("offered_fare"),
                finalFare = if (o.isNull("final_fare")) null else o.optInt("final_fare"),
                acceptedOffer = str(o, "accepted_offer"),
                fromLat = o.getDouble("from_lat"), fromLng = o.getDouble("from_lng"),
                toLat = o.getDouble("to_lat"), toLng = o.getDouble("to_lng"),
                route = line,
                arrivedAt = str(o, "arrived_at"), pickupLeftAt = str(o, "pickup_left_at"), droppedAt = str(o, "dropped_at"),
                waitFee = o.optInt("wait_fee"), cancelFee = o.optInt("cancel_fee"), vehicleType = o.optString("vehicle_type"),
            )
        } catch (e: Exception) { null }
    }

    suspend fun acceptedDriverId(s: Session, rideId: String): String? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/offers?request_id=eq." + rideId + "&status=eq.accepted&select=driver_id&limit=1", hdr(s.accessToken), null)
            if (code !in 200..299) null else {
                val a = JSONArray(text)
                if (a.length() == 0) null else a.getJSONObject(0).optString("driver_id").ifBlank { null }
            }
        } catch (e: Exception) { null }
    }

    suspend fun driverPos(s: Session, driverId: String): DriverPos? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/driver_locations?driver_id=eq." + driverId + "&select=lat,lng,updated_at", hdr(s.accessToken), null)
            if (code !in 200..299) null else {
                val a = JSONArray(text)
                if (a.length() == 0) null else a.getJSONObject(0).let { DriverPos(it.getDouble("lat"), it.getDouble("lng"), it.optString("updated_at")) }
            }
        } catch (e: Exception) { null }
    }

    suspend fun reviewed(s: Session, rideId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("GET", Config.SUPABASE_URL + "/rest/v1/reviews?request_id=eq." + rideId + "&from_user=eq." + s.userId + "&select=id", hdr(s.accessToken), null)
            code in 200..299 && JSONArray(text).length() > 0
        } catch (e: Exception) { false }
    }

    suspend fun review(s: Session, rideId: String, stars: Int, comment: String): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("rid", rideId).put("p_stars", stars).put("p_comment", comment).toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/rest/v1/rpc/submit_review", hdr(s.accessToken), body)
            if (code in 200..299) null else (try { JSONObject(text).optString("message").ifBlank { "Could not send the review." } } catch (e: Exception) { "Could not send the review." })
        } catch (e: Exception) { "Could not reach the server. Check your internet." }
    }
}