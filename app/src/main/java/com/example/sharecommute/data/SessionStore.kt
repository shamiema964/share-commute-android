package com.example.sharecommute.data

import android.content.Context

// Keeps the login on the phone so the user does not have to log in every time.
class SessionStore(context: Context) {
    private val sp = context.getSharedPreferences("auth", Context.MODE_PRIVATE)

    fun save(s: Session) {
        sp.edit().putString("at", s.accessToken).putString("rt", s.refreshToken).putString("uid", s.userId).putString("email", s.email).apply()
    }

    fun load(): Session? {
        val at = sp.getString("at", null) ?: return null
        val rt = sp.getString("rt", null) ?: return null
        val uid = sp.getString("uid", null) ?: return null
        return Session(at, rt, uid, sp.getString("email", "") ?: "")
    }

    fun clear() { sp.edit().clear().apply() }
}