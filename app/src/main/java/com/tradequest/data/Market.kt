package com.tradequest.data

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

data class Stock(val sym: String, val name: String, val sector: String, val base: Double, val vol: Double, val ipo: Boolean = false, val y: String = "")

/** One instrument. When [live] is true its numbers come from the real NSE feed (see Live.kt); otherwise the built-in simulator moves it. */
class Quote(val s: Stock) {
    var ltp by mutableDoubleStateOf(s.base)
    var bse by mutableDoubleStateOf(s.base)
    var open by mutableDoubleStateOf(s.base)
    var high by mutableDoubleStateOf(s.base)
    var low by mutableDoubleStateOf(s.base)
    var prevClose by mutableDoubleStateOf(s.base)
    var volume by mutableLongStateOf(0L)
    var buyPct by mutableIntStateOf(50)
    var live by mutableStateOf(false)
    var asOf by mutableLongStateOf(0L)
    val candles = mutableStateListOf<Candle>()
    var daily by mutableStateOf<List<Candle>>(emptyList())
    val chg get() = if (prevClose > 0) (ltp / prevClose - 1) * 100 else 0.0
}

class IndexDef(val name: String, val base: Double, val members: List<String>, val step: Int, val lot: Int, val y: String = "") {
    val q = Quote(Stock(name, name, "Index", base, .002, false, y))
}
data class MutualFund(val name: String, val category: String, val nav: Double, val ret1y: Double)
data class IpoDef(val sym: String, val name: String, val sector: String, val low: Int, val high: Int, val lot: Int, val size: String, val about: String)

enum class Screener(val title: String) {
    TRENDING("Trending stocks"), MOST_BOUGHT("Most bought"), GAINERS("Top gainers"), LOSERS("Top losers"),
    RECOVERY("Intraday recovery"), MOMENTUM("Momentum burst"), RSI_OS("RSI oversold"),
    BULL_X("Bullish crossover"), OPEN_LOW("Open = Low"), ARBI("Exchange arbitrage")
}

object Market {
    private val stocks = listOf(
        Stock("RELIANCE", "Reliance Industries", "Energy", 1400.0, .0015, false, "RELIANCE.NS"), Stock("TCS", "Tata Consultancy Services", "IT", 3200.0, .0015, false, "TCS.NS"),
        Stock("INFY", "Infosys", "IT", 1600.0, .0017, false, "INFY.NS"), Stock("HDFCBANK", "HDFC Bank", "Bank", 1000.0, .0013, false, "HDFCBANK.NS"),
        Stock("ICICIBANK", "ICICI Bank", "Bank", 1400.0, .0015, false, "ICICIBANK.NS"), Stock("SBIN", "State Bank of India", "Bank", 800.0, .002, false, "SBIN.NS"),
        Stock("SUNPHARMA", "Sun Pharmaceutical", "Pharma", 1700.0, .0018, false, "SUNPHARMA.NS"), Stock("DRREDDY", "Dr. Reddy's Laboratories", "Pharma", 1250.0, .0018, false, "DRREDDY.NS"),
        Stock("TATASTEEL", "Tata Steel", "Metal", 160.0, .0022, false, "TATASTEEL.NS"), Stock("HINDALCO", "Hindalco Industries", "Metal", 750.0, .002, false, "HINDALCO.NS"),
        Stock("MARUTI", "Maruti Suzuki", "Auto", 15000.0, .0016, false, "MARUTI.NS"), Stock("EICHERMOT", "Eicher Motors", "Auto", 6000.0, .0018, false, "EICHERMOT.NS"),
        Stock("ITC", "ITC", "FMCG", 410.0, .0012, false, "ITC.NS"), Stock("NTPC", "NTPC", "Energy", 340.0, .0016, false, "NTPC.NS"),
        Stock("ADANIENT", "Adani Enterprises", "Metal", 2400.0, .0018, false, "ADANIENT.NS"),
        Stock("ADANIPORTS", "Adani Ports", "Infra", 1400.0, .0018, false, "ADANIPORTS.NS"),
        Stock("APOLLOHOSP", "Apollo Hospitals", "Pharma", 7000.0, .0018, false, "APOLLOHOSP.NS"),
        Stock("ASIANPAINT", "Asian Paints", "Consumer", 2500.0, .0018, false, "ASIANPAINT.NS"),
        Stock("AXISBANK", "Axis Bank", "Bank", 1200.0, .0018, false, "AXISBANK.NS"),
        Stock("BAJAJ-AUTO", "Bajaj Auto", "Auto", 9000.0, .0018, false, "BAJAJ-AUTO.NS"),
        Stock("BAJFINANCE", "Bajaj Finance", "Finance", 1000.0, .0018, false, "BAJFINANCE.NS"),
        Stock("BAJAJFINSV", "Bajaj Finserv", "Finance", 2000.0, .0018, false, "BAJAJFINSV.NS"),
        Stock("BEL", "Bharat Electronics", "Infra", 400.0, .0018, false, "BEL.NS"),
        Stock("BHARTIARTL", "Bharti Airtel", "Telecom", 2000.0, .0018, false, "BHARTIARTL.NS"),
        Stock("CIPLA", "Cipla", "Pharma", 1500.0, .0018, false, "CIPLA.NS"),
        Stock("COALINDIA", "Coal India", "Energy", 390.0, .0018, false, "COALINDIA.NS"),
        Stock("GRASIM", "Grasim Industries", "Infra", 2700.0, .0018, false, "GRASIM.NS"),
        Stock("HCLTECH", "HCL Technologies", "IT", 1500.0, .0018, false, "HCLTECH.NS"),
        Stock("HDFCLIFE", "HDFC Life", "Finance", 760.0, .0018, false, "HDFCLIFE.NS"),
        Stock("HEROMOTOCO", "Hero MotoCorp", "Auto", 5500.0, .0018, false, "HEROMOTOCO.NS"),
        Stock("HINDUNILVR", "Hindustan Unilever", "FMCG", 2400.0, .0018, false, "HINDUNILVR.NS"),
        Stock("INDUSINDBK", "IndusInd Bank", "Bank", 850.0, .0018, false, "INDUSINDBK.NS"),
        Stock("JIOFIN", "Jio Financial", "Finance", 300.0, .0018, false, "JIOFIN.NS"),
        Stock("JSWSTEEL", "JSW Steel", "Metal", 1100.0, .0018, false, "JSWSTEEL.NS"),
        Stock("KOTAKBANK", "Kotak Mahindra Bank", "Bank", 420.0, .0018, false, "KOTAKBANK.NS"),
        Stock("LT", "Larsen & Toubro", "Infra", 3900.0, .0018, false, "LT.NS"),
        Stock("M&M", "Mahindra & Mahindra", "Auto", 3600.0, .0018, false, "M&M.NS"),
        Stock("NESTLEIND", "Nestle India", "FMCG", 1250.0, .0018, false, "NESTLEIND.NS"),
        Stock("ONGC", "ONGC", "Energy", 240.0, .0018, false, "ONGC.NS"),
        Stock("POWERGRID", "Power Grid", "Energy", 280.0, .0018, false, "POWERGRID.NS"),
        Stock("SBILIFE", "SBI Life", "Finance", 1900.0, .0018, false, "SBILIFE.NS"),
        Stock("SHRIRAMFIN", "Shriram Finance", "Finance", 700.0, .0018, false, "SHRIRAMFIN.NS"),
        Stock("TATACONSUM", "Tata Consumer", "FMCG", 1150.0, .0018, false, "TATACONSUM.NS"),
        Stock("TECHM", "Tech Mahindra", "IT", 1500.0, .0018, false, "TECHM.NS"),
        Stock("TITAN", "Titan", "Consumer", 3700.0, .0018, false, "TITAN.NS"),
        Stock("TRENT", "Trent", "Consumer", 4500.0, .0018, false, "TRENT.NS"),
        Stock("ULTRACEMCO", "UltraTech Cement", "Infra", 12000.0, .0018, false, "ULTRACEMCO.NS"),
        Stock("WIPRO", "Wipro", "IT", 250.0, .0018, false, "WIPRO.NS"),
        // IPO companies stay practice-only: hidden until you are allotted shares and they list
        Stock("NOFB", "Nova Fibre Ltd", "Textile", 220.0, .008, true), Stock("KRLG", "Kiran Logistics", "Logistics", 100.0, .009, true),
        Stock("ORSL", "Orbit Solar Ltd", "Energy", 145.0, .010, true)
    )
    /** Old practice-stock symbols from earlier versions map to the real stock that replaced them, so saved accounts still open. */
    private val legacy = mapOf("RLNT" to "RELIANCE", "TCSY" to "TCS", "INWY" to "INFY", "HFBK" to "HDFCBANK", "NBKL" to "ICICIBANK", "ICFB" to "SBIN", "SNPH" to "SUNPHARMA",
        "CRLP" to "DRREDDY", "BHST" to "TATASTEEL", "ADRP" to "HINDALCO", "MRVA" to "MARUTI", "VELO" to "EICHERMOT", "ZSTF" to "ITC", "GRNP" to "NTPC")
    val quotes: List<Quote> = stocks.map { s ->
        Quote(s).also { q ->
            var p = s.base * (1 + Random.nextDouble(-.02, .02))
            repeat(60) { val o = p; p *= 1 + (Random.nextDouble() - .5) * 2 * s.vol * 2
                q.candles.add(Candle(o, max(o, p) * 1.001, min(o, p) * .999, p, Random.nextDouble(500.0, 5000.0))) }
            q.ltp = p; q.bse = p; q.open = p; q.high = p; q.low = p
        }
    }
    val bySym: Map<String, Quote> = quotes.associateBy { it.s.sym }.let { m -> m + legacy.mapValues { m[it.value]!! } }
    /** India VIX feeds the option pricing model. */
    val vix = Quote(Stock("INDIAVIX", "India VIX", "Index", 14.0, .01, false, "^INDIAVIX"))
    val indices = listOf(
        IndexDef("Nifty 50", 22000.0, quotes.filter { !it.s.ipo }.map { it.s.sym }, 50, 25, "^NSEI"),
        IndexDef("Sensex", 73000.0, quotes.take(8).map { it.s.sym }, 100, 10, "^BSESN"),
        IndexDef("Nifty Bank", 47000.0, quotes.filter { it.s.sector == "Bank" }.map { it.s.sym }, 100, 15, "^NSEBANK"),
        IndexDef("Nifty IT", 38000.0, quotes.filter { !it.s.ipo && it.s.sector == "IT" }.map { it.s.sym }, 100, 25, "^CNXIT"),
        IndexDef("Nifty Auto", 23000.0, quotes.filter { !it.s.ipo && it.s.sector == "Auto" }.map { it.s.sym }, 100, 25, "^CNXAUTO"),
        IndexDef("Nifty Pharma", 22000.0, quotes.filter { !it.s.ipo && it.s.sector == "Pharma" }.map { it.s.sym }, 100, 25, "^CNXPHARMA"),
        IndexDef("Nifty FMCG", 55000.0, quotes.filter { !it.s.ipo && it.s.sector == "FMCG" }.map { it.s.sym }, 100, 25, "^CNXFMCG"),
        IndexDef("Nifty Metal", 9000.0, quotes.filter { !it.s.ipo && it.s.sector == "Metal" }.map { it.s.sym }, 100, 25, "^CNXMETAL"),
        IndexDef("Nifty Energy", 35000.0, quotes.filter { !it.s.ipo && it.s.sector == "Energy" }.map { it.s.sym }, 100, 25, "^CNXENERGY"),
        IndexDef("Nifty Financial Services", 26000.0, quotes.filter { !it.s.ipo && it.s.sector == "Finance" }.map { it.s.sym }, 100, 25, "NIFTY_FIN_SERVICE.NS")
    )
    fun indexValue(i: IndexDef) = if (i.q.live) i.q.ltp else i.base * i.members.map { bySym[it]!! }.map { it.ltp / it.prevClose }.average()
    fun indexPrev(i: IndexDef) = if (i.q.live) i.q.prevClose else i.base
    fun indexChg(i: IndexDef) = (indexValue(i) / indexPrev(i) - 1) * 100
    /** Stocks you can see: normal stocks plus IPO stocks that have listed for you. */
    val live get() = quotes.filter { !it.s.ipo || Broker.flag("listed:${it.s.sym}") }
    fun sectors() = live.groupBy { it.s.sector }.map { it.key to it.value.map { q -> q.chg }.average() }.sortedByDescending { it.second }

    val mutualFunds = listOf(
        MutualFund("Index 50 Fund", "Index funds", 142.3, 14.2), MutualFund("Sensex Tracker Fund", "Index funds", 98.7, 13.8),
        MutualFund("Blue Chip Large Cap", "Large cap", 76.4, 15.1), MutualFund("Rising Mid Cap", "Mid cap", 54.9, 22.4),
        MutualFund("Small Cap Pioneer", "Small cap", 38.2, 27.9), MutualFund("Balanced Equity", "Equity", 61.0, 17.3),
        MutualFund("Stable Income Bond", "Fixed income", 24.5, 7.1)
    )
    val navs = mutableStateMapOf<String, Double>().apply { mutualFunds.forEach { put(it.name, it.nav) } }
    fun exchangePrice(q: Quote, ex: String) = if (ex == "BSE") q.bse else q.ltp
    /** Index candles built from its stocks, so the index chart moves with the market. */
    fun indexCandles(ix: IndexDef, n: Int = 120): List<Candle> {
        if (ix.q.live && ix.q.candles.size >= 5) return ix.q.candles.toList()
        val ms = ix.members.map { bySym[it]!! }
        val len = ms.minOf { it.candles.size }.coerceAtMost(n)
        return (0 until len).map { i ->
            val k = len - 1 - i
            fun r(sel: (Candle) -> Double) = ms.map { q -> sel(q.candles[q.candles.size - 1 - k]) / q.prevClose }.average() * ix.base
            val o = r { it.o }; val c = r { it.c }
            Candle(o, max(r { it.h }, max(o, c)), min(r { it.l }, min(o, c)), c, ms.sumOf { q -> q.candles[q.candles.size - 1 - k].v })
        }
    }
    fun nav(n: String) = navs[n] ?: 0.0
    // ---- options: Black-Scholes pricing (spot from the live index, volatility from India VIX) ----
    private val IST = java.util.TimeZone.getTimeZone("Asia/Kolkata")
    /** Next Thursday 15:30 IST (weekly expiry used for the practice option chain). */
    fun expiryMillis(): Long {
        val c = java.util.Calendar.getInstance(IST); c.set(java.util.Calendar.HOUR_OF_DAY, 15); c.set(java.util.Calendar.MINUTE, 30); c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        val now = System.currentTimeMillis()
        while (c.get(java.util.Calendar.DAY_OF_WEEK) != java.util.Calendar.THURSDAY || c.timeInMillis <= now) c.add(java.util.Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }
    fun expiryLabel() = java.text.SimpleDateFormat("dd MMM", java.util.Locale.US).also { it.timeZone = IST }.format(java.util.Date(expiryMillis()))
    fun iv() = (if (vix.live) vix.ltp / 100 else .14).coerceIn(.08, .60)
    private fun cdf(x: Double): Double { val t = 1 / (1 + .2316419 * abs(x)); val d = .3989423 * exp(-x * x / 2)
        val p = d * t * (.3193815 + t * (-.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274)))); return if (x >= 0) 1 - p else p }
    class Greeks(val price: Double, val delta: Double, val gamma: Double, val theta: Double, val vega: Double)
    fun bs(spot: Double, k: Double, t: String, days: Double = (expiryMillis() - System.currentTimeMillis()) / 86_400_000.0, vol: Double = iv(), r: Double = .065): Greeks {
        val T = max(days, .02) / 365.0; val sq = sqrt(T)
        val d1 = (ln(spot / k) + (r + vol * vol / 2) * T) / (vol * sq); val d2 = d1 - vol * sq
        val call = t == "CE"; val disc = exp(-r * T); val pdf = exp(-d1 * d1 / 2) * .3989423
        val price = if (call) spot * cdf(d1) - k * disc * cdf(d2) else k * disc * cdf(-d2) - spot * cdf(-d1)
        val theta = (-spot * pdf * vol / (2 * sq) + (if (call) -r * k * disc * cdf(d2) else r * k * disc * cdf(-d2))) / 365.0
        return Greeks(max(.05, round(price * 20) / 20), if (call) cdf(d1) else cdf(d1) - 1, pdf / (spot * vol * sq), theta, spot * pdf * sq / 100)
    }
    fun prem(i: Int, k: Int, t: String): Double = bs(indexValue(indices[i]), k.toDouble(), t).price
    fun greeks(i: Int, k: Int, t: String) = bs(indexValue(indices[i]), k.toDouble(), t)
    /** True while the latest daily candle is today's unfinished bar (after 15:50 IST, allowing for the ~15 min feed delay, it counts as complete). */
    fun barForming(lastT: Long): Boolean {
        if (lastT <= 0) return false
        val now = System.currentTimeMillis(); val off = 19_800_000L
        if ((lastT + off) / 86_400_000L != (now + off) / 86_400_000L) return false
        val c = java.util.Calendar.getInstance(IST); return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE) < 15 * 60 + 50
    }
    /** True on Mon-Fri between 09:15 and 15:30 India time. */
    fun isOpen(): Boolean { val c = java.util.Calendar.getInstance(IST); val d = c.get(java.util.Calendar.DAY_OF_WEEK); val m = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        return d != java.util.Calendar.SATURDAY && d != java.util.Calendar.SUNDAY && m in (9 * 60 + 15)..(15 * 60 + 30) }
    val ipoDefs = listOf(
        IpoDef("NOFB", "Nova Fibre Ltd", "Textile", 210, 220, 68, "₹640 Cr", "Makes technical textiles and fibres for apparel and industry."),
        IpoDef("KRLG", "Kiran Logistics", "Logistics", 95, 100, 150, "₹420 Cr", "Road and rail freight network with warehouses across the country."),
        IpoDef("ORSL", "Orbit Solar Ltd", "Energy", 138, 145, 100, "₹910 Cr", "Builds rooftop and utility-scale solar power plants."))
    /** Called when an IPO lists for you: sets the listing price. */
    fun listAt(sym: String, price: Double) { bySym[sym]?.let { it.ltp = price; it.bse = price; it.open = price; it.high = price; it.low = price } }
    val commodities = listOf("Gold" to 62450.0, "Silver" to 74200.0, "Crude Oil" to 6320.0, "Natural Gas" to 241.0)

    private var n = 0
    fun start(scope: CoroutineScope) { scope.launch { while (true) { delay(1000); tick() } }; Live.start(scope) }
    private fun tick() {
        n++
        mutualFunds.forEach { navs[it.name] = round(navs[it.name]!! * (1 + (Random.nextDouble() - .48) * .0006) * 100) / 100 }
        for (q in quotes) {
            if (q.live) continue
            val p = (q.ltp * (1 + (Random.nextDouble() - .495) * 2 * q.s.vol) * 100).roundToLong() / 100.0
            q.ltp = p; q.high = max(q.high, p); q.low = min(q.low, p)
            q.bse = (p * (1 + (Random.nextDouble() - .5) * .004) * 100).roundToLong() / 100.0
            q.volume += Random.nextLong(100, 5000)
            q.buyPct = (q.buyPct + Random.nextInt(-2, 3)).coerceIn(20, 80)
            val c = q.candles.last(); q.candles[q.candles.lastIndex] = Candle(c.o, max(c.h, p), min(c.l, p), p, c.v + Random.nextDouble(50.0, 800.0))
            if (n % 5 == 0) { q.candles.add(Candle(p, p, p, p)); if (q.candles.size > 150) q.candles.removeAt(0) }
        }
    }

    // ---- indicators & screeners (computed from live candles) ----
    fun sma(c: List<Double>, n: Int) = if (c.size < n) Double.NaN else c.takeLast(n).average()
    fun rsi(c: List<Double>, n: Int = 14): Double {
        if (c.size <= n) return 50.0
        val d = c.takeLast(n + 1).zipWithNext { a, b -> b - a }
        val g = d.filter { it > 0 }.sum() / n; val l = -d.filter { it < 0 }.sum() / n
        return if (l == 0.0) 100.0 else 100 - 100 / (1 + g / l)
    }
    fun run(s: Screener): List<Quote> = when (s) {
        Screener.TRENDING -> live.sortedByDescending { it.volume }
        Screener.MOST_BOUGHT -> live.sortedByDescending { it.buyPct }
        Screener.GAINERS -> live.sortedByDescending { it.chg }
        Screener.LOSERS -> live.sortedBy { it.chg }
        Screener.RECOVERY -> live.filter { it.ltp > it.open && (it.open - it.low) / it.open > .001 }.sortedByDescending { (it.ltp - it.low) / it.low }
        Screener.MOMENTUM -> live.filter { abs(it.chg) > 1.5 }.sortedByDescending { abs(it.chg) }
        Screener.RSI_OS -> live.filter { rsi(it.candles.map { c -> c.c }) < 35 }.sortedBy { rsi(it.candles.map { c -> c.c }) }
        Screener.BULL_X -> live.filter { q ->
            val cl = q.candles.map { it.c }
            (0..2).any { k -> val a = cl.dropLast(k); val b = cl.dropLast(k + 1)
                sma(a, 5) > sma(a, 20) && sma(b, 5) <= sma(b, 20) } }
        Screener.OPEN_LOW -> live.filter { abs(it.open - it.low) / it.open < .0005 && it.ltp > it.open }
        Screener.ARBI -> quotes.sortedByDescending { abs(it.ltp - it.bse) / it.ltp }
    }
}
