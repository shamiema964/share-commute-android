package com.example.sharecommute

import com.example.sharecommute.data.Push
import com.example.sharecommute.data.SessionStore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShareCommuteMessaging : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Push.saveToken(this, token)
        val s = SessionStore(this).load() ?: return
        CoroutineScope(Dispatchers.IO).launch { Push.upload(s, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        Push.show(this, d["title"] ?: "Share Commute", d["body"] ?: "You have a new update.")
    }
}