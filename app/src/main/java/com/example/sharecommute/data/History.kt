package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class HistoryItem(val id: String, val status: String, val fare: Int, val extra: Int, val createdAt: String, val km: Double, val vehicle: String, val fromLabel: String = "", val toLabel: String = "", val stopsText: String = "")

object History {
    suspend fun list(s: Session): List<HistoryItem> = withContext(Dispatchers.IO) {
        try {
            val cols = "id,status,offered_fare,final_fare,wait_fee,cancel_fee,created_at,distance_km,vehicle_type,from_label,to_label,stops_text"
            val url = Config.SUPABASE_URL + "/rest/v1/ride_requests?passenger_id=eq." + s.userId + "&order=created_at.desc&limit=40&select=" + cols
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 20000
            c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
            c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            c.disconnect()
            if (code !in 200..299) return@withContext emptyList()
            val a = JSONArray(text)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                HistoryItem(
                    id = o.optString("id"), fromLabel = o.optString("from_label"), stopsText = o.optString("stops_text"), toLabel = o.optString("to_label"),
                    status = o.optString("status"),
                    fare = if (o.isNull("final_fare")) o.optInt("offered_fare") else o.optInt("final_fare"),
                    extra = o.optInt("wait_fee") + o.optInt("cancel_fee"),
                    createdAt = o.optString("created_at"),
                    km = o.optDouble("distance_km", 0.0),
                    vehicle = o.optString("vehicle_type"),
                )
            }
        } catch (e: Exception) { emptyList() }
    }
}