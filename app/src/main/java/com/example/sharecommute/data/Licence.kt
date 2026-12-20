package com.example.sharecommute.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

// Driver licence: photos go to the private "driver-docs" bucket, the details go to /api/register-vehicle
object Licence {
    private fun shrink(ctx: Context, uri: Uri): ByteArray? {
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val k = 1600f / Math.max(bmp.width, bmp.height)
        val b = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
        val o = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 82, o)
        return o.toByteArray()
    }

    private fun send(url: String, headers: Map<String, String>, body: ByteArray): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 40000
        for ((k, v) in headers) c.setRequestProperty(k, v)
        c.doOutput = true
        c.outputStream.use { it.write(body) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        return Pair(code, text)
    }

    suspend fun registerWithDocs(
        ctx: Context, s: Session, type: String, model: String, plate: String,
        number: String, expiry: String, licence: Uri, registration: Uri,
    ): Pair<VehicleInfo?, String?> = withContext(Dispatchers.IO) {
        try {
            val a = shrink(ctx, licence) ?: return@withContext Pair(null, "Could not read the licence photo.")
            val b = shrink(ctx, registration) ?: return@withContext Pair(null, "Could not read the registration photo.")
            val h = mapOf("apikey" to Config.SUPABASE_ANON_KEY, "Authorization" to "Bearer " + s.accessToken, "Content-Type" to "image/jpeg", "x-upsert" to "true")
            val paths = ArrayList<String>()
            for ((name, bytes) in listOf("licence.jpg" to a, "registration.jpg" to b)) {
                val path = s.userId + "/" + name
                val (code, _) = send(Config.SUPABASE_URL + "/storage/v1/object/driver-docs/" + path, h, bytes)
                if (code !in 200..299) return@withContext Pair(null, "Photo upload failed (" + code + "). Please try again.")
                paths.add(path)
            }
            val body = JSONObject().put("type", type).put("model", model).put("plate", plate)
                .put("licence_number", number).put("licence_expiry", expiry)
                .put("licence_path", paths[0]).put("registration_path", paths[1]).toString().toByteArray()
            val (code, text) = send(Config.API_BASE + "/api/register-vehicle", mapOf("Authorization" to "Bearer " + s.accessToken, "Content-Type" to "application/json"), body)
            if (code in 200..299) {
                val v = Drive.vehicle(s)
                if (v != null) Pair(v, null) else Pair(null, "Saved. Please reopen the app.")
            } else Pair(null, try { JSONObject(text).optString("error", "Failed.") } catch (e: Exception) { "Failed." })
        } catch (e: Exception) { Pair(null, "Could not reach the server. Check your internet.") }
    }
}