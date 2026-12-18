package com.example.sharecommute

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.sharecommute.ui.AppRoot
import com.example.sharecommute.ui.theme.ShareTheme

class MainActivity : ComponentActivity() {
    // an invite link opened from WhatsApp, SMS or the browser
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(i: android.content.Intent?) {
        val u = i?.data?.toString()
        if (u != null && u.startsWith("sharecommute://auth")) com.example.sharecommute.data.GoogleAuth.callback = u
        if (u != null && u.contains("/join/")) com.example.sharecommute.data.PendingJoin.token = u
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        handleLink(intent)
        setContent { ShareTheme { AppRoot() } }
    }
}