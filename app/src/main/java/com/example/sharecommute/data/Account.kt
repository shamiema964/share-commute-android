package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Account {
    // asks the website server to delete this account and its data
    suspend fun delete(s: Session): String? = withContext(Dispatchers.IO) {
        try {
            val c = URL(Config.API_BASE + "/api/delete-account").openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
            c.setRequestProperty("Content-Type", "application/json")
            c.doOutput = true
            c.outputStream.use { it.write("{}".toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            c.disconnect()
            if (code in 200..299) null else (try { JSONObject(text).optString("error").ifBlank { "Could not delete the account." } } catch (e: Exception) { "Could not delete the account." })
        } catch (e: Exception) { "Could not reach the server. Check your internet." }
    }
}