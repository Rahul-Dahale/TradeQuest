package com.tradequest.data

import kotlin.math.*

/** Tomorrow's volatility outlook. probBig = chance the next day's range is more than 1.2x this stock's normal range. */
data class VolSignal(val ok: Boolean, val probBig: Double = 0.0, val level: String = "", val atrPct: Double = 0.0, val normalPct: Double = 0.0)

/** Breakout watch. distAtr = how many ATRs the close is below the prior 20-day high (negative = already above it). */
data class BreakoutSignal(val ok: Boolean, val level: Double = 0.0, val distAtr: Double = 0.0, val probSoon: Double = 0.0, val brokeToday: Boolean = false)

/**
 * Signals trained offline (see ml/ in the project) on about 245,000 daily bars: 54 Nifty stocks 2000-2022 plus 122 NSE indices 2026.
 * Honest results on data the model had not seen: big-move days are ranked with AUC 0.66-0.70 (top 20 pct of calls were big days 58 pct of the time vs 35 pct overall);
 * breakout setups follow a simple distance-to-high table (top bucket 56-66 pct vs 21 pct base rate). Next-day DIRECTION showed no edge (about 50 pct).
 */
object Signals {
    private val MEAN = doubleArrayOf(1.218944, 1.006807, 0.997907, 0.495615, 0.854752, 0.158487, 1.015666, 0.833646, 1.651471, 3.844438)
    private val SCALE = doubleArrayOf(0.379954, 0.254293, 0.476948, 0.30291, 0.336452, 0.365197, 0.686368, 1.251261, 1.757319, 3.897161)
    private val COEF = doubleArrayOf(-0.050276, 0.248048, 0.317657, 0.215969, -0.045182, 0.032592, 0.044087, -0.035214, 0.0844, 0.105022)
    private const val B0 = -0.606241
    private val BIN = doubleArrayOf(0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.0, 5.0)
    private val BPROB = doubleArrayOf(0.61, 0.56, 0.48, 0.4, 0.29, 0.19, 0.09, 0.02, 0.0)
    const val MIN_BARS = 150

    fun analyze(c: List<Candle>): Pair<VolSignal, BreakoutSignal> {
        val no = VolSignal(false) to BreakoutSignal(false)
        val n = c.size; if (n < MIN_BARS) return no
        val tr = DoubleArray(n); var atr = 0.0
        for (i in 0 until n) {
            val pc = if (i == 0) c[0].c else c[i - 1].c
            tr[i] = max(c[i].h - c[i].l, max(abs(c[i].h - pc), abs(c[i].l - pc)))
            atr = if (i == 0) tr[0] else atr * 13.0 / 14.0 + tr[i] / 14.0
        }
        val t = n - 1; val px = c[t].c; if (px <= 0 || atr <= 0) return no
        fun mean(a: DoubleArray, from: Int, to: Int): Double { var s = 0.0; for (i in from..to) s += a[i]; return s / (to - from + 1) }
        // Bollinger width percentile over the last 120 bars
        val bbw = DoubleArray(120)
        for (k in 0 until 120) {
            val e = t - 119 + k; var m = 0.0; for (i in e - 19..e) m += c[i].c; m /= 20
            var v = 0.0; for (i in e - 19..e) v += (c[i].c - m).pow(2); bbw[k] = 4 * sqrt(v / 20) / m * 100
        }
        val bbwPct = bbw.count { it <= bbw[119] } / 120.0
        fun retStd(len: Int): Double {
            val r = DoubleArray(len) { j -> val i = t - len + 1 + j; c[i].c / c[i - 1].c - 1 }
            val m = r.average(); return sqrt(r.sumOf { (it - m).pow(2) } / len)
        }
        val s20 = retStd(20); val rvr = if (s20 > 0) retStd(5) / s20 else 1.0
        var trMin7 = Double.MAX_VALUE; for (i in t - 6..t) trMin7 = min(trMin7, tr[i])
        val va = c.subList(t - 19, t + 1).map { it.v }.average()
        val volr = if (va > 0) (c[t].v / va).coerceIn(0.0, 5.0) else 1.0
        val x = doubleArrayOf(
            ln(atr / px * 100), mean(tr, t - 4, t) / mean(tr, t - 19, t), tr[t] / atr, bbwPct, rvr,
            if (tr[t] <= trMin7) 1.0 else 0.0, volr, abs(c[t].o / c[t - 1].c - 1) * 100, abs(px / c[t - 1].c - 1) * 100, abs(px / c[t - 5].c - 1) * 100
        )
        var z = B0; for (j in x.indices) z += COEF[j] * ((x[j] - MEAN[j]) / SCALE[j]).coerceIn(-4.0, 4.0)
        val p = 1 / (1 + exp(-z))
        val level = when { p >= .50 -> "Bigger-than-normal move likely"; p >= .33 -> "About a normal day"; else -> "Quiet day likely" }
        val normal = tr.sliceArray(t - 59..t).sorted().let { (it[29] + it[30]) / 2 } / px * 100
        val vol = VolSignal(true, p, level, atr / px * 100, normal)
        var ph = Double.NEGATIVE_INFINITY; for (i in t - 20..t - 1) ph = max(ph, c[i].h)
        val dist = (ph - px) / atr
        var bi = BIN.size; for (i in BIN.indices) if (dist <= BIN[i]) { bi = i; break }
        return vol to BreakoutSignal(true, ph, dist, BPROB[bi], px > ph)
    }

    /** Breakout watch against the live price, using only COMPLETED daily bars for the 20-day high and ATR. */
    fun breakoutLive(done: List<Candle>, price: Double): BreakoutSignal {
        val n = done.size; if (n < 30 || price <= 0) return BreakoutSignal(false)
        var atr = 0.0
        for (i in 0 until n) {
            val pc = if (i == 0) done[0].c else done[i - 1].c
            val tr = max(done[i].h - done[i].l, max(abs(done[i].h - pc), abs(done[i].l - pc)))
            atr = if (i == 0) tr else atr * 13.0 / 14.0 + tr / 14.0
        }
        if (atr <= 0) return BreakoutSignal(false)
        var ph = Double.NEGATIVE_INFINITY; for (i in n - 20 until n) ph = max(ph, done[i].h)
        val dist = (ph - price) / atr
        var bi = BIN.size; for (i in BIN.indices) if (dist <= BIN[i]) { bi = i; break }
        return BreakoutSignal(true, ph, dist, BPROB[bi], price > ph)
    }
}
