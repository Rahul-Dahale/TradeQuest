package com.tradequest.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.*
import kotlinx.coroutines.delay

@Composable
fun IpoPage() {
    var applyFor by remember { mutableStateOf<IpoDef?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val open = Market.ipoDefs.filter { d -> Broker.ipoApps.none { it.sym == d.sym } }
    LazyColumn {
        item { SectionTitle("Open for subscription") }
        if (open.isEmpty()) item { Empty("No IPOs are open right now.") }
        items(open) { d ->
            Panel { Column(Modifier.padding(14.dp)) {
                Text(d.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold); Text(d.sector, color = Color.Gray, fontSize = 13.sp)
                Text(d.about, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
                KV("Price band", "${d.low} – ${d.high}"); KV("Lot size", "${d.lot} shares"); KV("Minimum investment", fm(d.high.toDouble() * d.lot, 0)); KV("Issue size", d.size)
                Button({ applyFor = d }, Modifier.fillMaxWidth().padding(14.dp, 6.dp, 14.dp, 10.dp)) { Text("Apply") }
            }
        }
        item { SectionTitle("My applications") }
        if (Broker.ipoApps.isEmpty()) item { Empty("You haven't applied to any IPO yet.") }
        items(Broker.ipoApps.toList().reversed()) { a ->
            val d = Market.ipoDefs.first { it.sym == a.sym }
            Panel { Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(d.name, fontWeight = FontWeight.Bold); Text(fm(a.amount, 0), fontWeight = FontWeight.SemiBold) }
                Text("${a.lots} lot(s) × ${d.lot} shares at ${fm(a.price)}", fontSize = 12.sp, color = Color.Gray)
                Spacer(Modifier.height(8.dp))
                when (a.status) {
                    "pending" -> {
                        val left = ((a.allotAt - now) / 1000).coerceAtLeast(0)
                        LinearProgressIndicator(progress = { (1f - (a.allotAt - now).toFloat() / Broker.IPO_ALLOT_MS).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text("Allotment result in ${left / 60}:${"%02d".format(left % 60)}", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp))
                    }
                    "allotted" -> Text("Allotted · ${a.lots * d.lot} shares added to Holdings", color = Up, fontWeight = FontWeight.SemiBold)
                    else -> Text("Not allotted · coins refunded", color = Dn, fontWeight = FontWeight.SemiBold)
                }
            } }
        }
    }
    applyFor?.let { d ->
        var lots by remember { mutableStateOf("1") }; var err by remember { mutableStateOf<String?>(null) }
        val n = lots.toIntOrNull() ?: 0; val amt = d.high.toDouble() * d.lot * n
        AlertDialog(onDismissRequest = { applyFor = null }, title = { Text("Apply for ${d.name}") },
            text = { Column {
                Text("Bid price ${d.high} (cut-off) · ${d.lot} shares per lot", color = Color.Gray)
                OutlinedTextField(lots, { lots = it.filter(Char::isDigit).take(2) }, label = { Text("Lots (1 to 13)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text("Amount to block: ${fm(amt, 0)} coins", fontWeight = FontWeight.SemiBold); Text("Available: ${fm(Broker.coins, 0)} coins", fontSize = 13.sp, color = Color.Gray)
                Text("If you are not allotted, the full amount comes back. The result arrives in about 2 minutes.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp))
                err?.let { Text(it, color = Dn) } } },
            confirmButton = { Button({ val e = Broker.applyIpo(d, n); if (e == null) applyFor = null else err = e }) { Text("Submit application") } },
            dismissButton = { TextButton({ applyFor = null }) { Text("Cancel") } })
    }
}
