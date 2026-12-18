package com.example.sharecommute.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

// Google sign-in through Supabase in the browser (PKCE).
object GoogleAuth {
    var callback by mutableStateOf<String?>(null)
    private const val FLAGS = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
    private fun prefs(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun start(c: Context) {
        val verifier = Base64.encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) }, FLAGS)
        prefs(c).edit().putString("pkce", verifier).apply()
        val challenge = Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()), FLAGS)
        val url = Config.SUPABASE_URL + "/auth/v1/authorize?provider=google&redirect_to=" + Uri.encode("sharecommute://auth") +
            "&code_challenge=" + challenge + "&code_challenge_method=s256&prompt=select_account"
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    // returns null when this link was already used
    suspend fun finish(c: Context, link: String): AuthResult? {
        val verifier = prefs(c).getString("pkce", null) ?: return null
        prefs(c).edit().remove("pkce").apply()
        val code = Uri.parse(link).getQueryParameter("code") ?: return AuthResult(null, "Google sign-in was cancelled or failed.")
        return withContext(Dispatchers.IO) {
            try {
                val h = URL(Config.SUPABASE_URL + "/auth/v1/token?grant_type=pkce").openConnection() as HttpURLConnection
                h.requestMethod = "POST"
                h.connectTimeout = 15000
                h.readTimeout = 20000
                h.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
                h.setRequestProperty("Content-Type", "application/json")
                h.doOutput = true
                h.outputStream.use { it.write(JSONObject().put("auth_code", code).put("code_verifier", verifier).toString().toByteArray()) }
                if (h.responseCode != 200) AuthResult(null, "Google sign-in failed. Try again.")
                else {
                    val j = JSONObject(h.inputStream.bufferedReader().use { it.readText() })
                    val u = j.getJSONObject("user")
                    AuthResult(Session(j.getString("access_token"), j.getString("refresh_token"), u.getString("id"), u.optString("email")), null)
                }
            } catch (e: Exception) { AuthResult(null, "Could not reach the server. Check your internet.") }
        }
    }
}