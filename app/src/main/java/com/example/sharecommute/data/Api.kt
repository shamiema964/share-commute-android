package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Session(var accessToken: String, var refreshToken: String, val userId: String, val email: String)
data class AuthResult(val session: Session?, val message: String?)
data class ProfileResult(
    val error: String? = null,
    val unauthorized: Boolean = false,
    val fullName: String? = null,
    val gender: String? = null,
    val cnicStatus: String? = null,
)

object Api {
    private fun request(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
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

    private fun baseHeaders(token: String? = null): Map<String, String> {
        val h = mutableMapOf("apikey" to Config.SUPABASE_ANON_KEY, "Content-Type" to "application/json", "Accept" to "application/json")
        if (token != null) h["Authorization"] = "Bearer " + token
        return h
    }

    private fun errMsg(text: String): String = try {
        val j = JSONObject(text)
        j.optString("msg").ifBlank { j.optString("error_description").ifBlank { j.optString("message").ifBlank { "Something went wrong." } } }
    } catch (e: Exception) { "Something went wrong." }

    private fun sessionFrom(j: JSONObject): Session? {
        val at = j.optString("access_token")
        if (at.isBlank()) return null
        val user = j.optJSONObject("user")
        return Session(at, j.optString("refresh_token"), user?.optString("id") ?: "", user?.optString("email") ?: "")
    }

    suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("email", email).put("password", password).toString()
            val (code, text) = request("POST", Config.SUPABASE_URL + "/auth/v1/token?grant_type=password", baseHeaders(), body)
            if (code == 200) AuthResult(sessionFrom(JSONObject(text)), null) else AuthResult(null, errMsg(text))
        } catch (e: Exception) { AuthResult(null, "Could not reach the server. Check your internet.") }
    }

    suspend fun signUp(email: String, password: String, fullName: String): AuthResult = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("email", email).put("password", password)
                .put("data", JSONObject().put("full_name", fullName)).toString()
            val (code, text) = request("POST", Config.SUPABASE_URL + "/auth/v1/signup", baseHeaders(), body)
            if (code !in 200..299) return@withContext AuthResult(null, errMsg(text))
            val s = sessionFrom(JSONObject(text))
            if (s != null) AuthResult(s, null) else AuthResult(null, "Account created. Check your email to confirm it, then log in.")
        } catch (e: Exception) { AuthResult(null, "Could not reach the server. Check your internet.") }
    }

    suspend fun refresh(refreshToken: String): Session? = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("refresh_token", refreshToken).toString()
            val (code, text) = request("POST", Config.SUPABASE_URL + "/auth/v1/token?grant_type=refresh_token", baseHeaders(), body)
            if (code == 200) sessionFrom(JSONObject(text)) else null
        } catch (e: Exception) { null }
    }

    suspend fun profile(s: Session): ProfileResult = withContext(Dispatchers.IO) {
        try {
            val url = Config.SUPABASE_URL + "/rest/v1/profiles?id=eq." + s.userId + "&select=full_name,gender,cnic_status"
            val (code, text) = request("GET", url, baseHeaders(s.accessToken), null)
            if (code == 401) return@withContext ProfileResult(unauthorized = true, error = "Session expired.")
            if (code !in 200..299) return@withContext ProfileResult(error = errMsg(text))
            val arr = JSONArray(text)
            if (arr.length() == 0) return@withContext ProfileResult()
            val o = arr.getJSONObject(0)
            ProfileResult(
                fullName = o.optString("full_name").ifBlank { null },
                gender = o.optString("gender").ifBlank { null },
                cnicStatus = o.optString("cnic_status").ifBlank { null },
            )
        } catch (e: Exception) { ProfileResult(error = "Could not reach the server. Check your internet.") }
    }
}