
package com.example.sharecommute.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// An invite link opened from WhatsApp / SMS / browser waits here until the Join screen picks it up.
object PendingJoin {
    var token by mutableStateOf<String?>(null)

    fun take(): String? {
        val t = token
        token = null
        return t
    }
}