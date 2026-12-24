@file:OptIn(ExperimentalMaterial3Api::class)
package com.tradequest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MainShell(onLogout: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf<Quote?>(null) }
    var page by remember { mutableStateOf<String?>(null) }
    var idx by remember { mutableStateOf<Int?>(null) }
    BackHandler(sel != null || idx != null || page != null) { if (sel != null) sel = null else if (idx != null) idx = null else page = null }
    val s = sel; val p = page; val ii = idx
    if (s != null) StockScreen(s) { sel = null }
    else if (ii != null) IndexScreen(ii, { sel = it }, { idx = null; page = "Options" }) { idx = null }
    else if (p != null) ReportScreen(p, onLogout) { page = null }
    else Scaffold(
        topBar = { TopAppBar(title = { Text("TradeQuest", fontWeight = FontWeight.ExtraBold) },
            actions = { BellButton { page = "Notifications" }; TextButton({ page = "Funds & Store" }) { Icon(Icons.Filled.AccountBalanceWallet, null); Spacer(Modifier.width(6.dp)); Text(fm(Broker.coins, 0), fontWeight = FontWeight.Bold) } }) },
        bottomBar = {
            NavigationBar {
                listOf("Home" to Icons.Filled.Home, "Explore" to Icons.Filled.Search, "Orders" to Icons.Filled.Receipt,
                    "Portfolio" to Icons.Filled.PieChart, "Account" to Icons.Filled.Person).forEachIndexed { i, (l, ic) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(ic, null) }, label = { Text(l, fontSize = 11.sp) })
                }
            }
        }) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> HomeTab({ sel = it }, { page = it }, { tab = 1 }, { idx = it })
                1 -> ExploreTab({ sel = it }, { page = it })
                2 -> OrdersTab()
                3 -> PortfolioTab({ sel = it }, { tab = 1 })
                else -> AccountTab({ page = it }, onLogout)
            }
        }
    }
    if (!Broker.flag("tour")) TourDialog()
    Broker.incoming.firstOrNull()?.let { ReceivedDialog(it) { if (Broker.incoming.isNotEmpty()) Broker.incoming.removeAt(0) } }
}

@Composable
fun HomeTab(open: (Quote) -> Unit, go: (String) -> Unit, toExplore: () -> Unit, openIndex: (Int) -> Unit) {
    var scr by remember { mutableStateOf(Screener.TRENDING) }
    val st = Broker.stats()
    LazyColumn {
        item {
            Hero("Available coins", fm(Broker.coins), listOf("Margin used" to fm(Broker.margin()), "Invested" to fm(st.inv), "Today's P&L" to sg(st.day)),
                action = { Button({ go("Funds & Store") }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E))) { Text("Add coins") } })
        }
        item {
            Row(Modifier.fillMaxWidth().padding(8.dp, 0.dp)) {
                Tile(Icons.Filled.Bolt, "Screeners", Color(0xFFF59E0B), Modifier.weight(1f), toExplore)
                Tile(Icons.Filled.ShowChart, "Options", Color(0xFF0D9488), Modifier.weight(1f)) { go("Options") }
                Tile(Icons.Filled.Repeat, "SIP", Color(0xFF0EA5A4), Modifier.weight(1f)) { go("SIP") }
                Tile(Icons.Filled.Campaign, "IPO", Color(0xFF2563EB), Modifier.weight(1f)) { go("IPO") }
                Tile(Icons.Filled.School, "Learn", Color(0xFF0E7490), Modifier.weight(1f)) { go("Learn") }
            }
        }
        item { FeedStatus() }
        item {
            LazyRow(contentPadding = PaddingValues(16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(Market.indices.indices.toList()) { k -> val i = Market.indices[k]; Card(onClick = { openIndex(k) }) { Column(Modifier.padding(12.dp)) {
                    Text(i.name, fontSize = 12.sp, color = Color.Gray); Text(fm(Market.indexValue(i)), fontWeight = FontWeight.Bold)
                    Text(sg(Market.indexChg(i)) + "%", color = pc(Market.indexChg(i)), fontSize = 12.sp) } } }
            }
        }
        item { SectionTitle("Watchlist") }
        items(Broker.watch.mapNotNull { Market.bySym[it] }) { QuoteRow(it) { open(it) } }
        if (Broker.watch.isEmpty()) item { Empty("Tap the star on a stock to add it here.") }
        item { SectionTitle("Market movers") }
        item { Chips(listOf(Screener.TRENDING, Screener.MOST_BOUGHT, Screener.GAINERS, Screener.LOSERS), scr, { it.title }) { scr = it } }
        items(Market.run(scr).take(5)) { QuoteRow(it) { open(it) } }
        item { SectionTitle("Trending sectors") }
        items(Market.sectors()) { (n, c) -> Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween) { Text(n); Text(sg(c) + "%", color = pc(c)) } }
    }
}

@Composable
fun ExploreTab(open: (Quote) -> Unit, go: (String) -> Unit) {
    var scr by remember { mutableStateOf(Screener.GAINERS) }
    var mfCat by remember { mutableStateOf("Index funds") }
    var sipFund by remember { mutableStateOf<MutualFund?>(null) }
    var find by remember { mutableStateOf("") }
    LazyColumn {
        item { OutlinedTextField(find, { find = it }, placeholder = { Text("Search company or symbol") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp)) }
        if (find.isNotBlank()) items(Market.live.filter { it.s.sym.contains(find.trim(), true) || it.s.name.contains(find.trim(), true) }) { q -> QuoteRow(q) { open(q) } }
        item { SectionTitle("Intraday screeners") }
        item { Chips(Screener.values().toList(), scr, { it.title }) { scr = it } }
        val res = Market.run(scr)
        if (res.isEmpty()) item { Empty("No stocks match right now. This updates live.") }
        items(res) { q -> QuoteRow(q) { open(q) }
            if (scr == Screener.ARBI) Text("   NSE ${fm(q.ltp)}  |  BSE ${fm(q.bse)}", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)) }
        item { SectionTitle("Trending options") }
        items(Market.indices.indices.toList()) { i ->
            val ix = Market.indices[i]; val k = (Market.indexValue(ix) / ix.step).roundToInt() * ix.step
            Row(Modifier.fillMaxWidth().clickable { go("Options") }.padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                Column { Text("${ix.name} $k CE", fontWeight = FontWeight.SemiBold); Text("Weekly expiry", fontSize = 12.sp, color = Color.Gray) }
                Text(fm(Market.prem(i, k, "CE")), fontWeight = FontWeight.SemiBold)
            }
        }
        item { SectionTitle("Mutual funds & SIP") }
        item { Chips(Market.mutualFunds.map { it.category }.distinct(), mfCat, { it }) { mfCat = it } }
        items(Market.mutualFunds.filter { it.category == mfCat }) { f ->
            Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column { Text(f.name, fontWeight = FontWeight.SemiBold); Text("NAV ${fm(Market.nav(f.name))} · 1Y ${fm(f.ret1y)}%", fontSize = 12.sp, color = Up) }
                Button({ sipFund = f }) { Text("SIP") }
            }
        }
        item { SectionTitle("IPO") }
        items(Market.ipoDefs.filter { d -> Broker.ipoApps.none { it.sym == d.sym } }) { d -> Row(Modifier.fillMaxWidth().clickable { go("IPO") }.padding(16.dp, 10.dp), Arrangement.SpaceBetween) { Column { Text(d.name, fontWeight = FontWeight.SemiBold); Text("Price ${d.low}–${d.high} · lot ${d.lot}", fontSize = 12.sp, color = Color.Gray) }; Text("Apply", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold) } }
        item { SectionTitle("Commodities") }
        items(Market.commodities) { (n, p) -> Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween) { Text(n); Text(fm(p)) } }
    }
    sipFund?.let { SipDialog(it) { sipFund = null } }
}

@Composable
fun PortfolioTab(open: (Quote) -> Unit, toExplore: () -> Unit) {
    var f by remember { mutableStateOf("Holdings") }
    var sellQ by remember { mutableStateOf<Quote?>(null) }
    var slSym by remember { mutableStateOf<String?>(null) }
    val st = Broker.stats(); val real = Broker.realisedToday()
    LazyColumn {
        item {
            Panel { Column(Modifier.padding(14.dp)) {
                Text("Current value", color = Color.Gray, fontSize = 13.sp)
                Text(fm(st.cur), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text("${sg(st.pl)} (${pct(st.pl, st.inv)}) total returns", color = pc(st.pl), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) { Text("Invested", fontSize = 12.sp, color = Color.Gray); Text(fm(st.inv), fontWeight = FontWeight.SemiBold) }
                    Column(Modifier.weight(1f)) { Text("1D returns", fontSize = 12.sp, color = Color.Gray); Text(sg(st.day), color = pc(st.day), fontWeight = FontWeight.SemiBold) }
                    Column(Modifier.weight(1f)) { Text("Realised today", fontSize = 12.sp, color = Color.Gray); Text(sg(real), color = pc(real), fontWeight = FontWeight.SemiBold) }
                }
            } }
        }
        if (f == "Holdings" && Broker.holdings.isNotEmpty()) item {
            val palette = listOf(Color(0xFF0F766E), Color(0xFF0EA5A4), Color(0xFFF59E0B), Color(0xFF2563EB), Color(0xFF0D9488), Color(0xFF22C55E), Color(0xFFEF4444))
            val sec = Broker.holdings.entries.groupBy { Market.bySym[it.key]!!.s.sector }.mapValues { e -> e.value.sumOf { it.value.q * Market.bySym[it.key]!!.ltp } }
            val tot = sec.values.sum()
            Panel { Column(Modifier.padding(14.dp)) {
                Text("Allocation by sector", fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(9.dp))) { sec.values.forEachIndexed { i, v -> Box(Modifier.weight(max(0.001f, (v / tot).toFloat())).fillMaxHeight().background(palette[i % 7])) } }
                Spacer(Modifier.height(8.dp))
                sec.entries.forEachIndexed { i, e -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(palette[i % 7])); Text("  ${e.key} ${fm(e.value / tot * 100, 0)}%", fontSize = 12.sp, color = Color.Gray) } }
            } }
        }
        item { Chips(listOf("Holdings", "Positions", "Options"), f, { it }) { f = it } }
        when (f) {
            "Holdings" -> { items(Broker.holdings.entries.toList()) { e -> val q = Market.bySym[e.key]!!; val x = e.value; val inv = x.q * x.avg; val cur = x.q * q.ltp; val d = cur - inv
                Row(Modifier.fillMaxWidth().clickable { open(q) }.padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                    Column { Text(q.s.name, fontWeight = FontWeight.SemiBold); Text("${x.q} shares · Avg ${fm(x.avg)}", fontSize = 12.sp, color = Color.Gray); Text("Invested ${fm(inv)}", fontSize = 12.sp, color = Color.Gray) }
                    Column(horizontalAlignment = Alignment.End) { Text(fm(cur), fontWeight = FontWeight.SemiBold); Text("${sg(d)} (${pct(d, inv)})", color = pc(d), fontSize = 12.sp); Text("LTP ${fm(q.ltp)} ${sg(q.chg)}%", fontSize = 12.sp, color = pc(q.chg)); OutlinedButton({ sellQ = q }) { Text("Sell") } } } }
                if (Broker.holdings.isEmpty()) item { EmptyCta(toExplore) } }
            "Positions" -> { items(Broker.intraday.entries.toList()) { e -> val q = Market.bySym[e.key]!!; val x = e.value; val d = (q.ltp - x.avg) * x.q
                Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                    Column(Modifier.clickable { open(q) }) { Text("${q.s.name}  ${if (x.q > 0) "LONG" else "SHORT"}", fontWeight = FontWeight.SemiBold); Text("${abs(x.q)} qty · Avg ${fm(x.avg)}", fontSize = 12.sp, color = Color.Gray); Text("LTP ${fm(q.ltp)} · Margin ${fm(x.m)}", fontSize = 12.sp, color = Color.Gray); Text(if (x.sl > 0) "Stop-loss ${fm(x.sl)}" else "No stop-loss", fontSize = 12.sp, color = if (x.sl > 0) Dn else Color.Gray) }
                    Column(horizontalAlignment = Alignment.End) { Text(sg(d), color = pc(d), fontWeight = FontWeight.SemiBold); Text(pct(d, x.m) + " on margin", color = pc(d), fontSize = 12.sp)
                        TextButton({ slSym = e.key }) { Text(if (x.sl > 0) "Edit stop-loss" else "Stop-loss") }; OutlinedButton({ Broker.place(q, if (x.q > 0) 'S' else 'B', 'I', abs(x.q)) }) { Text("Exit") } } } }
                if (Broker.intraday.isEmpty()) item { EmptyCta(toExplore) } else item { Button({ Broker.squareOffAll() }, Modifier.fillMaxWidth().padding(16.dp)) { Text("Square off all") } } }
            "Options" -> { items(Broker.options.entries.toList()) { e -> val x = e.value; val pr = Market.prem(x.i, x.k, x.t); val inv = x.avg * x.lot * x.n; val d = pr * x.lot * x.n - inv
                Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                    Column { Text(e.key, fontWeight = FontWeight.SemiBold); Text("${x.n} lot × ${x.lot} · Avg ${fm(x.avg)}", fontSize = 12.sp, color = Color.Gray); Text("LTP ${fm(pr)} · Invested ${fm(inv)}", fontSize = 12.sp, color = Color.Gray) }
                    Column(horizontalAlignment = Alignment.End) { Text(sg(d), color = pc(d), fontWeight = FontWeight.SemiBold); Text(pct(d, inv), color = pc(d), fontSize = 12.sp); OutlinedButton({ Broker.sellOption(e.key) }) { Text("Exit") } } } }
                if (Broker.options.isEmpty()) item { Empty("No option positions. Open Options from Home to buy a call or put.") } }
            else -> { items(Broker.sips.toList()) { x -> val cur = x.units * Market.nav(x.fund); val d = cur - x.inv
                Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                    Column { Text(x.fund, fontWeight = FontWeight.SemiBold); Text("${fm(x.amt, 0)}/month · ${if (x.on) "Active" else "Stopped"}", fontSize = 12.sp, color = Color.Gray); Text("Invested ${fm(x.inv)} · ${fm(x.units, 3)} units", fontSize = 12.sp, color = Color.Gray) }
                    Column(horizontalAlignment = Alignment.End) { Text(fm(cur), fontWeight = FontWeight.SemiBold); Text("${sg(d)} (${pct(d, x.inv)})", color = pc(d), fontSize = 12.sp); OutlinedButton({ Broker.toggleSip(x.fund) }) { Text(if (x.on) "Stop" else "Resume") } } } }
                if (Broker.sips.isEmpty()) item { Empty("No SIPs yet. Start one from Explore → Mutual funds.") } }
        }
    }
    sellQ?.let { OrderTicket(it, false) { sellQ = null } }
    slSym?.let { StopLossDialog(it) { slSym = null } }
}

@Composable fun EmptyCta(toExplore: () -> Unit) = Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Nothing here yet", color = Color.Gray); Button(toExplore, Modifier.padding(top = 8.dp)) { Text("Explore stocks") } }

@Composable
fun StockScreen(q: Quote, back: () -> Unit) {
    var order by remember { mutableStateOf<Char?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text(q.s.name) }, navigationIcon = { IconButton(back) { Icon(Icons.Filled.ArrowBack, null) } },
        actions = { IconButton({ Broker.toggleWatch(q.s.sym) }) { Icon(if (q.s.sym in Broker.watch) Icons.Filled.Star else Icons.Filled.StarBorder, null) } }) },
        bottomBar = { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ order = 'S' }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Dn)) { Text("Sell") }
            Button({ order = 'B' }, Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Up)) { Text("Buy") } } }) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            item { Column(Modifier.padding(16.dp)) {
                Text(fm(q.ltp), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text(sg(q.chg) + "%", color = pc(q.chg)); Text("NSE ${fm(q.ltp)}  ·  BSE ${fm(q.bse)}", fontSize = 12.sp, color = Color.Gray)
                Text(if (q.live) (if (Market.isOpen()) "Live price · paper trading" else "Market closed · last traded price") else "Simulated price", fontSize = 11.sp, color = if (q.live) Up else Color.Gray) } }
            item { StockChart(q.candles.toList(), q.chg >= 0, q.daily) }
            item { PredictionPanel(q) }
            item { SignalsPanel(q) }
            item { Panel {
                KV("Open / High / Low", "${fm(q.open)} / ${fm(q.high)} / ${fm(q.low)}"); KV("Prev close", fm(q.prevClose))
                KV("RSI (14)", fm(Market.rsi(q.candles.map { it.c }), 1)); KV("Buyers", "${q.buyPct}%")
            } }
        }
    }
    order?.let { OrderTicket(q, it == 'B') { order = null } }
}

@Composable
fun IndexScreen(i: Int, open: (Quote) -> Unit, goOptions: () -> Unit, back: () -> Unit) {
    val ix = Market.indices[i]; val v = Market.indexValue(ix); val chg = Market.indexChg(ix)
    Scaffold(topBar = { TopAppBar(title = { Text(ix.name) }, navigationIcon = { IconButton(back) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            item { Column(Modifier.padding(16.dp)) { Text(fm(v), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold); Text("${sg(v - Market.indexPrev(ix))}  (${sg(chg)}%)", color = pc(chg)) } }
            item { StockChart(Market.indexCandles(ix), chg >= 0, ix.q.daily) }
            item { PredictionPanel(ix.q) }
            item { SignalsPanel(ix.q) }
            item { Panel { KV("Previous close", fm(Market.indexPrev(ix))); KV("Stocks in index", "${ix.members.size}"); KV("Option lot size", "${ix.lot}") } }
            item { Button(goOptions, Modifier.fillMaxWidth().padding(16.dp, 4.dp)) { Text("Trade ${ix.name} options") } }
            item { SectionTitle("Stocks in ${ix.name}") }
            items(ix.members.mapNotNull { Market.bySym[it] }.sortedByDescending { it.chg }) { QuoteRow(it) { open(it) } }
        }
    }
}

@Composable
fun SipDialog(f: MutualFund, done: () -> Unit) {
    var amt by remember { mutableStateOf("500") }; var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = done, title = { Text("Start SIP · ${f.name}") },
        text = { Column {
            Text("NAV ${fm(Market.nav(f.name))}", color = Color.Gray)
            OutlinedTextField(amt, { amt = it.filter(Char::isDigit) }, label = { Text("Monthly amount (coins, min 100)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Text("The first instalment is debited today, then monthly on the same date.", fontSize = 12.sp, color = Color.Gray); err?.let { Text(it, color = Dn) } } },
        confirmButton = { Button({ val e = Broker.startSip(f, (amt.toDoubleOrNull() ?: 0.0)); if (e == null) done() else err = e }) { Text("Start SIP") } },
        dismissButton = { TextButton(done) { Text("Cancel") } })
}

private data class OptSel(val k: Int, val t: String)

@Composable
fun OptionsPage() {
    var ou by remember { mutableIntStateOf(0) }; var buy by remember { mutableStateOf<OptSel?>(null) }
    val ix = Market.indices[ou]; val sp = Market.indexValue(ix); val atm = (sp / ix.step).roundToInt() * ix.step
    LazyColumn {
        item { Chips(Market.indices.indices.toList(), ou, { Market.indices[it].name }) { ou = it } }
        item { Panel { Column(Modifier.padding(14.dp)) { Text("Spot · Weekly expiry ${Market.expiryLabel()} · lot ${ix.lot}", fontSize = 12.sp, color = Color.Gray); Text(fm(sp), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) } } }
        item { Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween) { Text("Call (CE)", color = Color.Gray); Text("Strike", color = Color.Gray); Text("Put (PE)", color = Color.Gray) } }
        items((-4..4).toList()) { i -> val k = atm + i * ix.step
            Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                OutlinedButton({ buy = OptSel(k, "CE") }) { Text(fm(Market.prem(ou, k, "CE"))) }
                Text("$k", fontWeight = if (i == 0) FontWeight.ExtraBold else FontWeight.Medium, color = if (i == 0) Color(0xFF0F766E) else Color.Unspecified)
                OutlinedButton({ buy = OptSel(k, "PE") }) { Text(fm(Market.prem(ou, k, "PE"))) }
            } }
        item { Empty("Tap a premium to buy. Option buying only; premiums use a simple pricing model.") }
    }
    buy?.let { b ->
        var lots by remember { mutableStateOf("1") }; var err by remember { mutableStateOf<String?>(null) }
        val n = lots.toIntOrNull() ?: 0; val pr = Market.prem(ou, b.k, b.t); val v = pr * ix.lot * n
        AlertDialog(onDismissRequest = { buy = null }, title = { Text("Buy ${ix.name} ${b.k} ${b.t}") },
            text = { Column {
                Text("Premium ${fm(pr)} · lot size ${ix.lot}", color = Color.Gray)
                val g = Market.greeks(ou, b.k, b.t); Text("Delta ${fm(g.delta)} · Theta/day ${fm(g.theta)} · IV ${fm(Market.iv() * 100, 1)}%", fontSize = 12.sp, color = Color.Gray)
                OutlinedTextField(lots, { lots = it.filter(Char::isDigit) }, label = { Text("Lots") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text("Cost ${fm(v)} + charges ${fm(Charges.calc(v, 'B', 'O').total)}"); err?.let { Text(it, color = Dn) } } },
            confirmButton = { Button({ val e = Broker.buyOption(ou, b.k, b.t, n); if (e == null) buy = null else err = e }) { Text("Confirm") } },
            dismissButton = { TextButton({ buy = null }) { Text("Cancel") } })
    }
}

@Composable
fun SipPage() {
    var mfCat by remember { mutableStateOf("Index funds") }; var sipFund by remember { mutableStateOf<MutualFund?>(null) }
    val inv = Broker.sips.sumOf { it.inv }; val cur = Broker.sips.sumOf { it.units * Market.nav(it.fund) }
    LazyColumn {
        item { Panel { Column(Modifier.padding(14.dp)) {
            Text("SIP investments", color = Color.Gray, fontSize = 13.sp)
            Text(fm(cur), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("${sg(cur - inv)} (${pct(cur - inv, inv)}) returns", color = pc(cur - inv), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { Text("Invested", fontSize = 12.sp, color = Color.Gray); Text(fm(inv), fontWeight = FontWeight.SemiBold) }
                Column(Modifier.weight(1f)) { Text("Active SIPs", fontSize = 12.sp, color = Color.Gray); Text("${Broker.sips.count { it.on }}", fontWeight = FontWeight.SemiBold) }
            }
        } } }
        item { SectionTitle("My SIPs") }
        if (Broker.sips.isEmpty()) item { Empty("You haven't started a SIP yet. Pick a fund below.") }
        items(Broker.sips.toList()) { x ->
            val value = x.units * Market.nav(x.fund); val d = value - x.inv
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(x.fund, fontWeight = FontWeight.SemiBold)
                    Text("${fm(x.amt, 0)}/month · " + (if (x.on) "Next auto-debit ${dday(x.next)}" else "Stopped"), fontSize = 12.sp, color = Color.Gray)
                    Text("Invested ${fm(x.inv)} · ${fm(x.units, 3)} units", fontSize = 12.sp, color = Color.Gray)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(fm(value), fontWeight = FontWeight.SemiBold); Text("${sg(d)} (${pct(d, x.inv)})", color = pc(d), fontSize = 12.sp)
                    OutlinedButton({ Broker.toggleSip(x.fund) }) { Text(if (x.on) "Stop" else "Resume") }
                }
            }
        }
        item { SectionTitle("Start a SIP") }
        item { Chips(Market.mutualFunds.map { it.category }.distinct(), mfCat, { it }) { mfCat = it } }
        items(Market.mutualFunds.filter { it.category == mfCat }) { f ->
            Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column { Text(f.name, fontWeight = FontWeight.SemiBold); Text("NAV ${fm(Market.nav(f.name))} · 1Y ${fm(f.ret1y)}%", fontSize = 12.sp, color = Up) }
                Button({ sipFund = f }) { Text("Start SIP") } } }
        item { Empty("A SIP is debited automatically from your coins every month while the app is open on that day or the next time you open it.") }
    }
    sipFund?.let { SipDialog(it) { sipFund = null } }
}
