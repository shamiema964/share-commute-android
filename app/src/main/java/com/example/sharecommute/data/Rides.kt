package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Offer(val id: String, val driverName: String, val vehicle: String, val plate: String, val fare: Int, val etaMin: Int, val status: String)
data class RideState(val status: String, val offeredFare: Int)

object Rides {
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

    private fun hdr(token: String?, prefer: String? = null): Map<String, String> {
        val h = mutableMapOf("apikey" to Config.SUPABASE_ANON_KEY, "Content-Type" to "application/json", "Accept" to "application/json")
        if (token != null) h["Authorization"] = "Bearer " + token
        if (prefer != null) h["Prefer"] = prefer
        return h
    }

    private fun err(text: String): String = try {
        val j = JSONObject(text)
        j.optString("msg").ifBlank { j.optString("error_description").ifBlank { j.optString("message").ifBlank { j.optString("error").ifBlank { "Something went wrong." } } } }
    } catch (e: Exception) { "Something went wrong." }

    private fun sessionFrom(j: JSONObject): Session? {
        val at = j.optString("access_token")
        if (at.isBlank()) return null
        val u = j.optJSONObject("user")
        val label = (u?.optString("email") ?: "").ifBlank { u?.optString("phone") ?: "" }
        return Session(at, j.optString("refresh_token"), u?.optString("id") ?: "", label)
    }

    // 0300-1234567 or 923001234567 -> +923001234567 (same rule as the website)
    fun toE164(p: String): String? {
        val d = p.filter { it.isDigit() }
        if (d.matches(Regex("03\\d{9}"))) return "+92" + d.substring(1)
        if (d.matches(Regex("923\\d{9}"))) return "+" + d
        return null
    }

    // ---------- login by SMS code ----------
    suspend fun sendOtp(phone: String, create: Boolean = true): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("phone", phone).put("create_user", create).toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/auth/v1/otp", hdr(null), body)
            if (code in 200..299) null else err(text)
        } catch (e: Exception) { NET }
    }

    suspend fun verifyOtp(phone: String, token: String): AuthResult = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("type", "sms").put("phone", phone).put("token", token).toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/auth/v1/verify", hdr(null), body)
            if (code in 200..299) AuthResult(sessionFrom(JSONObject(text)), null) else AuthResult(null, "Wrong or expired code.")
        } catch (e: Exception) { AuthResult(null, NET) }
    }

    // ---------- CNIC (the server decides male / female) ----------
    suspend fun submitCnic(s: Session, cnic: String, fullName: String): String? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("cnic", cnic).put("fullName", fullName).toString()
            val (code, text) = http("POST", Config.API_BASE + "/api/verify-cnic", hdr(s.accessToken), body)
            if (code in 200..299) null else err(text)
        } catch (e: Exception) { NET }
    }

    // ---------- rides ----------
    suspend fun createRide(
        s: Session, gender: String, womenOnly: Boolean,
        fromLat: Double, fromLng: Double, toLat: Double, toLng: Double,
        route: RouteInfo, vehicle: String, recommended: Int, offered: Int, allowShare: Boolean, fromLabel: String = "Pinned location", toLabel: String = "Pinned location", shareMax: Int = 3, stopsText: String = "",
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val line = JSONArray()
            for (p in route.line) line.put(JSONObject().put("lat", p.first).put("lng", p.second))
            val km = Math.max(1.0, Math.round(route.km * 10.0) / 10.0)
            val body = JSONObject()
                .put("passenger_id", s.userId).put("passenger_gender", gender).put("women_only", womenOnly)
                .put("from_label", fromLabel).put("from_lat", fromLat).put("from_lng", fromLng)
                .put("to_label", toLabel).put("to_lat", toLat).put("to_lng", toLng)
                .put("distance_km", km).put("route", line).put("vehicle_type", vehicle)
                .put("recommended_fare", recommended).put("offered_fare", offered)
                .put("seats", 1).put("allow_share", allowShare).put("share_max", shareMax).put("stops_text", if (stopsText.isEmpty()) JSONObject.NULL else stopsText).toString()
            val (code, text) = http("POST", Config.SUPABASE_URL + "/rest/v1/ride_requests", hdr(s.accessToken, "return=representation"), body)
            if (code == 401) return@withContext Pair(null, "Session expired. Log out and log in again.")
            if (code !in 200..299) return@withContext Pair(null, err(text))
            Pair(JSONArray(text).getJSONObject(0).getString("id"), null)
        } catch (e: Exception) { Pair(null, NET) }
    }

    suspend fun activeRide(s: Session): String? = withContext(Dispatchers.IO) {
        try {
            val url = Config.SUPABASE_URL + "/rest/v1/ride_requests?passenger_id=eq." + s.userId + "&status=in.(open,accepted,ongoing)&order=created_at.desc&limit=1&select=id"
            val (code, text) = http("GET", url, hdr(s.accessToken), null)
            if (code !in 200..299) null else {
                val a = JSONArray(text)
                if (a.length() == 0) null else a.getJSONObject(0).getString("id")
            }
        } catch (e: Exception) { null }
    }

    suspend fun rideState(s: Session, id: String): RideState? = withContext(Dispatchers.IO) {
        try {
            val url = Config.SUPABASE_URL + "/rest/v1/ride_requests?id=eq." + id + "&select=status,offered_fare"
            val (code, text) = http("GET", url, hdr(s.accessToken), null)
            if (code !in 200..299) null else {
                val a = JSONArray(text)
                if (a.length() == 0) null else a.getJSONObject(0).let { RideState(it.optString("status"), it.optInt("offered_fare")) }
            }
        } catch (e: Exception) { null }
    }

    suspend fun offers(s: Session, id: String): List<Offer> = withContext(Dispatchers.IO) {
        try {
            val blockedIds = Safety.blockedIds(s)
            val url = Config.SUPABASE_URL + "/rest/v1/offers?request_id=eq." + id + "&status=in.(sent,accepted)&order=fare.asc&select=*" + Safety.driverFilter(blockedIds)
            val (code, text) = http("GET", url, hdr(s.accessToken), null)
            if (code !in 200..299) emptyList() else {
                val a = JSONArray(text)
                (0 until a.length()).map {
                    val o = a.getJSONObject(it)
                    Offer(o.optString("id"), o.optString("driver_name"), o.optString("vehicle_label"), o.optString("plate"), o.optInt("fare"), o.optInt("eta_min"), o.optString("status"))
                }
            }
        } catch (e: Exception) { emptyList() }
    }

    // same three steps as the website
    suspend fun acceptOffer(s: Session, rideId: String, o: Offer): String? = withContext(Dispatchers.IO) {
        try {
            val h = hdr(s.accessToken, "return=minimal")
            val base = Config.SUPABASE_URL + "/rest/v1/"
            val (c1, t1) = http("PATCH", base + "offers?id=eq." + o.id, h, JSONObject().put("status", "accepted").toString())
            if (c1 !in 200..299) return@withContext err(t1)
            http("PATCH", base + "offers?request_id=eq." + rideId + "&id=neq." + o.id, h, JSONObject().put("status", "rejected").toString())
            val (c3, t3) = http("PATCH", base + "ride_requests?id=eq." + rideId, h,
                JSONObject().put("status", "accepted").put("accepted_offer", o.id).put("offered_fare", o.fare).toString())
            if (c3 !in 200..299) err(t3) else null
        } catch (e: Exception) { NET }
    }

    suspend fun cancel(s: Session, rideId: String): String? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("PATCH", Config.SUPABASE_URL + "/rest/v1/ride_requests?id=eq." + rideId, hdr(s.accessToken, "return=minimal"),
                JSONObject().put("status", "cancelled").toString())
            if (code in 200..299) null else err(text)
        } catch (e: Exception) { NET }
    }
}