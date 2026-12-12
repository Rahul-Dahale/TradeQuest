package com.tradequest.data

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

data class Candle(val o: Double, val h: Double, val l: Double, val c: Double, val v: Double = 0.0)
data class Stock(val sym: String, val name: String, val sector: String, val base: Double, val vol: Double, val ipo: Boolean = false)

/** One live instrument. Replace tick() with your backend feed (real symbol -> fake name mapping lives on the server). */
class Quote(val s: Stock) {
    var ltp by mutableDoubleStateOf(s.base)
    var bse by mutableDoubleStateOf(s.base)
    var open = s.base
    var high by mutableDoubleStateOf(s.base)
    var low by mutableDoubleStateOf(s.base)
    val prevClose = s.base
    var volume by mutableLongStateOf(0L)
    var buyPct by mutableIntStateOf(50)
    val candles = mutableStateListOf<Candle>()
    val chg get() = (ltp / prevClose - 1) * 100
}

class IndexDef(val name: String, val base: Double, val members: List<String>, val step: Int, val lot: Int)
data class MutualFund(val name: String, val category: String, val nav: Double, val ret1y: Double)
data class IpoDef(val sym: String, val name: String, val sector: String, val low: Int, val high: Int, val lot: Int, val size: String, val about: String)

enum class Screener(val title: String) {
    TRENDING("Trending stocks"), MOST_BOUGHT("Most bought"), GAINERS("Top gainers"), LOSERS("Top losers"),
    RECOVERY("Intraday recovery"), MOMENTUM("Momentum burst"), RSI_OS("RSI oversold"),
    BULL_X("Bullish crossover"), OPEN_LOW("Open = Low"), ARBI("Exchange arbitrage")
}

object Market {
    private val stocks = listOf(
        Stock("RLNT", "Relient Industries", "Energy", 212.0, .004), Stock("TCSY", "TeraCode Systems", "IT", 168.0, .005),
        Stock("INWY", "Infoway Tech", "IT", 121.0, .005), Stock("HFBK", "Hindfirst Bank", "Bank", 146.0, .003),
        Stock("NBKL", "Navbharat Bank", "Bank", 98.0, .004), Stock("ICFB", "Imperial Finserv Bank", "Bank", 133.0, .004),
        Stock("SNPH", "Sunrise Pharma", "Pharma", 96.0, .006), Stock("CRLP", "Cureline Labs", "Pharma", 82.0, .007),
        Stock("BHST", "Bharat Steelworks", "Metal", 74.0, .007), Stock("ADRP", "Adaro Ports", "Metal", 58.0, .008),
        Stock("MRVA", "Maruvi Autos", "Auto", 188.0, .005), Stock("VELO", "Velocity Motors", "Auto", 64.0, .008),
        Stock("ZSTF", "Zestify Foods", "FMCG", 39.0, .009), Stock("GRNP", "GreenPulse Energy", "Energy", 27.0, .011),
        // IPO companies: hidden until you are allotted shares and they list
        Stock("NOFB", "Nova Fibre Ltd", "Textile", 220.0, .008, true), Stock("KRLG", "Kiran Logistics", "Logistics", 100.0, .009, true),
        Stock("ORSL", "Orbit Solar Ltd", "Energy", 145.0, .010, true)
    )
    val quotes: List<Quote> = stocks.map { s ->
        Quote(s).also { q ->
            var p = s.base * (1 + Random.nextDouble(-.02, .02))
            repeat(60) { val o = p; p *= 1 + (Random.nextDouble() - .5) * 2 * s.vol * 2
                q.candles.add(Candle(o, max(o, p) * 1.001, min(o, p) * .999, p, Random.nextDouble(500.0, 5000.0))) }
            q.ltp = p; q.bse = p; q.open = p; q.high = p; q.low = p
        }
    }
    val bySym = quotes.associateBy { it.s.sym }
    val indices = listOf(
        IndexDef("Nifty 50", 22000.0, quotes.filter { !it.s.ipo }.map { it.s.sym }, 50, 25),
        IndexDef("Sensex", 73000.0, quotes.take(8).map { it.s.sym }, 100, 10),
        IndexDef("Nifty Bank", 47000.0, quotes.filter { it.s.sector == "Bank" }.map { it.s.sym }, 100, 15)
    )
    fun indexValue(i: IndexDef) = i.base * i.members.map { bySym[it]!! }.map { it.ltp / it.prevClose }.average()
    fun indexChg(i: IndexDef) = (indexValue(i) / i.base - 1) * 100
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
    /** Simple option premium model: intrinsic value + time value that fades away from the strike. */
    fun prem(i: Int, k: Int, t: String): Double {
        val sp = indexValue(indices[i]); val iv = max(0.0, if (t == "CE") sp - k else k - sp)
        return iv + 30 * (sp / 22000) * exp(-abs(sp - k) / (sp * .004))
    }
    val ipoDefs = listOf(
        IpoDef("NOFB", "Nova Fibre Ltd", "Textile", 210, 220, 68, "₹640 Cr", "Makes technical textiles and fibres for apparel and industry."),
        IpoDef("KRLG", "Kiran Logistics", "Logistics", 95, 100, 150, "₹420 Cr", "Road and rail freight network with warehouses across the country."),
        IpoDef("ORSL", "Orbit Solar Ltd", "Energy", 138, 145, 100, "₹910 Cr", "Builds rooftop and utility-scale solar power plants."))
    /** Called when an IPO lists for you: sets the listing price. */
    fun listAt(sym: String, price: Double) { bySym[sym]?.let { it.ltp = price; it.bse = price; it.open = price; it.high = price; it.low = price } }
    val commodities = listOf("Gold" to 62450.0, "Silver" to 74200.0, "Crude Oil" to 6320.0, "Natural Gas" to 241.0)

    private var n = 0
    fun start(scope: CoroutineScope) = scope.launch {
        while (true) { delay(1000); tick() }
    }
    private fun tick() {
        n++
        mutualFunds.forEach { navs[it.name] = round(navs[it.name]!! * (1 + (Random.nextDouble() - .48) * .0006) * 100) / 100 }
        for (q in quotes) {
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
