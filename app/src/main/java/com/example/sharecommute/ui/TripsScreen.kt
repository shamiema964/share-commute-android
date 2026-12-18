package com.example.sharecommute.ui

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
            Text("Your trips", style = MaterialTheme.typography.headlineMedium, color = Cocoa900, modifier = Modifier.weight(1f))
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
                        "cancelled" -> Pair("Cancelled", Cocoa500)
                        else -> Pair("Active", Copper600)
                    }
                    Row(
                        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).border(1.dp, LineSoft, RoundedCornerShape(18.dp)).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(niceDate(t.createdAt), color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                            Text(t.vehicle.replaceFirstChar { it.uppercase() } + "  |  " + "%.1f".format(t.km) + " km", color = Cocoa500, fontSize = 13.sp)
                            Text(label, color = tint, fontSize = 13.sp, style = MaterialTheme.typography.labelLarge)
                        }
                        val shown = if (t.status == "cancelled") t.extra else t.fare + t.extra
                        Text(if (t.status == "cancelled" && shown == 0) "-" else "Rs. " + shown, color = Cocoa900, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}