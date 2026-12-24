package com.tradequest.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import java.util.Locale
import kotlin.random.Random

fun money(d: Double, dp: Int = 2): String = String.format(Locale.US, "%,.${dp}f", d)

data class Pos(var q: Int, var avg: Double, var m: Double = 0.0, var sl: Double = 0.0)
data class Order(val time: Long, val sym: String, val side: Char, val type: Char, val qty: Int, val price: Double, val charges: Double, val pnl: Double,
                 val b: Double = 0.0, val st: Double = 0.0, val e: Double = 0.0,
                 val status: String = "EXECUTED", val exch: String = "NSE", val kind: String = "MARKET", val validity: String = "DAY")
data class OptPos(val i: Int, val k: Int, val t: String, val n: Int, val avg: Double, val lot: Int)
data class Sip(val fund: String, val amt: Double, val units: Double, val inv: Double, val on: Boolean, val t: Long, val next: Long = 0L)
data class Note(val id: Long, val t: Long, val type: String, val title: String, val body: String, val read: Boolean)
data class Pending(val id: Long, val sym: String, val side: Char, val type: Char, val qty: Int, val limit: Double, val t: Long,
                   val validity: String = "DAY", val exch: String = "NSE", val disclosed: Int = 0, val sl: Double = 0.0)
class OrderReq(val q: Quote, val side: Char, val type: Char, val qty: Int, val kind: String, val limit: Double,
               val validity: String, val exch: String, val disclosed: Int, val sl: Double)
data class IpoApp(val sym: String, val lots: Int, val price: Double, val amount: Double, val t: Long, val allotAt: Long, val status: String)
data class RefInfo(val name: String, val t: Long, val claimed: Boolean)
class Reward(val id: String, val coins: Int, val waitMs: Long)
data class Incoming(val amount: Int, val title: String, val sub: String)
data class Led(val t: Long, val d: String, val dr: Double, val cr: Double)
data class PStats(val inv: Double, val cur: Double, val day: Double) { val pl get() = cur - inv }
class Fees(val brk: Double, val stt: Double, val ex: Double, val gst: Double, val stamp: Double) { val total get() = brk + stt + ex + gst + stamp }

object Charges {
    /** Modelled on typical Indian broker fees, applied to virtual coins. type: D(elivery), I(ntraday), O(ptions). */
    fun calc(v: Double, side: Char, type: Char): Fees {
        val i = type != 'D'
        val brk = if (i) min(v * .0003, 20.0) else max(min(v * .001, 20.0), .1)
        val stt = if (i) (if (side == 'S') v * .00025 else 0.0) else v * .001
        val ex = v * .0000345
        return Fees(brk, stt, ex, .18 * (brk + ex), if (side == 'B') v * (if (i) .00003 else .00015) else 0.0)
    }
}

object Broker {
    const val LEVERAGE = 5
    const val IPO_ALLOT_MS = 120_000L   // allotment result comes 2 minutes after applying
    val REWARDS = listOf(Reward("r1", 1000, 4 * 3600_000L), Reward("r2", 5000, 12 * 3600_000L), Reward("r3", 10000, 24 * 3600_000L))
    const val START_COINS = 1_000_000.0   // virtual paper-trading capital (real prices need real-sized money)
    const val REFERRAL_BONUS = 5000     // coins for BOTH people when a referral code is used
    private lateinit var sp: SharedPreferences
    var coins by mutableDoubleStateOf(START_COINS)
    val holdings = mutableStateMapOf<String, Pos>()
    val intraday = mutableStateMapOf<String, Pos>()
    val options = mutableStateMapOf<String, OptPos>()
    val sips = mutableStateListOf<Sip>()
    val orders = mutableStateListOf<Order>()
    val ledger = mutableStateListOf<Led>()
    val watch = mutableStateListOf("RLNT", "TCSY", "HFBK")
    val flags = mutableStateMapOf<String, Boolean>()
    val notes = mutableStateListOf<Note>()
    val pending = mutableStateListOf<Pending>()
    val ipoApps = mutableStateListOf<IpoApp>()
    val referrals = mutableStateListOf<RefInfo>()
    val claims = mutableStateMapOf<String, Long>()
    var refError by mutableStateOf<String?>(null)
    val unreadCount get() = notes.count { !it.read }
    var username by mutableStateOf(""); var name by mutableStateOf(""); var refBy by mutableStateOf(""); var email by mutableStateOf("")
    var bank by mutableStateOf(""); var acc by mutableStateOf("")
    var cid by mutableStateOf(""); var dp by mutableStateOf(""); var opened by mutableLongStateOf(0L)
    var lastAd = 0L
    private var lastDay = 0
    val executed get() = orders.filter { it.status == "EXECUTED" }

    fun init(c: Context) { sp = c.getSharedPreferences("tq", Context.MODE_PRIVATE) }
    fun flag(k: String, d: Boolean = false) = flags[k] ?: d
    fun setFlag(k: String, v: Boolean) { flags[k] = v; save() }
    private var noteSeq = 0L
    fun notify(type: String, title: String, body: String) {
        notes.add(0, Note(System.currentTimeMillis() * 100 + (noteSeq++ % 100), System.currentTimeMillis(), type, title, body, false))
        while (notes.size > 100) notes.removeAt(notes.lastIndex)
    }
    fun markAllRead() { var ch = false; for (i in notes.indices) if (!notes[i].read) { notes[i] = notes[i].copy(read = true); ch = true }; if (ch) save() }
    fun clearNotes() { notes.clear(); save() }
    private fun addLed(d: String, dr: Double = 0.0, cr: Double = 0.0) { ledger.add(Led(System.currentTimeMillis(), d, dr, cr)) }

    fun resetLocal() {
        coins = START_COINS; holdings.clear(); intraday.clear(); options.clear(); sips.clear(); orders.clear(); ledger.clear(); flags.clear(); notes.clear(); pending.clear(); ipoApps.clear(); referrals.clear(); claims.clear(); refError = null; lastDay = 0
        watch.clear(); watch.addAll(listOf("RLNT", "TCSY", "HFBK"))
        username = ""; name = ""; refBy = ""; email = ""; bank = ""; acc = ""; cid = ""; dp = ""; opened = 0L
        addLed("Welcome bonus", 0.0, START_COINS)
    }
    fun newAccount(u: String, n: String, em: String, ref: String) {
        resetLocal(); username = u; name = n; email = em; opened = System.currentTimeMillis()
        cid = "TQ" + (100000 + (Math.random() * 899999).toInt()); dp = "IN30" + (10000000 + (Math.random() * 89999999).toInt())
        if (ref.isNotEmpty()) { coins += REFERRAL_BONUS; refBy = ref; addLed("Referral bonus ($ref)", 0.0, REFERRAL_BONUS.toDouble()) }
    }

    // ---- trading ----
    private fun record(s: String, side: Char, type: Char, qty: Int, p: Double, f: Fees, pnl: Double, exch: String = "NSE", kind: String = "MARKET", validity: String = "DAY") {
        orders.add(0, Order(System.currentTimeMillis(), s, side, type, qty, p, f.total, pnl, f.brk, f.stt + f.stamp, f.ex + f.gst, "EXECUTED", exch, kind, validity)); save()
    }
    private fun logOrder(s: String, side: Char, type: Char, qty: Int, price: Double, status: String, exch: String, kind: String, validity: String) {
        orders.add(0, Order(System.currentTimeMillis(), s, side, type, qty, price, 0.0, 0.0, 0.0, 0.0, 0.0, status, exch, kind, validity))
    }
    fun place(q: Quote, side: Char, type: Char, qty: Int, px: Double = q.ltp, exch: String = "NSE", sl: Double = 0.0,
              kind: String = "MARKET", validity: String = "DAY", note: Boolean = true): String? {
        val s = q.s.sym; val p = px; val v = p * qty; val f = Charges.calc(v, side, type); val c = f.total
        if (qty <= 0) return "Enter a whole quantity"
        var pnl = 0.0
        if (type == 'D') {
            if (side == 'B') {
                if (coins < v + c) return "Not enough coins. Add coins from Funds & Store"
                coins -= v + c; addLed("Buy $s × $qty", v + c)
                val x = holdings[s]; holdings[s] = if (x == null) Pos(qty, p) else Pos(x.q + qty, (x.avg * x.q + v) / (x.q + qty))
            } else {
                val x = holdings[s]; if (x == null || x.q < qty) return "You don't hold that many shares"
                coins += v - c; addLed("Sell $s × $qty", 0.0, v - c); pnl = (p - x.avg) * qty - c
                if (x.q == qty) holdings.remove(s) else holdings[s] = Pos(x.q - qty, x.avg)
            }
        } else {
            val d = intraday[s] ?: Pos(0, 0.0, 0.0); val k = if (side == 'B') 1 else -1
            if (d.q == 0 || sign(d.q.toDouble()).toInt() == k) {
                val m = v / LEVERAGE; if (coins < m + c) return "Not enough coins for margin. Add coins from Funds & Store"
                coins -= m + c; addLed("Intraday margin $s", m + c)
                intraday[s] = Pos(d.q + k * qty, (d.avg * abs(d.q) + v) / (abs(d.q) + qty), d.m + m, if (sl > 0) sl else d.sl)
            } else {
                if (qty > abs(d.q)) return "Close your ${abs(d.q)} open shares first"
                val rel = d.m * qty / abs(d.q); pnl = (p - d.avg) * qty * sign(d.q.toDouble()) - c
                coins = max(0.0, coins + rel + pnl); addLed("Intraday close $s", 0.0, rel + pnl)
                val left = d.q + k * qty
                if (left == 0) intraday.remove(s) else intraday[s] = Pos(left, d.avg, d.m - rel, d.sl)
            }
        }
        record(s, side, type, qty, p, f, pnl, exch, kind, validity)
        if (note) notify(if (side == 'B') "buy" else "sell", (if (side == 'B') "Bought " else "Sold ") + "$qty × $s", "At ${money(p)} on $exch · ${if (type == 'I') "Intraday" else "Delivery"} · charges ${money(c)}" + (if (sl > 0) " · stop-loss ${money(sl)}" else "") + (if (pnl != 0.0) " · P&L ${money(pnl)}" else ""))
        return null
    }
    fun squareOffAll() = intraday.keys.toList().forEach { s ->
        val d = intraday[s] ?: return@forEach
        place(Market.bySym[s]!!, if (d.q > 0) 'S' else 'B', 'I', abs(d.q)) }

    fun buyOption(i: Int, k: Int, t: String, n: Int): String? {
        val ix = Market.indices[i]; val pr = Market.prem(i, k, t); val v = pr * ix.lot * n; val f = Charges.calc(v, 'B', 'O')
        if (n <= 0) return "Enter number of lots"
        if (coins < v + f.total) return "Not enough coins. Add coins from Funds & Store"
        val key = "${ix.name} $k $t"; coins -= v + f.total; addLed("Buy $key", v + f.total)
        val x = options[key]
        options[key] = if (x == null) OptPos(i, k, t, n, pr, ix.lot) else OptPos(i, k, t, x.n + n, (x.avg * x.n + pr * n) / (x.n + n), ix.lot)
        record(key, 'B', 'O', n * ix.lot, pr, f, 0.0)
        notify("buy", "Bought $key", "$n lot(s) at ${money(pr)} · cost ${money(v)} + charges ${money(f.total)}"); return null
    }
    fun sellOption(key: String) {
        val x = options[key] ?: return; val pr = Market.prem(x.i, x.k, x.t); val v = pr * x.lot * x.n; val f = Charges.calc(v, 'S', 'O')
        val pnl = (pr - x.avg) * x.lot * x.n - f.total
        coins += v - f.total; addLed("Sell $key", 0.0, v - f.total); options.remove(key); record(key, 'S', 'O', x.n * x.lot, pr, f, pnl)
        notify("sell", "Sold $key", "${x.n} lot(s) at ${money(pr)} · P&L ${money(pnl)}")
    }
    fun startSip(fund: MutualFund, amt: Double): String? {
        if (amt < 100) return "Minimum SIP is 100 coins"
        if (coins < amt) return "Not enough coins. Add coins from Funds & Store"
        coins -= amt; addLed("SIP – ${fund.name}", amt)
        val u = amt / Market.nav(fund.name); val i = sips.indexOfFirst { it.fund == fund.name }
        if (i < 0) sips.add(Sip(fund.name, amt, u, amt, true, System.currentTimeMillis(), nextMonth(System.currentTimeMillis())))
        else sips[i] = sips[i].copy(amt = amt, units = sips[i].units + u, inv = sips[i].inv + amt, on = true, next = nextMonth(System.currentTimeMillis()))
        notify("sip", "SIP started: ${fund.name}", "${money(amt, 0)} debited now. Auto-debit every month from your coins.")
        orders.add(0, Order(System.currentTimeMillis(), fund.name, 'B', 'M', 1, amt, 0.0, 0.0)); save(); return null
    }
    fun toggleSip(n: String) { val i = sips.indexOfFirst { it.fund == n }; if (i >= 0) { sips[i] = sips[i].copy(on = !sips[i].on, next = nextMonth(System.currentTimeMillis())); notify("sip", if (sips[i].on) "SIP resumed: $n" else "SIP stopped: $n", if (sips[i].on) "Next auto-debit ${java.text.SimpleDateFormat("dd MMM", Locale.US).format(java.util.Date(sips[i].next))}" else "No more auto-debits. Your units stay invested."); save() } }
    fun nextMonth(t: Long): Long = Calendar.getInstance().apply { timeInMillis = t; add(Calendar.MONTH, 1) }.timeInMillis

    fun stats(): PStats {
        var inv = 0.0; var cur = 0.0; var day = 0.0
        holdings.forEach { (k, x) -> val q = Market.bySym[k]!!; inv += x.q * x.avg; cur += x.q * q.ltp; day += x.q * (q.ltp - q.prevClose) }
        intraday.forEach { (k, x) -> val q = Market.bySym[k]!!; val u = (q.ltp - x.avg) * x.q; inv += x.m; cur += x.m + u; day += u }
        options.values.forEach { x -> val i = x.avg * x.lot * x.n; val c = Market.prem(x.i, x.k, x.t) * x.lot * x.n; inv += i; cur += c; day += c - i }
        return PStats(inv, cur, day)
    }
    fun netWorth() = coins + stats().cur
    fun margin() = intraday.values.sumOf { it.m }
    fun realisedToday(): Double {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        return orders.filter { it.time >= c.timeInMillis }.sumOf { it.pnl }
    }
    fun rewardReady(r: Reward) = System.currentTimeMillis() - (claims[r.id] ?: 0L) >= r.waitMs
    fun claimReward(r: Reward) {
        if (!rewardReady(r)) return
        claims[r.id] = System.currentTimeMillis(); coins += r.coins; addLed("Free coins reward", 0.0, r.coins.toDouble())
        notify("reward", "Free coins added", "+${money(r.coins.toDouble(), 0)} coins"); save()
    }
    fun toggleWatch(s: String) { if (!watch.remove(s)) watch.add(s); save() }

    // ---- coin transfers and bonuses ----
    val incoming = mutableStateListOf<Incoming>()      // popups waiting to be shown ("You received ...")
    fun debitTransfer(amount: Int, toUser: String, toName: String) { coins -= amount; addLed("Sent to $toName (@$toUser)", amount.toDouble(), 0.0); notify("transfer", "Coins sent", "${money(amount.toDouble(), 0)} coins sent to $toName (@$toUser)"); cacheOnly() }
    fun refundTransfer(amount: Int) { coins += amount; if (ledger.isNotEmpty()) ledger.removeAt(ledger.lastIndex); if (notes.isNotEmpty()) notes.removeAt(0); cacheOnly() }
    fun credit(amount: Int, label: String, title: String, sub: String) { coins += amount; addLed(label, 0.0, amount.toDouble()); incoming.add(Incoming(amount, title, sub)); notify(if (title.startsWith("Referral")) "referral" else "transfer", title, "+${money(amount.toDouble(), 0)} coins · $sub"); save() }

    // ---- order entry: market / limit, NSE / BSE, validity, disclosed quantity, stop-loss ----
    fun submit(r: OrderReq): String? {
        val s = r.q.s.sym; val px = Market.exchangePrice(r.q, r.exch); val sd = if (r.side == 'B') "Buy" else "Sell"
        if (r.qty <= 0) return "Enter a whole quantity"
        if (r.disclosed < 0 || r.disclosed > r.qty) return "Disclosed quantity can't be more than the order quantity"
        if (r.disclosed > 0 && r.disclosed < max(1, (r.qty * 0.1).toInt())) return "Disclosed quantity must be at least 10% of the quantity"
        if (r.sl > 0) {
            if (r.type != 'I') return "Stop-loss works with Intraday orders"
            if (r.side == 'B' && r.sl >= px) return "For a buy, the stop-loss must be below the current price (${money(px)})"
            if (r.side == 'S' && r.sl <= px) return "For a short sell, the stop-loss must be above the current price (${money(px)})"
        }
        if (r.side == 'S' && r.type == 'D') { val h = holdings[s]; if (h == null || h.q < r.qty) return "You hold ${h?.q ?: 0} shares of $s" }
        if (r.kind == "MARKET") return place(r.q, r.side, r.type, r.qty, px, r.exch, r.sl, "MARKET", r.validity)
        if (r.limit <= 0.0) return "Enter a limit price"
        val marketable = if (r.side == 'B') r.limit >= px else r.limit <= px
        if (marketable) return place(r.q, r.side, r.type, r.qty, px, r.exch, r.sl, "LIMIT", r.validity)
        if (r.validity == "IOC") {
            logOrder(s, r.side, r.type, r.qty, r.limit, "CANCELLED", r.exch, "LIMIT", "IOC")
            notify("limit", "Order cancelled", "IOC $sd ${r.qty} × $s at ${money(r.limit)} could not be filled immediately"); save(); return null
        }
        val need = if (r.side == 'B') r.limit * r.qty / (if (r.type == 'I') LEVERAGE else 1) else 0.0
        if (coins < need) return "Not enough coins for this limit order"
        val now = System.currentTimeMillis()
        pending.add(Pending(now, s, r.side, r.type, r.qty, r.limit, now, r.validity, r.exch, r.disclosed, r.sl))
        notify("limit", "Limit order placed", "$sd ${r.qty} × $s on ${r.exch} when price ${if (r.side == 'B') "falls to" else "rises to"} ${money(r.limit)}")
        save(); return null
    }
    fun cancelPending(id: Long) {
        val p = pending.firstOrNull { it.id == id } ?: return
        pending.remove(p); logOrder(p.sym, p.side, p.type, p.qty, p.limit, "CANCELLED", p.exch, "LIMIT", p.validity)
        notify("limit", "Limit order cancelled", "${if (p.side == 'B') "Buy" else "Sell"} ${p.qty} × ${p.sym} at ${money(p.limit)}"); save()
    }
    /** Sets or removes (value 0) the stop-loss of an open intraday position. */
    fun setStopLoss(sym: String, v: Double): String? {
        val pos = intraday[sym] ?: return "No open position"; val q = Market.bySym[sym] ?: return "Unknown stock"
        if (v > 0) { if (pos.q > 0 && v >= q.ltp) return "Stop-loss must be below the current price (${money(q.ltp)})"; if (pos.q < 0 && v <= q.ltp) return "Stop-loss must be above the current price (${money(q.ltp)})" }
        intraday[sym] = pos.copy(sl = v)
        notify("limit", if (v > 0) "Stop-loss set: $sym" else "Stop-loss removed: $sym", if (v > 0) "Your position will close automatically if the price reaches ${money(v)}" else "This position no longer has a stop-loss")
        save(); return null
    }

    // ---- IPO ----
    fun applyIpo(d: IpoDef, lots: Int): String? {
        if (ipoApps.any { it.sym == d.sym }) return "You have already applied to this IPO"
        if (lots < 1 || lots > 13) return "Choose between 1 and 13 lots"
        val amt = d.high.toDouble() * d.lot * lots
        if (coins < amt) return "Not enough coins. Add coins from Funds & Store"
        val now = System.currentTimeMillis()
        coins -= amt; addLed("IPO application: ${d.name}", amt)
        ipoApps.add(IpoApp(d.sym, lots, d.high.toDouble(), amt, now, now + IPO_ALLOT_MS, "pending"))
        notify("ipo", "IPO application submitted", "${d.name}: $lots lot(s). ${money(amt)} coins blocked until allotment.")
        save(); return null
    }

    /** Runs every second while the app is open: limit orders, SIP auto-debit and IPO allotment. */
    fun process() {
        var changed = false; val now = System.currentTimeMillis()
        for (p in pending.toList()) {
            val q = Market.bySym[p.sym] ?: continue
            val px = Market.exchangePrice(q, p.exch)
            val hit = if (p.side == 'B') px <= p.limit else px >= p.limit
            if (!hit) continue
            pending.remove(p); changed = true
            val e = place(q, p.side, p.type, p.qty, px, p.exch, p.sl, "LIMIT", p.validity, note = false)
            if (e == null) notify("limit", "Limit order executed", "${if (p.side == 'B') "Bought" else "Sold"} ${p.qty} × ${p.sym} at ${money(px)} on ${p.exch} (limit ${money(p.limit)})")
            else { logOrder(p.sym, p.side, p.type, p.qty, p.limit, "REJECTED", p.exch, "LIMIT", p.validity); notify("limit", "Limit order rejected", "${p.sym}: $e") }
        }
        for ((sym, pos) in intraday.entries.toList()) {
            if (pos.sl <= 0.0 || pos.q == 0) continue
            val q = Market.bySym[sym] ?: continue
            val hit = if (pos.q > 0) q.ltp <= pos.sl else q.ltp >= pos.sl
            if (!hit) continue
            changed = true
            place(q, if (pos.q > 0) 'S' else 'B', 'I', abs(pos.q), q.ltp, "NSE", 0.0, "SL", "DAY", note = false)
            notify("sell", "Stop-loss triggered: $sym", "Position closed at ${money(q.ltp)} (stop-loss ${money(pos.sl)})")
        }
        val today = Calendar.getInstance().let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }
        if (lastDay == 0) lastDay = today
        if (today != lastDay) {
            lastDay = today; changed = true
            if (intraday.isNotEmpty()) { squareOffAll(); notify("system", "Intraday positions squared off", "Open intraday positions were closed at the end of the day.") }
            val day = pending.filter { it.validity == "DAY" }
            day.forEach { pending.remove(it); logOrder(it.sym, it.side, it.type, it.qty, it.limit, "EXPIRED", it.exch, "LIMIT", it.validity) }
            if (day.isNotEmpty()) notify("limit", "Day orders expired", "${day.size} pending order(s) expired at the end of the day.")
        }
        for (i in sips.indices) {
            val x = sips[i]
            if (!x.on || x.next == 0L || now < x.next) continue
            changed = true
            if (coins >= x.amt) {
                coins -= x.amt; addLed("SIP auto-debit – ${x.fund}", x.amt)
                sips[i] = x.copy(units = x.units + x.amt / Market.nav(x.fund), inv = x.inv + x.amt, next = nextMonth(x.next))
                orders.add(0, Order(now, x.fund, 'B', 'M', 1, x.amt, 0.0, 0.0))
                notify("autopay", "SIP instalment debited", "${money(x.amt, 0)} auto-debited for ${x.fund}")
            } else {
                sips[i] = x.copy(next = now + 86_400_000L)
                notify("autopay", "SIP instalment failed", "Not enough coins for ${x.fund}. We will try again tomorrow.")
            }
        }
        for (i in ipoApps.indices) {
            val a = ipoApps[i]
            if (a.status != "pending" || now < a.allotAt) continue
            changed = true
            val d = Market.ipoDefs.first { it.sym == a.sym }
            if (Random.nextInt(100) < 65) {
                val qty = a.lots * d.lot; val h = holdings[a.sym]
                holdings[a.sym] = if (h == null) Pos(qty, a.price) else Pos(h.q + qty, (h.avg * h.q + a.price * qty) / (h.q + qty))
                flags["listed:${a.sym}"] = true
                val listPrice = Math.round(a.price * (0.92 + Random.nextDouble() * 0.5) * 100) / 100.0
                Market.listAt(a.sym, listPrice)
                ipoApps[i] = a.copy(status = "allotted")
                orders.add(0, Order(now, a.sym, 'B', 'D', qty, a.price, 0.0, 0.0))
                notify("ipo", "IPO allotted: ${d.name}", "$qty shares allotted at ${money(a.price)}. Listed at ${money(listPrice)}. See Portfolio → Holdings.")
            } else {
                coins += a.amount; addLed("IPO refund: ${d.name}", 0.0, a.amount)
                ipoApps[i] = a.copy(status = "refunded")
                notify("ipo", "IPO not allotted: ${d.name}", "${money(a.amount)} coins refunded.")
            }
        }
        if (changed) save()
    }

    // ---- persistence: one JSON string, cached on the phone and synced to Firestore by Cloud ----
    fun save() { val js = toJson(); sp.edit().putString("cache", js).apply(); Cloud.push(js) }
    fun cached(): String? = sp.getString("cache", null)
    fun cacheOnly() { sp.edit().putString("cache", toJson()).apply() }
    /** Applies a coin change typed by the admin in the Firebase console. */
    fun applyAdmin(set: Double?, add: Double) {
        if (set != null) { val d = set - coins; coins = max(0.0, set); addLed("Coins updated by admin", if (d < 0) -d else 0.0, if (d > 0) d else 0.0) }
        if (add != 0.0) { coins = max(0.0, coins + add); addLed(if (add > 0) "Coins added by admin" else "Coins deducted by admin", if (add < 0) -add else 0.0, if (add > 0) add else 0.0) }
        notify("system", "Coins updated", "Your coin balance was updated by the admin. New balance ${money(coins, 0)}")
        cacheOnly()
    }
    private fun arr(vararg v: Any) = JSONArray(v.toList())

    fun toJson(): String = JSONObject().put("coins", coins).put("u", username).put("n", name).put("r", refBy)
        .put("em", email).put("bank", bank).put("acc", acc).put("cid", cid).put("dp", dp).put("op", opened)
        .put("h", JSONObject().also { o -> holdings.forEach { (k, v) -> o.put(k, arr(v.q, v.avg, v.m, v.sl)) } })
        .put("d", JSONObject().also { o -> intraday.forEach { (k, v) -> o.put(k, arr(v.q, v.avg, v.m, v.sl)) } })
        .put("op2", JSONObject().also { o -> options.forEach { (k, v) -> o.put(k, arr(v.i, v.k, v.t, v.n, v.avg, v.lot)) } })
        .put("s", JSONArray().also { a -> sips.forEach { a.put(arr(it.fund, it.amt, it.units, it.inv, it.on, it.t, it.next)) } })
        .put("nt", JSONArray().also { a -> notes.take(100).forEach { a.put(arr(it.t, it.type, it.title, it.body, it.read)) } })
        .put("po", JSONArray().also { a -> pending.forEach { a.put(arr(it.id, it.sym, it.side.toString(), it.type.toString(), it.qty, it.limit, it.t, it.validity, it.exch, it.disclosed, it.sl)) } })
        .put("ip", JSONArray().also { a -> ipoApps.forEach { a.put(arr(it.sym, it.lots, it.price, it.amount, it.t, it.allotAt, it.status)) } })
        .put("cl", JSONObject().also { o -> claims.forEach { (k, v) -> o.put(k, v) } })
        .put("w", JSONArray(watch))
        .put("l", JSONArray().also { a -> ledger.takeLast(300).forEach { a.put(arr(it.t, it.d, it.dr, it.cr)) } })
        .put("f", JSONObject().also { o -> flags.forEach { (k, v) -> o.put(k, v) } })
        .put("o", JSONArray().also { a -> orders.take(300).forEach { a.put(arr(it.time, it.sym, it.side.toString(), it.type.toString(), it.qty, it.price, it.charges, it.pnl, it.b, it.st, it.e, it.status, it.exch, it.kind, it.validity)) } })
        .put("ld", lastDay)
        .toString()

    fun loadJson(js: String) {
        resetLocal()
        val j = JSONObject(js)
        coins = j.getDouble("coins"); username = j.optString("u"); name = j.optString("n"); refBy = j.optString("r")
        email = j.optString("em"); bank = j.optString("bank"); acc = j.optString("acc"); cid = j.optString("cid"); dp = j.optString("dp"); opened = j.optLong("op")
        fun pos(o: JSONObject?, m: MutableMap<String, Pos>) { o?.keys()?.forEach { k -> val a = o.getJSONArray(k); m[k] = Pos(a.getInt(0), a.getDouble(1), a.getDouble(2), a.optDouble(3, 0.0)) } }
        pos(j.optJSONObject("h"), holdings); pos(j.optJSONObject("d"), intraday)
        j.optJSONObject("op2")?.let { o -> o.keys().forEach { k -> val a = o.getJSONArray(k); options[k] = OptPos(a.getInt(0), a.getInt(1), a.getString(2), a.getInt(3), a.getDouble(4), a.getInt(5)) } }
        j.optJSONArray("s")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { sips.add(Sip(it.getString(0), it.getDouble(1), it.getDouble(2), it.getDouble(3), it.getBoolean(4), it.getLong(5), if (it.length() > 6) it.getLong(6) else nextMonth(it.getLong(5)))) } }
        j.optJSONArray("nt")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { notes.add(Note(it.getLong(0) * 100 + i, it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getBoolean(4))) } }
        j.optJSONArray("po")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { pending.add(Pending(it.getLong(0), it.getString(1), it.getString(2)[0], it.getString(3)[0], it.getInt(4), it.getDouble(5), it.getLong(6), it.optString(7, "DAY"), it.optString(8, "NSE"), it.optInt(9, 0), it.optDouble(10, 0.0))) } }
        j.optJSONArray("ip")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { ipoApps.add(IpoApp(it.getString(0), it.getInt(1), it.getDouble(2), it.getDouble(3), it.getLong(4), it.getLong(5), it.getString(6))) } }
        j.optJSONObject("cl")?.let { o -> o.keys().forEach { k -> claims[k] = o.getLong(k) } }
        watch.clear(); j.optJSONArray("w")?.let { for (i in 0 until it.length()) watch.add(it.getString(i)) }
        j.optJSONArray("l")?.let { a -> if (a.length() > 0) { ledger.clear(); for (i in 0 until a.length()) a.getJSONArray(i).let { ledger.add(Led(it.getLong(0), it.getString(1), it.getDouble(2), it.getDouble(3))) } } }
        j.optJSONObject("f")?.let { o -> o.keys().forEach { k -> flags[k] = o.getBoolean(k) } }
        j.optJSONArray("o")?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let {
            orders.add(Order(it.getLong(0), it.getString(1), it.getString(2)[0], it.getString(3)[0], it.getInt(4), it.getDouble(5), it.getDouble(6), it.getDouble(7),
                it.optDouble(8, 0.0), it.optDouble(9, 0.0), it.optDouble(10, 0.0), it.optString(11, "EXECUTED"), it.optString(12, "NSE"), it.optString(13, "MARKET"), it.optString(14, "DAY"))) } }
        lastDay = j.optInt("ld", 0)
    }
}
