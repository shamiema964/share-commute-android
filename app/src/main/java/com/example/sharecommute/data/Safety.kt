package com.example.sharecommute.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Report and block other members.
object Safety {
    private var cache: Set<String> = emptySet()
    private var cachedAt = 0L

    private fun rpc(s: Session, fn: String, body: JSONObject): Pair<Int, String> = try {
        val c = URL(Config.SUPABASE_URL + "/rest/v1/rpc/" + fn).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("apikey", Config.SUPABASE_ANON_KEY)
        c.setRequestProperty("Authorization", "Bearer " + s.accessToken)
        c.setRequestProperty("Content-Type", "application/json")
        c.doOutput = true
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        Pair(code, text)
    } catch (e: Exception) { Pair(-1, "") }

    // ids I blocked (kept for 20 seconds so the lists do not ask the server every time)
    suspend fun blockedIds(s: Session): Set<String> = withContext(Dispatchers.IO) {
        if (System.currentTimeMillis() - cachedAt < 20_000L) return@withContext cache
        val (code, text) = rpc(s, "my_blocked", JSONObject())
        if (code in 200..299) {
            try {
                val a = JSONArray(text)
                val out = HashSet<String>()
                for (i in 0 until a.length()) out.add(a.optString(i))
                cache = out
                cachedAt = System.currentTimeMillis()
            } catch (e: Exception) { }
        }
        cache
    }

    suspend fun block(s: Session, uid: String): Boolean = withContext(Dispatchers.IO) {
        val ok = rpc(s, "block_user", JSONObject().put("p_user", uid)).first in 200..299
        if (ok) { cache = cache + uid; cachedAt = System.currentTimeMillis() }
        ok
    }

    suspend fun report(s: Session, uid: String, reason: String): Boolean = withContext(Dispatchers.IO) {
        rpc(s, "report_user", JSONObject().put("p_user", uid).put("p_reason", reason)).first in 200..299
    }

    data class Blocked(val id: String, val name: String)

    suspend fun blockedList(s: Session): List<Blocked> = withContext(Dispatchers.IO) {
        val (code, text) = rpc(s, "my_blocked_list", JSONObject())
        if (code !in 200..299) return@withContext emptyList<Blocked>()
        try {
            val arr = JSONArray(text)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Blocked(o.optString("id"), o.optString("first_name").ifBlank { "Member" })
            }
        } catch (e: Exception) { emptyList<Blocked>() }
    }

    suspend fun unblock(s: Session, uid: String): Boolean = withContext(Dispatchers.IO) {
        val ok = rpc(s, "unblock_user", JSONObject().put("p_user", uid)).first in 200..299
        if (ok) { cache = cache - uid; cachedAt = System.currentTimeMillis() }
        ok
    }

    fun driverFilter(blocked: Set<String>): String =
        if (blocked.isEmpty()) "" else "&driver_id=not.in.(" + blocked.joinToString(",") + ")"
}