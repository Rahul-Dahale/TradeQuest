package com.tradequest.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tradequest.data.*
import java.util.Locale
import kotlin.math.abs

@Composable
private fun <T> Seg(label: String, items: List<T>, sel: T, text: (T) -> String, onSel: (T) -> Unit) {
    Text(label, fontSize = 12.sp, color = Color.Gray)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { FilterChip(selected = it == sel, onClick = { onSel(it) }, label = { Text(text(it)) }) } }
}

private val num = KeyboardOptions(keyboardType = KeyboardType.Number)
private val dec = KeyboardOptions(keyboardType = KeyboardType.Decimal)

/** Full order ticket: exchange, product, market/limit, quantity, validity, disclosed quantity and stop-loss. */
@Composable
fun OrderTicket(q: Quote, buy: Boolean, onDone: () -> Unit) {
    var exch by remember { mutableStateOf("NSE") }; var intra by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("MARKET") }; var qty by remember { mutableStateOf("1") }
    var limit by remember { mutableStateOf(String.format(Locale.US, "%.2f", q.ltp)) }
    var validity by remember { mutableStateOf("DAY") }; var disc by remember { mutableStateOf("") }; var sl by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val side = if (buy) 'B' else 'S'; val type = if (intra) 'I' else 'D'
    val px = Market.exchangePrice(q, exch); val n = qty.toIntOrNull() ?: 0; val lp = limit.toDoubleOrNull() ?: 0.0
    val eff = if (kind == "LIMIT" && lp > 0) lp else px
    val fees = Charges.calc(eff * n, side, type)
    val held = Broker.holdings[q.s.sym]; val pos = Broker.intraday[q.s.sym]
    val maxSell = if (intra) abs(pos?.q ?: 0) else (held?.q ?: 0)
    val marketable = kind == "MARKET" || (if (buy) lp >= px else lp in 0.0001..px)
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth().padding(12.dp).heightIn(max = 700.dp), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column { Text((if (buy) "Buy " else "Sell ") + q.s.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold); Text("${q.s.sym} · ${q.s.sector}", fontSize = 12.sp, color = Color.Gray) }
                    Text(sg(q.chg) + "%", color = pc(q.chg), fontWeight = FontWeight.Bold)
                }
                Seg("Exchange", listOf("NSE", "BSE"), exch, { "$it  ${fm(Market.exchangePrice(q, it))}" }) { exch = it }
                if (buy) Text("Available coins ${fm(Broker.coins)}", fontSize = 13.sp, color = Color.Gray)
                else Text(if (!intra) (if (held != null) "You hold ${held.q} shares · Avg price ${fm(held.avg)}" else "You don't hold any shares of this stock")
                          else (if (pos != null) "Open intraday position: ${abs(pos.q)} (${if (pos.q > 0) "long" else "short"}) · Avg ${fm(pos.avg)}" else "No open intraday position"), fontSize = 13.sp, color = Color.Gray)
                Seg("Product", listOf(false, true), intra, { if (it) "Intraday ${Broker.LEVERAGE}x" else "Delivery" }) { intra = it; if (!it) sl = "" }
                Seg("Order type", listOf("MARKET", "LIMIT"), kind, { if (it == "MARKET") "Market" else "Limit" }) { kind = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(7) }, label = { Text("Quantity") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = num)
                    if (!buy && maxSell > 0) TextButton({ qty = maxSell.toString() }) { Text("Sell all") }
                }
                if (kind == "LIMIT") {
                    OutlinedTextField(limit, { limit = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, label = { Text("Limit price") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = dec,
                        supportingText = { Text(if (buy) "Executes when the price falls to this level or lower" else "Executes when the price rises to this level or higher") })
                    Seg("Validity", listOf("DAY", "IOC"), validity, { if (it == "DAY") "Day" else "IOC" }) { validity = it }
                    Text(if (validity == "DAY") "Day: stays open until the end of the trading day." else "IOC: fills right away or is cancelled.", fontSize = 12.sp, color = Color.Gray)
                    OutlinedTextField(disc, { disc = it.filter(Char::isDigit).take(7) }, label = { Text("Disclosed quantity (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = num,
                        supportingText = { Text("Only this many shares are shown to the market. Minimum 10% of the quantity.") })
                }
                if (intra) OutlinedTextField(sl, { sl = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, label = { Text("Stop-loss trigger price (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = dec,
                    supportingText = { Text(if (buy) "Your position closes automatically if the price falls to this level" else "Your position closes automatically if the price rises to this level") })
                HorizontalDivider()
                KV("Price (${exch})", fm(eff)); KV("Order value", fm(eff * n))
                if (intra && buy) KV("Margin needed", fm(eff * n / Broker.LEVERAGE))
                KV("Brokerage", fm(fees.brk)); KV("STT / stamp duty", fm(fees.stt + fees.stamp)); KV("Exchange fee + GST", fm(fees.ex + fees.gst)); KV("Total charges", fm(fees.total))
                if (!buy) Text("You will receive about ${fm(eff * n - fees.total)}", fontSize = 13.sp, color = Up)
                err?.let { Text(it, color = Dn) }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onDone, Modifier.weight(1f)) { Text("Cancel") }
                    Button({ val e = Broker.submit(OrderReq(q, side, type, n, kind, lp, validity, exch, disc.toIntOrNull() ?: 0, sl.toDoubleOrNull() ?: 0.0)); if (e == null) onDone() else err = e },
                        Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (buy) Up else Dn)) { Text(if (!marketable) "Place limit order" else if (buy) "Buy" else "Sell") }
                }
            }
        }
    }
}

@Composable
fun StopLossDialog(sym: String, onDone: () -> Unit) {
    val pos = Broker.intraday[sym]; val q = Market.bySym[sym]
    var v by remember { mutableStateOf(if ((pos?.sl ?: 0.0) > 0) String.format(Locale.US, "%.2f", pos!!.sl) else "") }; var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDone, title = { Text("Stop-loss · $sym") },
        text = { Column {
            Text(if (pos != null && q != null) "Current price ${fm(q.ltp)}. ${if (pos.q > 0) "The position will be sold if the price falls to your trigger." else "The position will be bought back if the price rises to your trigger."}" else "No open position.", fontSize = 13.sp, color = Color.Gray)
            OutlinedTextField(v, { v = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, label = { Text("Trigger price") }, singleLine = true, keyboardOptions = dec, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            err?.let { Text(it, color = Dn) } } },
        confirmButton = { Button({ val e = Broker.setStopLoss(sym, v.toDoubleOrNull() ?: 0.0); if (e == null) onDone() else err = e }) { Text("Save") } },
        dismissButton = { Row { if ((pos?.sl ?: 0.0) > 0) TextButton({ Broker.setStopLoss(sym, 0.0); onDone() }) { Text("Remove", color = Dn) }; TextButton(onDone) { Text("Cancel") } } })
}

@Composable
fun OrdersTab() {
    var f by remember { mutableStateOf("Open") }
    var detail by remember { mutableStateOf<Order?>(null) }
    Column(Modifier.fillMaxSize()) {
        Chips(listOf("Open", "Executed", "Cancelled", "All"), f, { it }) { f = it }
        LazyColumn(Modifier.weight(1f)) {
            if (f == "Open") {
                if (Broker.pending.isEmpty()) item { Empty("No open orders. Limit orders wait here until the price is reached.") }
                items(Broker.pending.toList(), key = { it.id }) { p -> PendingRow(p) }
            } else {
                val list = Broker.orders.filter { when (f) { "Executed" -> it.status == "EXECUTED"; "Cancelled" -> it.status != "EXECUTED"; else -> true } }
                if (list.isEmpty()) item { Empty("No orders yet.") }
                items(list) { o -> OrderRow(o) { detail = o } }
            }
        }
    }
    detail?.let { OrderDetailDialog(it) { detail = null } }
}

@Composable
private fun PendingRow(p: Pending) {
    val q = Market.bySym[p.sym]
    Card(Modifier.fillMaxWidth().padding(16.dp, 6.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text((if (p.side == 'B') "Buy " else "Sell ") + p.sym + " × ${p.qty}", fontWeight = FontWeight.Bold)
                Text("Pending", color = Color(0xFFF59E0B), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Text("Limit ${fm(p.limit)} · ${if (p.type == 'I') "Intraday" else "Delivery"} · ${p.exch} · ${if (p.validity == "DAY") "Day" else "IOC"}", fontSize = 12.sp, color = Color.Gray)
            if (q != null) Text("Current price ${fm(Market.exchangePrice(q, p.exch))}", fontSize = 12.sp, color = Color.Gray)
            if (p.disclosed > 0) Text("Disclosed quantity ${p.disclosed}", fontSize = 12.sp, color = Color.Gray)
            if (p.sl > 0) Text("Stop-loss ${fm(p.sl)} after it executes", fontSize = 12.sp, color = Color.Gray)
            OutlinedButton({ Broker.cancelPending(p.id) }, Modifier.padding(top = 4.dp)) { Text("Cancel order", color = Dn) }
        }
    }
}

@Composable
fun OrderDetailDialog(o: Order, onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone) {
        Card(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
                Text("${if (o.side == 'B') "Buy" else "Sell"} ${o.sym}", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(16.dp, 0.dp))
                Text(dstr(o.time), fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp))
                KV("Status", o.status.lowercase().replaceFirstChar { it.uppercase() }, if (o.status == "EXECUTED") Up else Dn)
                KV("Product", TYPE_LABEL[o.type] ?: "—"); KV("Exchange", o.exch); KV("Order type", if (o.kind == "MARKET") "Market" else if (o.kind == "LIMIT") "Limit" else "Stop-loss")
                KV("Validity", if (o.validity == "IOC") "IOC" else "Day"); KV("Quantity", "${o.qty}"); KV("Price", fm(o.price)); KV("Value", fm(o.price * o.qty))
                if (o.status == "EXECUTED") {
                    KV("Brokerage", fm(o.b)); KV("STT / stamp duty", fm(o.st)); KV("Exchange fee + GST", fm(o.e)); KV("Total charges", fm(o.charges))
                    if (o.pnl != 0.0) KV("Profit / loss", sg(o.pnl), pc(o.pnl))
                }
                TextButton(onDone, Modifier.align(Alignment.End).padding(end = 8.dp)) { Text("Close") }
            }
        }
    }
}
