package com.example.sharecommute.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.data.Safety
import com.example.sharecommute.data.Session
import com.example.sharecommute.ui.theme.*

// Me tab: the members I blocked, with an Unblock button.
@Composable
fun BlockedMembers(session: Session) {
    var open by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf<List<Safety.Blocked>?>(null) }
    var undo by remember { mutableStateOf("") }
    LaunchedEffect(open, undo) {
        if (undo.isNotEmpty()) { Safety.unblock(session, undo); undo = "" }
        if (open) list = Safety.blockedList(session)
    }
    TextButton(onClick = { list = null; open = true }, contentPadding = PaddingValues(0.dp)) { Text("Blocked members", color = Copper600) }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close", color = Copper600) } },
            title = { Text("Blocked members") },
            text = {
                val l = list
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    if (l == null) {
                        Text("Loading...", color = Cocoa500, fontSize = 14.sp)
                    } else if (l.isEmpty()) {
                        Text("You have not blocked anyone.", color = Cocoa500, fontSize = 14.sp)
                    } else {
                        l.forEach { m ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(m.name, color = Cocoa900, fontSize = 15.sp)
                                TextButton(onClick = { undo = m.id }) { Text("Unblock", color = Copper600) }
                            }
                        }
                    }
                }
            },
        )
    }
}