package com.tradequest.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Standard chart indicators, so the chart behaves like a real trading chart. */
object Ind {
    fun sma(c: List<Double>, n: Int): List<Double?> = c.indices.map { i -> if (i < n - 1) null else c.subList(i - n + 1, i + 1).average() }

    fun ema(c: List<Double>, n: Int): List<Double?> {
        val out = ArrayList<Double?>(); val k = 2.0 / (n + 1); var e = 0.0
        for (i in c.indices) {
            when { i < n - 1 -> out.add(null); i == n - 1 -> { e = c.subList(0, n).average(); out.add(e) }; else -> { e = c[i] * k + e * (1 - k); out.add(e) } }
        }
        return out
    }

    /** Wilder's RSI. */
    fun rsi(c: List<Double>, n: Int = 14): List<Double?> {
        val out = MutableList<Double?>(c.size) { null }
        if (c.size <= n) return out
        var ag = 0.0; var al = 0.0
        for (i in 1..n) { val d = c[i] - c[i - 1]; if (d > 0) ag += d else al -= d }
        ag /= n; al /= n
        out[n] = if (al == 0.0) 100.0 else 100 - 100 / (1 + ag / al)
        for (i in n + 1 until c.size) {
            val d = c[i] - c[i - 1]
            ag = (ag * (n - 1) + max(d, 0.0)) / n; al = (al * (n - 1) + max(-d, 0.0)) / n
            out[i] = if (al == 0.0) 100.0 else 100 - 100 / (1 + ag / al)
        }
        return out
    }

    /** Bollinger bands: middle, upper, lower. */
    fun boll(c: List<Double>, n: Int = 20, k: Double = 2.0): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val mid = sma(c, n)
        val up = ArrayList<Double?>(); val lo = ArrayList<Double?>()
        c.indices.forEach { i -> val m = mid[i]
            if (m == null) { up.add(null); lo.add(null) } else { val sd = sqrt(c.subList(i - n + 1, i + 1).sumOf { (it - m) * (it - m) } / n); up.add(m + k * sd); lo.add(m - k * sd) } }
        return Triple(mid, up, lo)
    }

    /** MACD (12, 26, 9): macd line, signal line, histogram. */
    fun macd(c: List<Double>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val e12 = ema(c, 12); val e26 = ema(c, 26)
        val line = c.indices.map { i -> val a = e12[i]; val b = e26[i]; if (a != null && b != null) a - b else null }
        val start = line.indexOfFirst { it != null }
        val sig = MutableList<Double?>(c.size) { null }
        if (start >= 0) { val vals = line.drop(start).map { it!! }; val s = ema(vals, 9); s.forEachIndexed { j, v -> sig[start + j] = v } }
        val hist = c.indices.map { i -> val a = line[i]; val b = sig[i]; if (a != null && b != null) a - b else null }
        return Triple(line, sig, hist)
    }

    /** Merges candles into bigger ones (for 5m / 15m), counting from the newest candle. */
    fun aggregate(c: List<Candle>, k: Int): List<Candle> {
        if (k <= 1 || c.isEmpty()) return c
        val out = ArrayList<Candle>(); var i = c.size
        while (i > 0) { val s = max(0, i - k); val g = c.subList(s, i); out.add(Candle(g.first().o, g.maxOf { it.h }, g.minOf { it.l }, g.last().c, g.sumOf { it.v })); i = s }
        out.reverse(); return out
    }

    /** Plain-language signals. sentiment: 1 bullish, -1 bearish, 0 neutral. */
    fun signals(c: List<Candle>): List<Pair<String, Int>> {
        if (c.size < 30) return listOf("Collecting more price history…" to 0)
        val cl = c.map { it.c }; val last = cl.last(); val out = ArrayList<Pair<String, Int>>()
        val s20 = sma(cl, 20); val s5 = sma(cl, 5)
        s20.last()?.let { out.add(if (last > it) "Price is above its 20-candle average, so the short-term trend is up." to 1 else "Price is below its 20-candle average, so the short-term trend is down." to -1) }
        val cross = (0..2).firstOrNull { k -> val i = cl.size - 1 - k; val a = s5[i]; val b = s20[i]; val pa = s5[i - 1]; val pb = s20[i - 1]; a != null && b != null && pa != null && pb != null && ((a > b && pa <= pb) || (a < b && pa >= pb)) }
        if (cross != null) { val i = cl.size - 1 - cross; out.add(if (s5[i]!! > s20[i]!!) "The 5-candle average just crossed above the 20-candle average. Traders call this a bullish crossover." to 1 else "The 5-candle average just crossed below the 20-candle average. Traders call this a bearish crossover." to -1) }
        rsi(cl).last()?.let { r -> out.add(when { r < 30 -> "RSI is ${"%.0f".format(r)}: oversold. Price has fallen fast and may bounce." to 1; r > 70 -> "RSI is ${"%.0f".format(r)}: overbought. Price has risen fast and may pull back." to -1; else -> "RSI is ${"%.0f".format(r)}: neutral momentum." to 0 }) }
        val m = macd(cl); val h = m.third.last(); val ph = m.third[cl.size - 2]
        if (h != null && ph != null) out.add(if (h > 0 && ph <= 0) "MACD just turned positive: momentum is shifting up." to 1 else if (h < 0 && ph >= 0) "MACD just turned negative: momentum is shifting down." to -1 else if (h > 0) "MACD is above its signal line: buyers have the momentum." to 1 else "MACD is below its signal line: sellers have the momentum." to -1)
        val b = boll(cl); val u = b.second.last(); val l = b.third.last()
        if (u != null && l != null) { if (last > u) out.add("Price is above the upper Bollinger band: stretched high, a pullback is common." to -1) else if (last < l) out.add("Price is below the lower Bollinger band: stretched low, a bounce is common." to 1) }
        val avgV = c.takeLast(21).dropLast(1).map { it.v }.average()
        if (avgV > 0 && c.last().v > avgV * 1.5) out.add("Volume is much higher than usual, so this move has strong participation." to 0)
        return out
    }
}
