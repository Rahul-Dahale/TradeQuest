@file:OptIn(ExperimentalMaterial3Api::class)
package com.tradequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.*
import kotlinx.coroutines.launch

private class Item(val title: String, val sub: String, val icon: ImageVector)
private val REPORTS = listOf(
    Item("Ledger", "Every coin credit and debit", Icons.Filled.MenuBook), Item("Transactions", "All executed orders", Icons.Filled.Receipt),
    Item("Profit & Loss", "Realised P&L by scrip", Icons.Filled.TrendingUp), Item("Tax", "Estimated tax summary", Icons.Filled.Percent),
    Item("Tax loss harvesting", "Book losses to offset gains", Icons.Filled.Percent), Item("Dividend reports", "Dividends received", Icons.Filled.AccountBalanceWallet),
    Item("Bill", "Charges and taxes paid", Icons.Filled.Description), Item("Contracts", "Daily contract notes", Icons.Filled.Description),
    Item("Margin report", "Margin used and available", Icons.Filled.Security), Item("Retention report", "Positions held overnight", Icons.Filled.CalendarMonth),
    Item("Interest charged", "Delay and MTF interest", Icons.Filled.Percent))
private val ACTIONS = listOf(
    Item("Corporate actions", "Dividends, splits, bonus", Icons.Filled.CalendarMonth), Item("Margin pledge", "Pledge holdings for margin", Icons.Filled.Link),
    Item("MTF authorisation", "Margin trading facility", Icons.Filled.Security), Item("Post-trade authorisation", "Authorise delivery sells", Icons.Filled.Lock),
    Item("Revoke authorised scripts", "Withdraw stock authorisation", Icons.Filled.SwapHoriz), Item("Fraudulent transactions", "Report a suspicious trade", Icons.Filled.Warning),
    Item("MTF: convert to delivery", "Move MTF to your holdings", Icons.Filled.SwapHoriz))
private val MORE = listOf(
    Item("Funds & Store", "Coin balance, free coins", Icons.Filled.AccountBalanceWallet), Item("Learn", "Chart patterns, options tutorial", Icons.Filled.School),
    
    Item("Rewards & referrals", "Invite friends, earn coins", Icons.Filled.CardGiftcard), Item("Trading segments", "Equity, F&O, commodity, MF", Icons.Filled.ShowChart),
    Item("Open new account", "Add another practice account", Icons.Filled.Badge), Item("App settings", "Appearance, PIN, password", Icons.Filled.Settings), Item("About app", "Version, creator, source code", Icons.Filled.Info))

@Composable
fun AccountTab(go: (String) -> Unit, onLogout: () -> Unit) = LazyColumnCompat {
    Card(Modifier.fillMaxWidth().padding(16.dp, 8.dp).clickable { go("Profile") }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF0F766E)), Alignment.Center) {
                Text(Broker.name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp) }
            Column(Modifier.weight(1f)) { Text(Broker.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold); Text("@${Broker.username} · ${Broker.cid}", fontSize = 12.sp, color = Color.Gray); Text(Broker.email, fontSize = 12.sp, color = Color.Gray) }
            Icon(Icons.Filled.ChevronRight, null, tint = Color.Gray)
        }
    }
    Row(Modifier.fillMaxWidth().padding(8.dp, 0.dp)) {
        Tile(Icons.Filled.AccountBalanceWallet, "Funds", Color(0xFF2563EB), Modifier.weight(1f)) { go("Funds & Store") }
        Tile(Icons.Filled.ShoppingBag, "Store", Color(0xFFF59E0B), Modifier.weight(1f)) { go("Funds & Store") }
        Tile(Icons.Filled.CardGiftcard, "Rewards", Color(0xFF0EA5A4), Modifier.weight(1f)) { go("Rewards & referrals") }
        Tile(Icons.Filled.Settings, "Settings", Color(0xFF0D9488), Modifier.weight(1f)) { go("App settings") }
    }
    SectionTitle("Account")
    Panel { MenuRow(Icons.Filled.Person, Color(0xFF2563EB), "Profile", "Personal details, bank, segments") { go("Profile") } }
    SectionTitle("Reports"); Panel { REPORTS.forEach { MenuRow(it.icon, Color(0xFF0F766E), it.title, it.sub) { go(it.title) } } }
    SectionTitle("Actions"); Panel { ACTIONS.forEach { MenuRow(it.icon, Color(0xFF0EA5A4), it.title, it.sub) { go(it.title) } } }
    SectionTitle("More"); Panel { MORE.forEach { MenuRow(it.icon, Color(0xFFF59E0B), it.title, it.sub) { go(it.title) } } }
    LogoutButton(onLogout)
    Spacer(Modifier.height(24.dp))
}

/** A simple scrolling column so the account page can mix any composables. */
@Composable private fun LazyColumnCompat(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.verticalScroll(rememberScrollState()), content = content)

@Composable
fun ReportScreen(title: String, onLogout: () -> Unit, back: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(back) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().let { if (title == "Options" || title == "SIP" || title == "IPO" || title == "Notifications") it else it.verticalScroll(rememberScrollState()) }) {
            when (title) {
                "Options" -> OptionsPage()
                "Learn" -> LearnPage()
                "IPO" -> IpoPage()
                "Notifications" -> NotificationsPage()
                "SIP" -> SipPage()
                "Funds & Store" -> FundsPage()
                "Profile" -> ProfileBody(onLogout)
                "Ledger" -> { var bal = 0.0
                    Panel { Broker.ledger.forEach { e -> bal += e.cr - e.dr
                        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) { Text(e.d); Text(dstr(e.t), fontSize = 12.sp, color = Color.Gray) }
                            Column(horizontalAlignment = Alignment.End) { Text(if (e.dr > 0) "-${fm(e.dr)}" else "+${fm(e.cr)}", color = if (e.dr > 0) Dn else Up, fontWeight = FontWeight.SemiBold); Text("Bal ${fm(bal)}", fontSize = 12.sp, color = Color.Gray) } } } } }
                "Transactions" -> Panel { if (Broker.executed.isEmpty()) Empty("No transactions yet.") else Broker.executed.forEach { OrderRow(it) } }
                "Profit & Loss" -> { val total = Broker.executed.sumOf { it.pnl }
                    Panel { KV("Realised P&L", sg(total), pc(total)); KV("Charges paid", fm(Broker.executed.sumOf { it.charges })) }
                    SectionTitle("By scrip"); Panel { val g = Broker.executed.groupBy { it.sym }
                        if (g.isEmpty()) Empty("No trades yet.") else g.forEach { (k, l) -> val p = l.sumOf { it.pnl }; KV("$k · ${l.size} trades", sg(p), pc(p)) } } }
                "Tax" -> { val id = Broker.executed.filter { it.type != 'D' }.sumOf { it.pnl }; val dl = Broker.executed.filter { it.type == 'D' }.sumOf { it.pnl }
                    Panel { KV("Intraday & F&O (business income)", sg(id), pc(id)); KV("Delivery gains (short-term)", sg(dl), pc(dl))
                        KV("Est. STCG tax @ 20%", fm(max0(dl) * .2)); KV("Est. tax on business income @ 30% slab", fm(max0(id) * .3)) }
                    Empty("These figures are estimates.") }
                "Tax loss harvesting" -> Panel { val r = Broker.holdings.filter { Market.bySym[it.key]!!.ltp < it.value.avg }
                    if (r.isEmpty()) Empty("No holdings are in loss right now.") else r.forEach { (k, x) -> val l = (x.avg - Market.bySym[k]!!.ltp) * x.q
                        KV(Market.bySym[k]!!.s.name, "-${fm(l)} · saves ~${fm(l * .2)}", Dn) } }
                "Dividend reports" -> { Panel { Empty("No dividends received yet.") }; Empty("Dividends are credited when a stock you hold goes ex-date. See Corporate actions.") }
                "Bill" -> { val b = Broker.executed.sumOf { it.b }; val s = Broker.executed.sumOf { it.st }; val e = Broker.executed.sumOf { it.e }
                    Panel { KV("Brokerage", fm(b)); KV("STT & stamp duty", fm(s)); KV("Exchange fee & GST", fm(e)); KV("Total", fm(b + s + e)) } }
                "Contracts" -> Panel { val d = Broker.executed.groupBy { dday(it.time) }
                    if (d.isEmpty()) Empty("No contract notes yet.") else d.entries.forEachIndexed { i, (day, l) -> KV("CN-${day.replace(" ", "")}-${i + 1}", "${l.size} trades · ${fm(l.sumOf { it.price * it.qty })}") } }
                "Margin report" -> { val m = Broker.margin()
                    Panel { KV("Available coins", fm(Broker.coins)); KV("Margin used (intraday)", fm(m)); KV("Intraday leverage", "${Broker.LEVERAGE}x"); KV("Exposure", fm(m * Broker.LEVERAGE))
                        KV("Pledged margin", fm(Broker.holdings.filter { Broker.flag("pl:${it.key}") }.entries.sumOf { it.value.q * Market.bySym[it.key]!!.ltp * .8 })) } }
                "Retention report" -> { Panel { if (Broker.holdings.isEmpty()) Empty("Nothing retained overnight.") else Broker.holdings.forEach { (k, x) -> KV(Market.bySym[k]!!.s.name, "${x.q} · ${fm(x.q * Market.bySym[k]!!.ltp)}") } }
                    Empty("Intraday positions are squared off at day end and are not retained.") }
                "Interest charged" -> { Panel { Empty("No interest charged.") }; Empty("Interest applies to MTF positions and negative balances.") }
                "Corporate actions" -> Panel { listOf(Triple("RLNT", "Dividend 2.50 / share", "18 Dec"), Triple("TCSY", "Bonus 1:1", "22 Dec"), Triple("SNPH", "Stock split 10→5", "27 Dec"), Triple("MRVA", "Dividend 4.00 / share", "02 Jan")).forEach { (s, a, d) ->
                    KV("${Market.bySym[s]!!.s.name} · $a", "Ex $d" + if (Broker.holdings.containsKey(s)) " · You hold" else "") } }
                "Margin pledge" -> { Panel { if (Broker.holdings.isEmpty()) Empty("Buy shares in Delivery to pledge them.") else Broker.holdings.forEach { (k, x) ->
                    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column { Text(Market.bySym[k]!!.s.name); Text("Margin ${fm(x.q * Market.bySym[k]!!.ltp * .8)}", fontSize = 12.sp, color = Color.Gray) }
                        Switch(Broker.flag("pl:$k"), { Broker.setFlag("pl:$k", it) }) } } }
                    Empty("Pledged shares give 80% of their value as extra margin (20% haircut).") }
                "MTF authorisation" -> { SwitchRow("Enable MTF", "Buy more than your coins using funded margin", "au:mtf"); Empty("Turn this on to allow margin trading facility on your account.") }
                "Post-trade authorisation" -> SwitchRow("Authorise sells automatically", "Skip per-sell authorisation (eDIS)", "au:post", true)
                "Revoke authorised scripts" -> Panel { if (Broker.holdings.isEmpty()) Empty("No holdings to manage.") else Broker.holdings.keys.forEach { k ->
                    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column { Text(Market.bySym[k]!!.s.name); Text(if (Broker.flag("rev:$k")) "Authorisation revoked" else "Authorised for sell", fontSize = 12.sp, color = Color.Gray) }
                        OutlinedButton({ Broker.setFlag("rev:$k", !Broker.flag("rev:$k")) }) { Text(if (Broker.flag("rev:$k")) "Re-authorise" else "Revoke") } } } }
                "Fraudulent transactions" -> FraudBody()
                "MTF: convert to delivery" -> Panel { Empty("No open MTF positions. When MTF is available, positions can be converted to delivery here.") }
                "Rewards & referrals" -> ReferralBody()
                "Trading segments" -> Panel { listOf("Equity" to true, "F&O" to true, "Commodity" to false, "Mutual funds" to true).forEach { (n, d) ->
                    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(n); Switch(Broker.flag("seg:$n", d), { Broker.setFlag("seg:$n", it) }) } } }
                "Open new account" -> NewAccountBody()
                "App settings" -> SettingsBody()
                "About app" -> AboutBody()
                else -> Empty("Coming soon.")
            }
        }
    }
}

private fun max0(d: Double) = if (d > 0) d else 0.0

@Composable private fun SwitchRow(t: String, sub: String, key: String, def: Boolean = false) = Panel {
    Row(Modifier.fillMaxWidth().padding(16.dp, 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(t); Text(sub, fontSize = 12.sp, color = Color.Gray) }; Switch(Broker.flag(key, def), { Broker.setFlag(key, it) }) } }

@Composable private fun ProfileBody(onLogout: () -> Unit) {
    var edit by remember { mutableStateOf(false) }
    var pay by remember { mutableStateOf<Int?>(null) }
    Panel { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(Broker.name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold); Text("Client ID ${Broker.cid}", fontSize = 12.sp, color = Color.Gray) }
        OutlinedButton({ edit = true }) { Text("Edit") } } }
    PaySection { pay = it }
    SectionTitle("Personal"); Panel { KV("Name", Broker.name); KV("Username", "@${Broker.username}"); KV("Email", Broker.email.ifEmpty { "—" }) }
    SectionTitle("Account"); Panel { KV("Client ID", Broker.cid); KV("DP ID", Broker.dp); KV("Opened", dday(Broker.opened)) }
    SectionTitle("Bank"); Panel { KV("Bank", Broker.bank.ifEmpty { "Not added" }); KV("Account no.", if (Broker.acc.length >= 4) "•••• " + Broker.acc.takeLast(4) else "Not added") }
    SectionTitle("Segments"); Panel { listOf("Equity" to true, "F&O" to true, "Commodity" to false, "Mutual funds" to true).forEach { (n, d) -> KV(n, if (Broker.flag("seg:$n", d)) "Active" else "Inactive") } }
    SectionTitle("Activity"); Panel { KV("Orders placed", "${Broker.executed.size}"); KV("Active SIPs", "${Broker.sips.count { it.on }}"); KV("Coins available", fm(Broker.coins)) }
    LogoutButton(onLogout)
    DeleteAccountButton(onLogout)
    Spacer(Modifier.height(24.dp))
    pay?.let { PayFlowDialog(it == 1) { pay = null } }
    if (edit) {
        var n by remember { mutableStateOf(Broker.name) }; var b by remember { mutableStateOf(Broker.bank) }; var a by remember { mutableStateOf(Broker.acc) }
        AlertDialog(onDismissRequest = { edit = false }, title = { Text("Edit profile") },
            text = { Column { OutlinedTextField(n, { n = it.take(30) }, label = { Text("Name") }, singleLine = true); OutlinedTextField(b, { b = it.take(30) }, label = { Text("Bank name") }, singleLine = true)
                OutlinedTextField(a, { a = it.filter(Char::isDigit).take(18) }, label = { Text("Account number") }, singleLine = true) } },
            confirmButton = { Button({ if (n.trim().length >= 2) { Broker.name = n.trim(); Broker.bank = b.trim(); Broker.acc = a.trim(); Broker.save(); Cloud.updateName(Broker.name); edit = false } }) { Text("Save") } },
            dismissButton = { TextButton({ edit = false }) { Text("Cancel") } })
    }
}

@Composable private fun FraudBody() {
    var pick by remember { mutableIntStateOf(0) }; var desc by remember { mutableStateOf("") }; var done by remember { mutableStateOf<String?>(null) }
    val list = Broker.executed.take(10)
    Panel { if (list.isEmpty()) Empty("No transactions to report.") else list.forEachIndexed { i, o ->
        Row(Modifier.fillMaxWidth().clickable { pick = i }.padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(pick == i, { pick = i }); Text("${if (o.side == 'B') "Buy" else "Sell"} ${o.sym} · ${dstr(o.time)}") } } }
    OutlinedTextField(desc, { desc = it }, label = { Text("What happened?") }, modifier = Modifier.fillMaxWidth().padding(16.dp, 0.dp), minLines = 3)
    Button({ done = if (list.isEmpty() || desc.isBlank()) "Select a transaction and describe the issue" else "Report submitted. Reference FR-${1000 + pick}" },
        Modifier.fillMaxWidth().padding(16.dp)) { Text("Submit report") }
    done?.let { Text(it, Modifier.padding(16.dp, 0.dp)) }
}

@Composable private fun NewAccountBody() {
    var ask by remember { mutableStateOf<String?>(null) }
    Panel { listOf("Additional demat account" to "A second practice account", "Commodity (MCX) account" to "Trade gold, silver and crude", "Minor account" to "Practice account for a child").forEach { (n, s) ->
        Row(Modifier.fillMaxWidth().clickable(enabled = !Broker.flag("acc:$n")) { ask = n }.padding(14.dp, 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Text(n, fontWeight = FontWeight.Medium); Text(s, fontSize = 12.sp, color = Color.Gray) }
            Text(if (Broker.flag("acc:$n")) "Active" else "Open", color = if (Broker.flag("acc:$n")) Up else Color(0xFF0F766E), fontWeight = FontWeight.SemiBold) } } }
    ask?.let { n -> AlertDialog(onDismissRequest = { ask = null }, title = { Text("Open $n?") }, text = { Text("Your new account will be active right away.") },
        confirmButton = { Button({ Broker.setFlag("acc:$n", true); if (n.startsWith("Commodity")) Broker.setFlag("seg:Commodity", true); ask = null }) { Text("Open account") } },
        dismissButton = { TextButton({ ask = null }) { Text("Cancel") } }) }
}

private class Slide(val icon: ImageVector, val color: Color, val title: String, val text: String)
private val SLIDES = listOf(
    Slide(Icons.Filled.AccountBalanceWallet, Color(0xFF0F766E), "Welcome, {n}!", "You start with 1,000,000 practice coins. Buy and sell stocks, try options and SIPs, and learn how trading works."),
    Slide(Icons.Filled.ShowChart, Color(0xFF0EA5A4), "Pick a stock", "Tap any stock to see its live chart. Touch the chart to read exact prices, then tap Buy or Sell."),
    Slide(Icons.Filled.SwapHoriz, Color(0xFFF59E0B), "Delivery vs Intraday", "Delivery keeps shares for days. Intraday gives 5x leverage and closes at day end. Charges are shown before you confirm."),
    Slide(Icons.Filled.Bolt, Color(0xFF2563EB), "Find ideas fast", "Explore has screeners, an options chain and SIPs. Tap the star on a stock to add it to your watchlist."),
    Slide(Icons.Filled.ShoppingBag, Color(0xFF0D9488), "Need more coins?", "Tap the coin button at the top any time to earn free coins."))

@Composable
fun TourDialog() {
    var i by remember { mutableIntStateOf(0) }; val s = SLIDES[i]; val last = i == SLIDES.lastIndex
    AlertDialog(onDismissRequest = {},
        icon = { IconBox(s.icon, s.color, 56) },
        title = { Text(s.title.replace("{n}", Broker.name.split(" ").firstOrNull() ?: "")) },
        text = { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.text); Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { SLIDES.indices.forEach { Box(Modifier.size(if (it == i) 20.dp else 7.dp, 7.dp).clip(RoundedCornerShape(9.dp)).background(if (it == i) Color(0xFF0F766E) else Color.LightGray)) } } } },
        confirmButton = { Button({ if (last) Broker.setFlag("tour", true) else i++ }) { Text(if (last) "Start trading" else "Next") } },
        dismissButton = { TextButton({ Broker.setFlag("tour", true) }) { Text("Skip") } })
}

@Composable
fun LogoutButton(onLogout: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    OutlinedButton({ ask = true }, Modifier.fillMaxWidth().padding(16.dp, 8.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Dn)) {
        Icon(Icons.Filled.ExitToApp, null); Spacer(Modifier.width(8.dp)); Text("Log out") }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("Log out?") }, text = { Text("You can log back in any time with your email and password.") },
        confirmButton = { Button({ ask = false; onLogout() }) { Text("Log out") } }, dismissButton = { TextButton({ ask = false }) { Text("Cancel") } })
}

@Composable
private fun SettingsBody() {
    var pinDlg by remember { mutableStateOf(false) }
    SectionTitle("Appearance")
    Chips(listOf("auto", "light", "dark"), Prefs.theme, { when (it) { "auto" -> "Auto"; "light" -> "Light"; else -> "Dark" } }) { Prefs.chooseTheme(it) }
    SectionTitle("Security")
    var bio by remember { mutableStateOf(Lock.bio) }
    Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween, androidx.compose.ui.Alignment.CenterVertically) {
        Text("Unlock with fingerprint"); Switch(bio, { bio = it; Lock.bio = it })
    }
    Panel { MenuRow(Icons.Filled.Lock, Color(0xFF0F766E), "Change PIN", "Unlock code for this phone") { pinDlg = true } }
    SectionTitle("Change password"); PasswordForm()
    SectionTitle("General")
    Panel { MenuRow(Icons.Filled.Star, Color(0xFFF59E0B), "Replay tutorial", "Walk through the app again") { Broker.setFlag("tour", false) } }
    if (pinDlg) ChangePinDialog { pinDlg = false }
}

@Composable
private fun ChangePinDialog(done: () -> Unit) {
    var old by remember { mutableStateOf("") }; var new by remember { mutableStateOf("") }; var msg by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = done, title = { Text("Change PIN") },
        text = { Column {
            PasswordField(old, { old = it.filter(Char::isDigit).take(4) }, "Current PIN", keyboard = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
            PasswordField(new, { new = it.filter(Char::isDigit).take(4) }, "New 4-digit PIN", keyboard = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
            msg?.let { Text(it, color = Dn) } } },
        confirmButton = { Button({ if (!Lock.check(old)) msg = "Current PIN is wrong" else if (new.length != 4) msg = "New PIN must be 4 digits" else { Lock.set(new); done() } }) { Text("Update") } },
        dismissButton = { TextButton(done) { Text("Cancel") } })
}

@Composable
private fun AboutBody() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0" }
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.tradequest.R.drawable.logo), null, Modifier.size(88.dp).clip(RoundedCornerShape(20.dp)))
        Spacer(Modifier.height(10.dp)); Text("TradeQuest", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Text("Version $ver", color = Color.Gray)
    }
    Panel { KV("App", "TradeQuest"); KV("Version", ver); KV("Created by", "Rahul Dahale"); KV("Platform", "Android") }
    Text("TradeQuest is a trading practice app. Learn how stocks, options and SIP investing work with live-style charts, realistic charges, a full portfolio and reports.",
        Modifier.padding(16.dp, 4.dp), color = Color.Gray)
    Panel { MenuRow(Icons.Filled.Link, Color(0xFF0F766E), "Source code on GitHub", "github.com/Rahul-Dahale/TradeQuest") { uri.openUri("https://github.com/Rahul-Dahale/TradeQuest") } }
}

@Composable
fun DeleteAccountButton(onDeleted: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    TextButton({ ask = true }, Modifier.fillMaxWidth().padding(16.dp, 0.dp)) { Icon(Icons.Filled.Delete, null, tint = Dn); Spacer(Modifier.width(8.dp)); Text("Delete account", color = Dn) }
    if (ask) {
        var pw by remember { mutableStateOf("") }; var err by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        AlertDialog(onDismissRequest = { if (!busy) ask = false }, title = { Text("Delete your account?") },
            text = { Column {
                Text("This permanently deletes your account, coins, holdings and history. It cannot be undone. Enter your password to confirm.")
                Spacer(Modifier.height(8.dp))
                PasswordField(pw, { pw = it }, "Password")
                err?.let { Text(it, color = Dn) } } },
            confirmButton = { Button(enabled = !busy && pw.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = Dn), onClick = {
                busy = true; scope.launch { val e = Cloud.deleteAccount(pw); busy = false; if (e == null) { ask = false; onDeleted() } else err = e } }) { Text(if (busy) "Deleting…" else "Delete forever") } },
            dismissButton = { TextButton({ ask = false }, enabled = !busy) { Text("Cancel") } })
    }
}

@Composable
private fun ReferralBody() {
    val bonus = Broker.REFERRAL_BONUS.toDouble(); val earned = Broker.referrals.count { it.claimed } * bonus
    Hero("You and your friend each get", "${fm(bonus, 0)} coins", listOf("Your code" to "@${Broker.username}", "Friends joined" to "${Broker.referrals.size}", "Coins earned" to fm(earned, 0)))
    Broker.refError?.let { Text(it, color = Dn, fontSize = 13.sp, modifier = Modifier.padding(16.dp, 4.dp)) }
    SectionTitle("Your referrals")
    Panel {
        if (Broker.referrals.isEmpty()) Empty("No one has joined with your code yet. Share your username @${Broker.username} and ask friends to enter it when they sign up.")
        else Broker.referrals.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column { Text(r.name, fontWeight = FontWeight.SemiBold); Text(dday(r.t), fontSize = 12.sp, color = Color.Gray) }
                Text(if (r.claimed) "+${fm(bonus, 0)} coins" else "Crediting…", color = if (r.claimed) Up else Color.Gray, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (Broker.refBy.isNotEmpty()) { SectionTitle("You joined with"); Panel { KV("Friend's code", "@${Broker.refBy}"); KV("Bonus received", "${fm(bonus, 0)} coins") } }
}
