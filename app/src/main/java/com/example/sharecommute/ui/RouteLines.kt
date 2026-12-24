package com.example.sharecommute.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.ui.theme.*

// Pickup, then each stop, then drop-off, one under the other
@Composable
fun RouteLines(from: String, stopsText: String, to: String) {
    val stops = stopsText.split(" | ").filter { it.isNotBlank() }
    Column(Modifier.fillMaxWidth()) {
        PlaceLine(Color(0xFF2E9E5B), "Pickup", from)
        stops.forEachIndexed { i, s -> PlaceLine(Copper400, "Stop " + (i + 1), s) }
        PlaceLine(ErrorRed, "Drop-off", to)
    }
}

@Composable
private fun PlaceLine(dot: Color, caption: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(9.dp).background(dot, CircleShape))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(caption, color = Cocoa500, fontSize = 10.sp)
            Text(text, color = Cocoa900, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}