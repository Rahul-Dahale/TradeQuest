package com.tradequest.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.Broker
import com.tradequest.data.Reward
import kotlinx.coroutines.delay

@Composable
fun FundsPage() {
    var msg by remember { mutableStateOf<String?>(null) }
    var active by remember { mutableStateOf<Reward?>(null) }
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick = System.currentTimeMillis() } }
    val m = Broker.margin()
    val colors = listOf(Color(0xFF0F766E), Color(0xFF0EA5A4), Color(0xFF2563EB))
    Column {
        Hero("Available coins", fm(Broker.coins), listOf("Margin used" to fm(m), "Total coins" to fm(Broker.coins + m), "Invested" to fm(Broker.stats().inv)))
        SectionTitle("Free coins")
        Panel {
            Broker.REWARDS.forEachIndexed { i, r ->
                val ready = tick > 0 && Broker.rewardReady(r)
                Row(Modifier.fillMaxWidth().padding(14.dp, 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBox(if (ready) Icons.Filled.CardGiftcard else Icons.Filled.Lock, if (ready) colors[i] else Color.Gray)
                        Column {
                            Text("+${fm(r.coins.toDouble(), 0)} coins", fontWeight = FontWeight.Bold)
                            Text(if (ready) "Ready to claim" else "Come back later", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                    Button(enabled = ready, onClick = { active = r }) { Text(if (ready) "Claim" else "Locked") }
                }
            }
        }
        msg?.let { Text(it, color = Up, modifier = Modifier.padding(16.dp, 0.dp)) }
        Text("Coins cannot be withdrawn.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(16.dp))
    }
    active?.let { r -> RewardTimerDialog(r) { got -> active = null; if (got) msg = "+${fm(r.coins.toDouble(), 0)} coins added" } }
}

/** A plain 5-second countdown. Finish it to claim the reward. */
@Composable
fun RewardTimerDialog(reward: Reward, onClose: (Boolean) -> Unit) {
    var left by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) { while (left > 0) { delay(1000); left-- } }
    val progress by animateFloatAsState(1f - left / 5f, tween(900, easing = LinearEasing), label = "timer")
    AlertDialog(onDismissRequest = { onClose(false) },
        title = { Text("Earn ${fm(reward.coins.toDouble(), 0)} coins") },
        text = { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(84.dp), strokeWidth = 7.dp)
                Text(if (left > 0) "$left" else "✓", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(12.dp))
            Text(if (left > 0) "Please wait $left second${if (left == 1) "" else "s"}…" else "All done! Tap Claim to get your coins.")
        } },
        confirmButton = { Button(enabled = left == 0, onClick = { Broker.claimReward(reward); onClose(true) }) { Text("Claim") } },
        dismissButton = { TextButton({ onClose(false) }) { Text("Cancel") } })
}
