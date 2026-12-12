package com.tradequest.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.R
import com.tradequest.data.Broker
import com.tradequest.data.Note

/** Bell icon for the top bar. It shakes when something new arrives and shows how many are unread. */
@Composable
fun BellButton(onClick: () -> Unit) {
    val rot = remember { Animatable(0f) }; val n = Broker.unreadCount
    LaunchedEffect(n) { if (n > 0) { repeat(3) { rot.animateTo(16f, tween(70)); rot.animateTo(-16f, tween(70)) }; rot.animateTo(0f, tween(70)) } }
    IconButton(onClick) {
        BadgedBox(badge = { if (n > 0) Badge { Text(if (n > 99) "99+" else "$n") } }) {
            Icon(painterResource(R.drawable.ic_bell), "Notifications", Modifier.rotate(rot.value))
        }
    }
}

private fun style(type: String): Pair<ImageVector, Color> = when (type) {
    "buy" -> Icons.Filled.TrendingUp to Up
    "sell" -> Icons.Filled.TrendingDown to Dn
    "sip", "autopay" -> Icons.Filled.Repeat to Color(0xFF0EA5A4)
    "limit" -> Icons.Filled.Schedule to Color(0xFFF59E0B)
    "transfer" -> Icons.Filled.SwapHoriz to Color(0xFF4F46E5)
    "reward" -> Icons.Filled.CardGiftcard to Color(0xFFEC4899)
    "referral" -> Icons.Filled.Group to Color(0xFF7C3AED)
    "ipo" -> Icons.Filled.Campaign to Color(0xFF6366F1)
    else -> Icons.Filled.Info to Color(0xFF64748B)
}

private fun ago(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60000
    return when { m < 1 -> "Just now"; m < 60 -> "$m min ago"; m < 1440 -> "${m / 60} hr ago"; else -> dday(t) }
}

@Composable
fun NotificationsPage() {
    DisposableEffect(Unit) { onDispose { Broker.markAllRead() } }
    Column(Modifier.fillMaxSize()) {
        if (Broker.notes.isEmpty()) {
            val inf = rememberInfiniteTransition(label = "bell")
            val r by inf.animateFloat(-10f, 10f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r")
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(painterResource(R.drawable.ic_bell), null, Modifier.size(72.dp).rotate(r), tint = Color.Gray)
                Spacer(Modifier.height(12.dp)); Text("You're all caught up", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Trades, SIP auto-debits, limit orders, IPOs and coin transfers will show up here.", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${Broker.notes.size} notifications", color = Color.Gray); TextButton({ Broker.clearNotes() }) { Text("Clear all") }
            }
            LazyColumn { items(Broker.notes.toList()) { NoteRow(it) } }
        }
    }
}

@Composable
private fun NoteRow(n: Note) {
    val (icon, color) = style(n.type)
    Row(Modifier.fillMaxWidth().background(if (n.read) Color.Transparent else MaterialTheme.colorScheme.primary.copy(alpha = .07f)).padding(16.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBox(icon, color)
        Column(Modifier.weight(1f)) {
            Text(n.title, fontWeight = FontWeight.SemiBold); Text(n.body, fontSize = 13.sp, color = Color.Gray)
            Text(ago(n.t), fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(top = 2.dp))
        }
        if (!n.read) Box(Modifier.padding(top = 6.dp).size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}
