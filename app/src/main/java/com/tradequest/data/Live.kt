package com.tradequest.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Real market data for paper trading. Pulls NSE prices, index levels, India VIX and 1-minute / daily candles
 * from Yahoo Finance's public chart endpoint (no API key). Prices are usually ~15 min delayed for NSE, which is
 * fine for practice. If the network or the feed fails, the built-in simulator keeps the app usable.
 */
object Live {
    var status by mutableStateOf("Connecting to market…")
    var connected by mutableStateOf(false)

    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
    private val hosts = listOf("query1.finance.yahoo.com", "query2.finance.yahoo.com")
    private val older = ConcurrentHashMap<String, List<Candle>>()
    private val dailyAt = ConcurrentHashMap<String, Long>()

    private class Chart(val candles: List<Candle>, val price: Double, val prev: Double, val high: Double, val low: Double, val vol: Long)

    private fun http(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 12000
        c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept", "application/json")
        if (c.responseCode != 200) { c.disconnect(); null } else c.inputStream.bufferedReader().use { it.readText() }
    } catch (e: Exception) { null }

    private fun chart(y: String, range: String, interval: String): Chart? {
        for (h in hosts) {
            val txt = http("https://$h/v8/finance/chart/${URLEncoder.encode(y, "UTF-8")}?range=$range&interval=$interval&includePrePost=false") ?: continue
            try {
                val r = JSONObject(txt).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
                val m = r.getJSONObject("meta"); val ts = r.optJSONArray("timestamp")
                val q = r.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
                val o = q.getJSONArray("open"); val hi = q.getJSONArray("high"); val lo = q.getJSONArray("low"); val cl = q.getJSONArray("close"); val vo = q.optJSONArray("volume")
                val list = ArrayList<Candle>()
                if (ts != null) for (i in 0 until ts.length()) {
                    val c = cl.optDouble(i, Double.NaN); val op = o.optDouble(i, Double.NaN); val h2 = hi.optDouble(i, Double.NaN); val l2 = lo.optDouble(i, Double.NaN)
                    if (c.isNaN() || op.isNaN() || h2.isNaN() || l2.isNaN()) continue
                    list.add(Candle(op, h2, l2, c, vo?.optDouble(i, 0.0) ?: 0.0, ts.getLong(i) * 1000))
                }
                val price = m.optDouble("regularMarketPrice", list.lastOrNull()?.c ?: 0.0)
                if (price <= 0.0) continue
                val prev = m.optDouble("chartPreviousClose", m.optDouble("previousClose", 0.0))
                return Chart(list, price, prev, m.optDouble("regularMarketDayHigh", price), m.optDouble("regularMarketDayLow", price), m.optLong("regularMarketVolume", 0L))
            } catch (e: Exception) { continue }
        }
        return null
    }

    /** Fetches fresh data for one instrument and writes it into the Quote. Returns true on success. */
    private suspend fun refresh(q: Quote): Boolean {
        val y = q.s.y
        val first = !older.containsKey(y)
        val hist = if (first) withContext(Dispatchers.IO) { chart(y, "5d", "1m") } else null
        if (first && hist != null) older[y] = hist.candles
        val today = withContext(Dispatchers.IO) { chart(y, "1d", "1m") } ?: hist ?: return false
        val now = System.currentTimeMillis()
        var daily: List<Candle>? = null
        if (now - (dailyAt[y] ?: 0L) > 20 * 60_000L) {
            daily = withContext(Dispatchers.IO) { chart(y, "2y", "1d") }?.candles?.takeIf { it.size > 30 }
            if (daily != null) dailyAt[y] = now
        }
        val cut = today.candles.firstOrNull()?.t ?: Long.MAX_VALUE
        val merged = ((older[y] ?: emptyList()).filter { it.t < cut } + today.candles).takeLast(600)
        withContext(Dispatchers.Main) {
            Snapshot.withMutableSnapshot {
                if (merged.size >= 5) { q.candles.clear(); q.candles.addAll(merged) }
                q.ltp = today.price
                if (today.prev > 0) q.prevClose = today.prev
                q.open = today.candles.firstOrNull()?.o ?: today.price
                q.high = maxOf(today.high, today.price); q.low = minOf(today.low, today.price)
                if (today.vol > 0) q.volume = today.vol
                if (!q.live) q.bse = today.price
                if (daily != null) q.daily = daily
                q.live = true; q.asOf = now
            }
        }
        return true
    }

    // ---- backup feed (only used when Yahoo returns nothing at all; free plan allows 8 symbols per minute) ----
    private val backupKey: String get() = com.tradequest.BuildConfig.BACKUP_FEED_KEY
    private var backupNext = 0

    /** Refreshes the next 8 stocks from the backup feed. Prices only: candles keep the last good history. Returns how many stocks updated. */
    private suspend fun backupFeed(stocks: List<Quote>): Int {
        if (backupKey.isBlank() || stocks.isEmpty()) return 0
        val batch = (0 until minOf(8, stocks.size)).map { stocks[(backupNext + it) % stocks.size] }
        backupNext = (backupNext + 8) % stocks.size
        val txt = withContext(Dispatchers.IO) { http("https://api.twelvedata.com/quote?symbol=" + batch.joinToString(",") { URLEncoder.encode(it.s.sym, "UTF-8") } + "&exchange=NSE&apikey=" + backupKey) } ?: return 0
        val root = try { JSONObject(txt) } catch (e: Exception) { return 0 }
        var n = 0
        for (q in batch) {
            val o = (if (batch.size == 1) root else root.optJSONObject(q.s.sym)) ?: continue
            if (o.optString("status") == "error") continue
            val px = o.optString("close").toDoubleOrNull() ?: continue
            if (px <= 0.0) continue
            val prev = o.optString("previous_close").toDoubleOrNull(); val hi = o.optString("high").toDoubleOrNull(); val lo = o.optString("low").toDoubleOrNull(); val vol = o.optString("volume").toLongOrNull()
            withContext(Dispatchers.Main) {
                q.ltp = px; if (prev != null && prev > 0) q.prevClose = prev
                if (hi != null) q.high = maxOf(hi, px); if (lo != null) q.low = minOf(lo, px)
                if (vol != null && vol > 0) q.volume = vol
                if (!q.live) q.bse = px
                q.live = true; q.asOf = System.currentTimeMillis()
            }
            n++
        }
        return n
    }

    private suspend fun refreshBse(q: Quote) {
        val c = withContext(Dispatchers.IO) { chart(q.s.sym + ".BO", "1d", "1d") } ?: return
        withContext(Dispatchers.Main) { q.bse = c.price }
    }

    fun start(scope: CoroutineScope) { scope.launch { loop() } }

    private suspend fun loop() {
        val stocks = Market.quotes.filter { !it.s.ipo }
        val all = stocks + Market.indices.map { it.q } + Market.vix
        val gate = Semaphore(4)
        var cycle = 0
        while (true) {
            val good = AtomicInteger(0)
            coroutineScope {
                all.map { q -> async { gate.withPermit { try { if (refresh(q)) good.incrementAndGet() } catch (e: CancellationException) { throw e } catch (e: Exception) { } } } }.awaitAll()
                if (cycle % 4 == 0 && good.get() > 0) stocks.map { q -> async { gate.withPermit { try { refreshBse(q) } catch (e: CancellationException) { throw e } catch (e: Exception) { } } } }.awaitAll()
                Unit
            }
            val backup = if (good.get() == 0) try { backupFeed(stocks) } catch (e: CancellationException) { throw e } catch (e: Exception) { 0 } else 0
            connected = good.get() > 0 || backup > 0
            status = when {
                backup > 0 -> if (Market.isOpen()) "LIVE · backup feed (slower refresh)" else "Market closed · last prices (backup feed)"
                good.get() == 0 && stocks.none { it.live } -> "Offline · showing simulated prices"
                good.get() == 0 -> "Reconnecting… showing last prices"
                Market.isOpen() -> "LIVE · NSE (≈15 min delayed)"
                else -> "Market closed · last session prices"
            }
            cycle++
            delay(if (backup > 0) 60_000L else if (Market.isOpen() || good.get() == 0) 15_000L else 60_000L)
        }
    }
}
