package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReviewRow(val stars: Int, val comment: String, val date: String, val reviewer: String)
data class ProfileData(
    val firstName: String, val avg: Double?, val reviewCount: Int, val tripsDriver: Int, val tripsPassenger: Int,
    val since: String, val vehType: String, val vehModel: String, val reviews: List<ReviewRow>,
)

// Profile page, offer riders and the "rate your last trip" prompt after the app was closed.
object Extra {
    private fun call(method: String, path: String, s: Session, body: String?): String? = try {
        val c = URL(Config.SUPABASE_URL + "/rest/v1/" + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
        c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "application/json")
        if (body != null) {
            c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = c.responseCode
        val text = if (code in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        c.disconnect()
        text
    } catch (e: Exception) { null }

    // the ride I finished in the last 24 hours and did not rate yet (so the rating screen comes back after a restart)
    suspend fun unratedDone(s: Session): String? = withContext(Dispatchers.IO) {
        val t = call("GET", "ride_requests?passenger_id=eq." + s.userId + "&status=eq.done&order=finished_at.desc&limit=1&select=id,finished_at", s, null) ?: return@withContext null
        try {
            val a = JSONArray(t)
            if (a.length() == 0) return@withContext null
            val o = a.getJSONObject(0)
            val id = o.optString("id")
            val fin = try { java.time.OffsetDateTime.parse(o.optString("finished_at")).toInstant().toEpochMilli() } catch (e: Exception) { 0L }
            if (System.currentTimeMillis() - fin > 24 * 3600_000L) return@withContext null
            val r = call("GET", "reviews?request_id=eq." + id + "&from_user=eq." + s.userId + "&select=id", s, null) ?: return@withContext null
            if (JSONArray(r).length() > 0) null else id
        } catch (e: Exception) { null }
    }

    // offer id -> rider id (to open the rider profile)
    suspend fun offerDrivers(s: Session, rideId: String): Map<String, String> = withContext(Dispatchers.IO) {
        val t = call("GET", "offers?request_id=eq." + rideId + "&status=in.(sent,accepted)&select=id,driver_id", s, null) ?: return@withContext emptyMap<String, String>()
        try {
            val a = JSONArray(t)
            val out = HashMap<String, String>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out[o.optString("id")] = o.optString("driver_id")
            }
            out
        } catch (e: Exception) { emptyMap() }
    }

    suspend fun profile(s: Session, uid: String): ProfileData? = withContext(Dispatchers.IO) {
        val st = call("POST", "rpc/user_stats", s, JSONObject().put("uid", uid).toString()) ?: return@withContext null
        try {
            val a = JSONArray(st)
            if (a.length() == 0) return@withContext null
            val o = a.getJSONObject(0)
            val list = ArrayList<ReviewRow>()
            val rv = call("POST", "rpc/user_reviews", s, JSONObject().put("uid", uid).toString())
            if (rv != null) {
                val ra = JSONArray(rv)
                for (i in 0 until ra.length()) {
                    val r = ra.getJSONObject(i)
                    list.add(ReviewRow(r.optInt("stars"), if (r.isNull("comment")) "" else r.optString("comment"), r.optString("created_at").take(10), r.optString("reviewer")))
                }
            }
            ProfileData(
                o.optString("first_name").ifBlank { "Member" },
                if (o.isNull("avg_stars")) null else o.optDouble("avg_stars"),
                o.optInt("review_count"), o.optInt("trips_driver"), o.optInt("trips_passenger"),
                o.optString("since").take(7),
                if (o.isNull("veh_type")) "" else o.optString("veh_type"),
                if (o.isNull("veh_model")) "" else o.optString("veh_model"),
                list,
            )
        } catch (e: Exception) { null }
    }
}