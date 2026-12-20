package com.example.sharecommute.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.sharecommute.R
import com.example.sharecommute.ui.theme.*

// The user picks one of these. Saved on this phone for now.
val AVATARS = listOf("peace" to R.drawable.avatar_peace, "drive" to R.drawable.mascot_drive, "search" to R.drawable.mascot_search, "party" to R.drawable.mascot_party)

object AvatarStore {
    var current: String = ""
    fun get(c: Context, uid: String): String = c.getSharedPreferences("app", Context.MODE_PRIVATE).getString("avatar_" + uid, "") ?: ""
    fun set(c: Context, uid: String, id: String) { c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putString("avatar_" + uid, id).apply() }
}

@Composable
fun AvatarImage(id: String, size: Dp) {
    val res = AVATARS.firstOrNull { it.first == id }?.second ?: return
    Image(painterResource(res), null, Modifier.size(size).clip(CircleShape).background(Peach).padding(size / 10), contentScale = ContentScale.Fit)
}

@Composable
fun AvatarPicker(current: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Choose your avatar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in AVATARS.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for ((id, _) in row) {
                            Box(Modifier.size(84.dp).clip(CircleShape).border(if (id == current) BorderStroke(3.dp, Copper600) else BorderStroke(1.dp, LineSoft), CircleShape).clickable { onPick(id) }, contentAlignment = Alignment.Center) { AvatarImage(id, 84.dp) }
                        }
                    }
                }
                TextButton(onClick = { onPick("") }) { Text("Use my initial", color = Copper600) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}