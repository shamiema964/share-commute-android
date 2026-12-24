package com.example.sharecommute.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.sharecommute.MainActivity
import com.example.sharecommute.R
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

// Saves this phone's push token on the server and shows notifications.
object Push {
    private const val CHANNEL = "rides"

    fun saveToken(c: Context, t: String) {
        c.getSharedPreferences("push", Context.MODE_PRIVATE).edit().putString("token", t).apply()
    }

    private fun savedToken(c: Context): String? =
        c.getSharedPreferences("push", Context.MODE_PRIVATE).getString("token", null)

    private suspend fun fetchToken(): String? = suspendCancellableCoroutine { cont ->
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { t ->
                if (cont.isActive) cont.resume(if (t.isSuccessful) t.result else null)
            }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun call(s: Session, fn: String, token: String): Int = try {
        val c = URL(Config.SUPABASE_URL + "/rest/v1/rpc/" + fn).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
        c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        c.setRequestProperty("Content-Type", "application/json")
        c.doOutput = true
        c.outputStream.use { it.write(JSONObject().put("p_token", token).toString().toByteArray()) }
        val code = c.responseCode
        c.disconnect()
        code
    } catch (e: Exception) { -1 }

    suspend fun upload(s: Session, token: String): Int = withContext(Dispatchers.IO) { call(s, "register_device_token", token) }

    suspend fun register(c: Context, s: Session) {
        delay(4000) // let the login refresh finish first
        val t = fetchToken() ?: savedToken(c) ?: return
        saveToken(c, t)
        upload(s, t)
    }

    suspend fun unregister(c: Context, s: Session) {
        val t = savedToken(c) ?: return
        withContext(Dispatchers.IO) { call(s, "unregister_device_token", t) }
    }

    fun show(c: Context, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Ride requests", NotificationManager.IMPORTANCE_HIGH))
        }
        val open = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify((System.currentTimeMillis() % 1000000).toInt(), n)
    }
}