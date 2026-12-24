package com.tradequest.data

import kotlin.math.*

/** Result of one prediction run. [acc] is measured on data the model never saw while training (walk-forward test). */
data class Prediction(
    val label: String, val ok: Boolean, val note: String = "",
    val probUp: Double = .5, val verdict: String = "WAIT", val last: Double = 0.0,
    val target: Double = 0.0, val stop: Double = 0.0, val lo: Double = 0.0, val hi: Double = 0.0,
    val acc: Double = 0.0, val n: Int = 0, val baseAcc: Double = 0.0, val strongAcc: Double = 0.0, val strongN: Int = 0,
    val reasons: List<Pair<String, Int>> = emptyList()
) { val strong get() = abs(probUp - .5) >= .10 }

/**
 * Direction predictor. Two models vote: a logistic regression trained on-device and a nearest-neighbour
 * "similar past situations" model (idea borrowed from the pattern-matching repos). Features are standard
 * indicators (returns, RSI, MACD, moving-average distance, Bollinger %B, volume, ATR, candle shape).
 * It is back-tested honestly: trained on the first 70% of history, scored on the unseen last 30%.
 */
object Predictor {
    private const val D = 15
    private const val MIN_I = 50

    private class Feat(val c: List<Candle>) {
        val cl = c.map { it.c }
        val rsi = Ind.rsi(cl); val mac = Ind.macd(cl).third
        val s10 = Ind.sma(cl, 10); val s20 = Ind.sma(cl, 20); val s50 = Ind.sma(cl, 50)
        val bb = Ind.boll(cl)
        val atr = DoubleArray(c.size)
        val vAvg = DoubleArray(c.size)
        init {
            var a = 0.0
            for (i in c.indices) {
                val tr = if (i == 0) c[i].h - c[i].l else max(c[i].h - c[i].l, max(abs(c[i].h - c[i - 1].c), abs(c[i].l - c[i - 1].c)))
                a = if (i < 14) (a * i + tr) / (i + 1) else (a * 13 + tr) / 14
                atr[i] = a
                vAvg[i] = if (i < 20) c.subList(0, i + 1).map { it.v }.average() else c.subList(i - 19, i + 1).map { it.v }.average()
            }
        }
        fun at(i: Int): DoubleArray? {
            if (i < MIN_I || i >= c.size) return null
            val r = rsi[i]; val m = mac[i]; val a = s10[i]; val b = s20[i]; val d = s50[i]; val up = bb.second[i]; val lo = bb.third[i]
            if (r == null || m == null || a == null || b == null || d == null || up == null || lo == null) return null
            val p = cl[i]; if (p <= 0) return null
            fun ret(k: Int) = (p / cl[i - k] - 1) * 100
            val hh = c.subList(i - 19, i + 1).maxOf { it.h }; val ll = c.subList(i - 19, i + 1).minOf { it.l }
            val k = c[i]; val rg = k.h - k.l
            return doubleArrayOf(
                ret(1), ret(2), ret(3), ret(5), ret(10),
                r / 100 - .5, m / p * 100, (p / a - 1) * 100, (p / b - 1) * 100, (p / d - 1) * 100,
                if (up > lo) (p - lo) / (up - lo) - .5 else 0.0,
                if (vAvg[i] > 0) (k.v / vAvg[i] - 1).coerceIn(-1.0, 3.0) else 0.0,
                atr[i] / p * 100, if (rg > 0) (k.c - k.o) / rg else 0.0, if (hh > ll) (p - ll) / (hh - ll) - .5 else 0.0
            )
        }
    }

    private class Model(val mu: DoubleArray, val sd: DoubleArray, val w: DoubleArray, val xs: List<DoubleArray>, val ys: IntArray)

    private fun norm(x: DoubleArray, mu: DoubleArray, sd: DoubleArray) = DoubleArray(D) { ((x[it] - mu[it]) / sd[it]).coerceIn(-4.0, 4.0) }
    private fun sigmoid(z: Double) = 1 / (1 + exp(-z.coerceIn(-30.0, 30.0)))

    private fun train(raw: List<DoubleArray>, y: IntArray): Model {
        val n = raw.size
        val mu = DoubleArray(D) { j -> raw.sumOf { it[j] } / n }
        val sd = DoubleArray(D) { j -> sqrt(raw.sumOf { (it[j] - mu[j]).pow(2) } / n).let { if (it < 1e-9) 1.0 else it } }
        val xs = raw.map { norm(it, mu, sd) }
        val w = DoubleArray(D + 1)
        repeat(300) {
            val g = DoubleArray(D + 1)
            for (i in 0 until n) {
                var z = w[D]; for (j in 0 until D) z += w[j] * xs[i][j]
                val e = sigmoid(z) - y[i]
                for (j in 0 until D) g[j] += e * xs[i][j]; g[D] += e
            }
            for (j in 0..D) w[j] -= .3 * (g[j] / n + (if (j < D) .02 * w[j] else 0.0))
        }
        return Model(mu, sd, w, xs, y)
    }

    private fun prob(m: Model, raw: DoubleArray): Double {
        val x = norm(raw, m.mu, m.sd)
        var z = m.w[D]; for (j in 0 until D) z += m.w[j] * x[j]
        val pl = sigmoid(z)
        // nearest neighbours: what happened after the 25 most similar past situations
        val k = min(25, m.xs.size)
        val dist = DoubleArray(m.xs.size) { i -> var s = 0.0; for (j in 0 until D) { val d = x[j] - m.xs[i][j]; s += d * d }; s }
        val idx = dist.indices.sortedBy { dist[it] }.take(k)
        val pk = (idx.sumOf { m.ys[it] } + 1.0) / (k + 2.0)
        return .5 * pl + .5 * pk
    }

    /** horizon = how many candles ahead to predict. Returns ok=false (with a note) if there is not enough history. */
    fun analyze(c: List<Candle>, horizon: Int, label: String): Prediction {
        if (c.size < MIN_I + horizon + 160) return Prediction(label, false, "Not enough price history yet (need ${MIN_I + horizon + 160} candles, have ${c.size}).")
        val f = Feat(c)
        val idx = ArrayList<Int>(); val raw = ArrayList<DoubleArray>(); val y = ArrayList<Int>()
        val gapMs = if (c.last().t > 0) (c.last().t - c[c.size - 2].t).coerceAtLeast(1L) * horizon * 3 else 0L
        for (i in MIN_I until c.size - horizon) {
            if (gapMs > 0 && c[i + horizon].t - c[i].t > gapMs) continue   // skip samples that jump over a night or weekend
            val x = f.at(i) ?: continue
            idx.add(i); raw.add(x); y.add(if (c[i + horizon].c > c[i].c) 1 else 0)
        }
        if (raw.size < 120) return Prediction(label, false, "Not enough usable history to test the model.")
        // ---- honest walk-forward test: train on the first 70%, score on the unseen last 30% ----
        val cut = (raw.size * .7).toInt()
        val trainEnd = idx.indexOfLast { it <= idx[cut] - horizon }.coerceAtLeast(40)   // no overlap between train labels and test period
        val m1 = train(raw.subList(0, trainEnd + 1), y.subList(0, trainEnd + 1).toIntArray())
        var hit = 0; var tot = 0; var sHit = 0; var sTot = 0; var ups = 0
        for (t in cut until raw.size) {
            val p = prob(m1, raw[t]); val pred = if (p >= .5) 1 else 0
            tot++; if (pred == y[t]) hit++; if (y[t] == 1) ups++
            if (abs(p - .5) >= .10) { sTot++; if (pred == y[t]) sHit++ }
        }
        // ---- final model on all history, predict the next move ----
        val m2 = train(raw, y.toIntArray())
        val last = c.size - 1; val xNow = f.at(last) ?: return Prediction(label, false, "Indicators are still warming up.")
        val p = prob(m2, xNow)
        val verdict = when { p >= .55 -> "BUY"; p <= .45 -> "SELL"; else -> "WAIT" }
        val px = c[last].c; val a = f.atr[last] * sqrt(horizon.toDouble()); val dir = if (p >= .5) 1 else -1
        return Prediction(label, true, "", p, verdict, px, px + dir * 1.5 * a, px - dir * 1.0 * a, px - a, px + a,
            hit.toDouble() / tot, tot, ups.toDouble() / tot, if (sTot > 0) sHit.toDouble() / sTot else 0.0, sTot, reasons(f, last))
    }

    private fun reasons(f: Feat, i: Int): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>(); val p = f.cl[i]
        f.s20[i]?.let { out.add((if (p > it) "Price is above its 20-candle average (uptrend)" else "Price is below its 20-candle average (downtrend)") to if (p > it) 1 else -1) }
        f.s50[i]?.let { out.add((if (p > it) "Price is above its 50-candle average (bigger trend up)" else "Price is below its 50-candle average (bigger trend down)") to if (p > it) 1 else -1) }
        f.rsi[i]?.let { r -> out.add(when { r < 30 -> "RSI ${r.roundToInt()}: oversold, a bounce is likely" to 1; r > 70 -> "RSI ${r.roundToInt()}: overbought, a pullback is likely" to -1; else -> "RSI ${r.roundToInt()}: neutral" to 0 }) }
        f.mac[i]?.let { out.add((if (it > 0) "MACD is positive: buyers have momentum" else "MACD is negative: sellers have momentum") to if (it > 0) 1 else -1) }
        val u = f.bb.second[i]; val l = f.bb.third[i]
        if (u != null && l != null) { if (p > u) out.add("Price is above the upper Bollinger band: stretched" to -1) else if (p < l) out.add("Price is below the lower Bollinger band: stretched" to 1) }
        if (f.vAvg[i] > 0 && f.c[i].v > 1.5 * f.vAvg[i]) out.add("Volume is much higher than usual" to 0)
        return out
    }
}
