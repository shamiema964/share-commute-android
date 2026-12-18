package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Place(val name: String, val lat: Double, val lng: Double)

// Place names via MapTiler geocoding (uses the same key as the map). Without a key everything quietly returns nothing.
object Places {
    // "Society UMT, Cafe Road, Lahore, Punjab, Pakistan" -> "Society UMT, Cafe Road, Lahore"
    fun short(name: String): String = name.split(",").map { it.trim() }.filter { p -> p.isNotEmpty() && p.none { c -> c.code in 0x0600..0x06FF } && !Regex("^\\d{5}(\\s.*)?$").matches(p) }.take(3).joinToString(", ")

    private fun get(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 12000
        c.setRequestProperty("User-Agent", "ShareCommute/1.0")
        val code = c.responseCode
        val text = if (code in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        c.disconnect()
        text
    } catch (e: Exception) { null }

    suspend fun search(q: String): List<Place> = withContext(Dispatchers.IO) {
        val key = Config.MAPTILER_KEY
        if (key.isBlank() || q.isBlank()) return@withContext emptyList<Place>()
        val url = "https://api.maptiler.com/geocoding/" + URLEncoder.encode(q, "UTF-8") + ".json?key=" + key + "&country=pk&limit=6&language=en&proximity=74.3587,31.5204"
        val text = get(url) ?: return@withContext emptyList<Place>()
        try {
            val f = JSONObject(text).optJSONArray("features") ?: return@withContext emptyList<Place>()
            (0 until f.length()).mapNotNull {
                val o = f.getJSONObject(it)
                val c = o.optJSONArray("center")
                if (c == null || c.length() < 2) null
                else Place(short(o.optString("place_name").ifBlank { o.optString("text") }), c.getDouble(1), c.getDouble(0))
            }
        } catch (e: Exception) { emptyList() }
    }

    suspend fun reverse(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        val key = Config.MAPTILER_KEY
        if (key.isBlank()) return@withContext null
        val text = get("https://api.maptiler.com/geocoding/" + lng + "," + lat + ".json?key=" + key + "&limit=1&language=en") ?: return@withContext null
        try {
            val f = JSONObject(text).optJSONArray("features")
            if (f == null || f.length() == 0) null else f.getJSONObject(0).optString("place_name").ifBlank { null }?.let { short(it) }
        } catch (e: Exception) { null }
    }
}