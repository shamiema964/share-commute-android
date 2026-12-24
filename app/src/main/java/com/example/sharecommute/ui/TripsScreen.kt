package com.example.sharecommute.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sharecommute.data.History
import com.example.sharecommute.data.HistoryItem
import com.example.sharecommute.data.Session
import com.example.sharecommute.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun niceDate(iso: String): String = try {
    val inFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    inFmt.timeZone = TimeZone.getTimeZone("UTC")
    val d = inFmt.parse(iso.take(19))
    SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(d!!)
} catch (e: Exception) { iso.take(10) }

@Composable
fun TripsScreen(session: Session) {
    var items by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        loading = true
        items = History.list(session)
        loading = false
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).statusBarsPadding()) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("My Trips", style = MaterialTheme.typography.headlineMedium, color = Cocoa900, modifier = Modifier.weight(1f))
            TextButton(onClick = { tick++ }) { Text("Refresh", color = Copper600) }
        }
        Spacer(Modifier.height(8.dp))
        if (loading && items.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Copper600) }
        } else if (items.isEmpty()) {
            Text("No trips yet. Your first ride will show up here.", color = Cocoa500, style = MaterialTheme.typography.bodyLarge)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(items) { t ->
                    val (label, tint) = when (t.status) {
                        "done" -> Pair("Completed", Color(0xFF2E7D32))
                        "cancelled" -> Pair("Cancelled", ErrorRed)
                        else -> Pair("Active", Copper600)
                    }
                    Row(
                        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).border(1.dp, LineSoft, RoundedCornerShape(12.dp)).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(niceDate(t.createdAt), color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                            Text(t.vehicle.replaceFirstChar { it.uppercase() } + "  |  " + "%.1f".format(t.km) + " km", color = Cocoa500, fontSize = 13.sp)
                            if (t.fromLabel.isNotEmpty()) Text(t.fromLabel + (if (t.stopsText.isNotEmpty()) "  >  " + t.stopsText.replace(" | ", "  >  ") else "") + "  >  " + t.toLabel, color = Cocoa900, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(label, color = tint, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp).background(tint.copy(alpha = 0.12f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                        val shown = if (t.status == "cancelled") t.extra else t.fare + t.extra
                        Text(if (t.status == "cancelled" && shown == 0) "-" else "Rs. " + shown, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}