package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.*

// Same numbers as the website (matching.ts)
data class VehicleSpec(val key: String, val label: String, val sub: String, val base: Int, val perKm: Int, val min: Int, val seats: Int, val glb: String)

val VEHICLES = listOf(
    VehicleSpec("bike", "Bike", "1 passenger", 40, 18, 80, 1, "bike.glb"),
    VehicleSpec("auto", "Auto", "Rickshaw", 60, 28, 120, 3, "auto.glb"),
    VehicleSpec("economy", "Economy", "Alto, Cultus", 100, 42, 200, 3, "car_scene.glb"),
    VehicleSpec("premium", "Premium", "Civic, Corolla, AC", 180, 75, 400, 3, "premium.glb"),
)

fun round10(n: Double): Int = (Math.round(n / 10.0) * 10).toInt()

// rush hour: 7-10 morning, 4-8 evening
fun isPeak(): Boolean {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return h in 7..9 || h in 16..19
}

fun recommendedFare(km: Double, v: VehicleSpec, peak: Boolean, petrol: Double = 265.0): Int {
    val raw = max(v.min.toDouble(), v.base + v.perKm * (0.6 + 0.4 * (petrol / 265.0)) * km) * (if (peak) 1.25 else 1.0)
    return round10(raw)
}

data class RouteInfo(val km: Double, val minutes: Double, val line: List<Pair<Double, Double>>)

object Routing {
    private fun hav(a1: Double, o1: Double, a2: Double, o2: Double): Double {
        val dLat = Math.toRadians(a2 - a1)
        val dLng = Math.toRadians(o2 - o1)
        val x = sin(dLat / 2).pow(2) + cos(Math.toRadians(a1)) * cos(Math.toRadians(a2)) * sin(dLng / 2).pow(2)
        return 2 * 6371.0 * asin(sqrt(x))
    }

    // Real road distance from OSRM (same service as the website). Falls back to straight line x 1.35.
    suspend fun route(fLat: Double, fLng: Double, tLat: Double, tLng: Double, via: List<Pair<Double, Double>> = emptyList()): RouteInfo = withContext(Dispatchers.IO) {
        try {
            val url = "https://router.project-osrm.org/route/v1/driving/" + fLng + "," + fLat + ";" + via.joinToString("") { it.second.toString() + "," + it.first + ";" } + tLng + "," + tLat + "?overview=simplified&geometries=geojson"
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 12000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "ShareCommute/1.0")
            val text = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()
            val rt = JSONObject(text).getJSONArray("routes").getJSONObject(0)
            val coords = rt.getJSONObject("geometry").getJSONArray("coordinates")
            val line = ArrayList<Pair<Double, Double>>()
            for (i in 0 until coords.length()) {
                val p = coords.getJSONArray(i)
                line.add(Pair(p.getDouble(1), p.getDouble(0)))
            }
            RouteInfo(rt.getDouble("distance") / 1000.0, rt.getDouble("duration") / 60.0, line)
        } catch (e: Exception) {
            val km = hav(fLat, fLng, tLat, tLng) * 1.35
            RouteInfo(km, km / 24.0 * 60.0, listOf(Pair(fLat, fLng), Pair(tLat, tLng)))
        }
    }
}