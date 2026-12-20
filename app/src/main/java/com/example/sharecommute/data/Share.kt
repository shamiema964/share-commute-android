package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Pt(val lat: Double, val lng: Double, val label: String)
data class ShareInfo(
    val hostName: String, val rating: Double?, val trips: Int, val vehicle: String,
    val womenOnly: Boolean, val fromArea: String, val toArea: String, val live: Boolean, val blocked: String, val people: Int = 0, val maxPeople: Int = 0,
)
data class SharePreview(val fare: Int, val hostFare: Int, val total: Int, val extraKm: Double, val extraMin: Int, val needsDriver: Boolean)
data class ShareJoin(val id: String, val status: String, val fare: Int, val name: String, val from: String, val to: String, val extraMin: Int)

// Talks to the website's /api/share/<action> (the server decides who can join and the fare split).
object Share {
    private const val NET = "Could not reach the server. Check your internet."
    private const val GENERIC = "Something went wrong. Please try again."

    // accepts a 6-character ride code or a full invite link
    fun tokenFrom(input: String): String {
        val t = input.trim()
        val i = t.indexOf("/join/")
        val raw = if (i >= 0) t.substring(i + 6) else t
        return raw.substringBefore("?").substringBefore("#").trim().trim('/')
    }

    private fun call(s: Session, action: String, body: JSONObject): Pair<JSONObject?, String?> = try {
        val c = URL(Config.API_BASE + "/api/share/" + action).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        c.setRequestProperty("Content-Type", "application/json")
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        val j = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
        if (code in 200..299 && j.optBoolean("ok", true)) Pair(j, null)
        else Pair(null, j.optString("error").ifBlank { GENERIC })
    } catch (e: Exception) { Pair(null, NET) }

    private fun get(s: Session, path: String): String? = try {
        val c = URL(Config.SUPABASE_URL + "/rest/v1/" + path).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
        c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        c.setRequestProperty("Accept", "application/json")
        val code = c.responseCode
        val text = if (code in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        c.disconnect()
        text
    } catch (e: Exception) { null }

    private fun pt(p: Pt): JSONObject = JSONObject().put("lat", p.lat).put("lng", p.lng).put("label", p.label)

    // host: invite link (before the ride starts)
    suspend fun link(s: Session, hostId: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val (j, e) = call(s, "link", JSONObject().put("hostRequestId", hostId))
        if (j == null) Pair(null, e) else Pair(j.optString("url").ifBlank { null }, null)
    }

    // host or rider: 6-character code once the trip has started
    suspend fun liveCode(s: Session, hostId: String): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val (j, e) = call(s, "livecode", JSONObject().put("hostRequestId", hostId))
        if (j == null) Pair(null, e) else Pair(j.optString("code").ifBlank { null }, null)
    }

    // joiner: what is this ride?
    suspend fun info(s: Session, token: String): Pair<ShareInfo?, String?> = withContext(Dispatchers.IO) {
        val (j, e) = call(s, "info", JSONObject().put("token", token))
        if (j == null) Pair(null, e) else Pair(
            ShareInfo(
                hostName = j.optString("hostName").ifBlank { "Rider" },
                rating = if (j.isNull("rating")) null else j.optDouble("rating"),
                trips = j.optInt("trips"),
                vehicle = j.optString("vehicle"),
                womenOnly = j.optBoolean("womenOnly"),
                fromArea = j.optString("fromArea"),
                toArea = j.optString("toArea"),
                live = j.optBoolean("live"),
                blocked = j.optString("blocked"), people = j.optInt("people"), maxPeople = j.optInt("maxPeople"),
            ),
            null,
        )
    }

    // joiner: what would I pay?
    suspend fun preview(s: Session, token: String, from: Pt, to: Pt): Pair<SharePreview?, String?> = withContext(Dispatchers.IO) {
        val (j, e) = call(s, "preview", JSONObject().put("token", token).put("from", pt(from)).put("to", pt(to)))
        if (j == null) Pair(null, e) else Pair(
            SharePreview(j.optInt("fare"), j.optInt("hostFare"), j.optInt("total"), j.optDouble("extraKm", 0.0), j.optInt("extraMin"), j.optBoolean("needsDriver")),
            null,
        )
    }

    // joiner: send the request. Returns the new status ("accepted" or "pending_driver").
    suspend fun join(s: Session, token: String, from: Pt, to: Pt): Pair<String?, String?> = withContext(Dispatchers.IO) {
        val (j, e) = call(s, "join", JSONObject().put("token", token).put("from", pt(from)).put("to", pt(to)))
        if (j == null) Pair(null, e) else Pair(j.optString("status").ifBlank { "accepted" }, null)
    }

    // rider: approve or decline a joiner (the route changes)
    suspend fun driverAnswer(s: Session, joinId: String, accept: Boolean): String? = withContext(Dispatchers.IO) {
        call(s, "driver_answer", JSONObject().put("joinId", joinId).put("accept", accept)).second
    }

    // host or joiner: leave / remove before pickup
    suspend fun remove(s: Session, joinId: String): String? = withContext(Dispatchers.IO) {
        call(s, "remove", JSONObject().put("joinId", joinId)).second
    }

    // people who joined (or asked to join) this ride
    suspend fun joins(s: Session, hostId: String): List<ShareJoin> = withContext(Dispatchers.IO) {
        val t = get(s, "share_joins?host_request_id=eq." + hostId + "&status=in.(pending_driver,accepted,invited)&select=*") ?: return@withContext emptyList<ShareJoin>()
        try {
            val a = JSONArray(t)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                ShareJoin(
                    id = o.optString("id"), status = o.optString("status"), fare = o.optInt("share_fare"),
                    name = o.optString("joiner_first_name").ifBlank { "Passenger" },
                    from = o.optString("joiner_from"), to = o.optString("joiner_to"), extraMin = o.optInt("extra_min"),
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    // true when this ride is somebody else's shared ride that I joined
    suspend fun isJoiner(s: Session, rideId: String): Boolean = withContext(Dispatchers.IO) {
        val t = get(s, "share_joins?joiner_request_id=eq." + rideId + "&status=in.(pending_driver,accepted,invited)&select=id&limit=1")
        try { t != null && JSONArray(t).length() > 0 } catch (e: Exception) { false }
    }
}