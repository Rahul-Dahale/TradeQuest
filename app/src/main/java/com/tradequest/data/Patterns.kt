package com.tradequest.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A pattern spotted on the chart. [key] links to the beginner lesson in the pattern library. bias: 1 bullish, -1 bearish, 0 neutral. */
data class Found(val key: String, val name: String, val bias: Int, val note: String)

/** Rule-based candlestick and chart-pattern finder (swing-pivot approach, in the spirit of stock-pattern). */
object Patterns {
    private class Piv(val i: Int, val v: Double)

    private fun pivots(c: List<Candle>, w: Int, high: Boolean): List<Piv> {
        val out = ArrayList<Piv>()
        for (i in w until c.size - w) {
            val v = if (high) c[i].h else c[i].l
            var ok = true
            for (k in i - w..i + w) { if (k == i) continue; val o = if (high) c[k].h else c[k].l; if (if (high) o > v else o < v) { ok = false; break } }
            if (ok && (out.isEmpty() || i - out.last().i > w)) out.add(Piv(i, v))
        }
        return out
    }

    fun detect(all: List<Candle>): List<Found> {
        if (all.size < 25) return emptyList()
        val c = all.takeLast(120); val n = c.size; val out = ArrayList<Found>()
        val k = c[n - 1]; val p = c[n - 2]; val q = c[n - 3]
        val avgR = c.takeLast(14).map { it.h - it.l }.average().coerceAtLeast(1e-9)
        fun body(x: Candle) = abs(x.c - x.o)
        fun rng(x: Candle) = x.h - x.l
        fun upper(x: Candle) = x.h - max(x.o, x.c)
        fun lower(x: Candle) = min(x.o, x.c) - x.l
        fun green(x: Candle) = x.c > x.o
        fun red(x: Candle) = x.c < x.o
        val down = c[n - 1].c < c[n - 6].c; val up = c[n - 1].c > c[n - 6].c

        // ---- candlestick patterns (on the newest candles) ----
        if (rng(k) >= .5 * avgR && body(k) <= .1 * rng(k)) out.add(Found("doji", "Doji", 0, "Open and close are almost equal: buyers and sellers are balanced. A turn may be near."))
        if (down && body(k) > 0 && lower(k) >= 2 * body(k) && upper(k) <= .25 * rng(k) && rng(k) >= .5 * avgR) out.add(Found("hammer", "Hammer", 1, "Sellers pushed price down but buyers pulled it back up after a fall."))
        if (up && body(k) > 0 && upper(k) >= 2 * body(k) && lower(k) <= .25 * rng(k) && rng(k) >= .5 * avgR) out.add(Found("shooting_star", "Shooting star", -1, "Buyers pushed price up but sellers hit it back down after a rise."))
        if (red(p) && green(k) && k.o <= p.c && k.c >= p.o && body(k) > body(p)) out.add(Found("bull_engulf", "Bullish engulfing", 1, "A green candle fully covers the red one before it: buyers took control."))
        if (green(p) && red(k) && k.o >= p.c && k.c <= p.o && body(k) > body(p)) out.add(Found("bear_engulf", "Bearish engulfing", -1, "A red candle fully covers the green one before it: sellers took control."))
        if (red(p) && green(k) && k.o > p.c && k.c < p.o && body(k) < body(p) * .6) out.add(Found("bull_harami", "Bullish harami", 1, "A small green candle sits inside a big red one: selling is slowing down."))
        if (green(p) && red(k) && k.o < p.c && k.c > p.o && body(k) < body(p) * .6) out.add(Found("bear_harami", "Bearish harami", -1, "A small red candle sits inside a big green one: buying is slowing down."))
        if (red(q) && body(q) > .6 * avgR && body(p) < .4 * body(q) && green(k) && k.c > (q.o + q.c) / 2) out.add(Found("morning_star", "Morning star", 1, "Big red, small indecision candle, then big green: a three-candle bottom signal."))
        if (green(q) && body(q) > .6 * avgR && body(p) < .4 * body(q) && red(k) && k.c < (q.o + q.c) / 2) out.add(Found("evening_star", "Evening star", -1, "Big green, small indecision candle, then big red: a three-candle top signal."))
        if (green(k) && green(p) && green(q) && k.c > p.c && p.c > q.c && p.o in q.o..q.c && k.o in p.o..p.c) out.add(Found("three_soldiers", "Three white soldiers", 1, "Three green candles in a row, each closing higher: steady buying."))
        if (red(k) && red(p) && red(q) && k.c < p.c && p.c < q.c && p.o in q.c..q.o && k.o in p.c..p.o) out.add(Found("three_crows", "Three black crows", -1, "Three red candles in a row, each closing lower: steady selling."))

        // ---- chart patterns from swing highs and lows ----
        val w = if (n >= 60) 3 else 2
        val hi = pivots(c, w, true); val lo = pivots(c, w, false); val px = k.c
        if (hi.size >= 2) {
            val a = hi[hi.size - 2]; val b = hi[hi.size - 1]; val tr = c.subList(a.i, b.i + 1).minOf { it.l }
            if (abs(a.v - b.v) / a.v < .015 && b.i - a.i >= 5 && (min(a.v, b.v) - tr) / a.v > .012 && px < min(a.v, b.v)) {
                val done = px < tr
                out.add(Found("double_top", if (done) "Double top (confirmed)" else "Double top (forming)", -1, "Price failed twice near ${"%.2f".format(max(a.v, b.v))}. " + if (done) "It has now broken below the middle low, which confirms the pattern." else "A break below ${"%.2f".format(tr)} would confirm it."))
            }
        }
        if (lo.size >= 2) {
            val a = lo[lo.size - 2]; val b = lo[lo.size - 1]; val pk = c.subList(a.i, b.i + 1).maxOf { it.h }
            if (abs(a.v - b.v) / a.v < .015 && b.i - a.i >= 5 && (pk - max(a.v, b.v)) / a.v > .012 && px > max(a.v, b.v)) {
                val done = px > pk
                out.add(Found("double_bottom", if (done) "Double bottom (confirmed)" else "Double bottom (forming)", 1, "Price held twice near ${"%.2f".format(min(a.v, b.v))}. " + if (done) "It has now broken above the middle high, which confirms the pattern." else "A break above ${"%.2f".format(pk)} would confirm it."))
            }
        }
        if (hi.size >= 3) {
            val a = hi[hi.size - 3]; val b = hi[hi.size - 2]; val d = hi[hi.size - 1]
            if (b.v > a.v * 1.01 && b.v > d.v * 1.01 && abs(a.v - d.v) / b.v < .03 && px < d.v) out.add(Found("head_shoulders", "Head and shoulders", -1, "Three peaks with the middle one highest: a classic top. A close below the neckline adds confirmation."))
        }
        if (lo.size >= 3) {
            val a = lo[lo.size - 3]; val b = lo[lo.size - 2]; val d = lo[lo.size - 1]
            if (b.v < a.v * .99 && b.v < d.v * .99 && abs(a.v - d.v) / b.v < .03 && px > d.v) out.add(Found("inv_head_shoulders", "Inverse head and shoulders", 1, "Three lows with the middle one lowest: a classic bottom. A close above the neckline adds confirmation."))
        }
        if (hi.size >= 3 && lo.size >= 3) {
            val dH = (hi.last().v - hi[hi.size - 3].v) / hi[hi.size - 3].v; val dL = (lo.last().v - lo[lo.size - 3].v) / lo[lo.size - 3].v
            when {
                abs(dH) < .008 && dL > .012 -> out.add(Found("asc_triangle", "Ascending triangle", 1, "A flat ceiling with rising lows: buyers keep pushing up. Breakouts usually go up."))
                abs(dL) < .008 && dH < -.012 -> out.add(Found("desc_triangle", "Descending triangle", -1, "A flat floor with falling highs: sellers keep pushing down. Breakdowns usually go down."))
                dH < -.008 && dL > .008 -> out.add(Found("sym_triangle", "Symmetrical triangle", 0, "Highs falling and lows rising: price is squeezing. A big move out of the squeeze is coming, direction unknown."))
                dH > .008 && dL > .008 && dL > dH * 1.2 -> out.add(Found("rising_wedge", "Rising wedge", -1, "Price rises but the range narrows: the rally is tiring. Often ends with a drop."))
                dH < -.008 && dL < -.008 && dH < dL * 1.2 -> out.add(Found("falling_wedge", "Falling wedge", 1, "Price falls but the range narrows: the selling is tiring. Often ends with a rise."))
            }
            val hh = hi.last().v > hi[hi.size - 2].v; val hl = lo.last().v > lo[lo.size - 2].v
            if (hh && hl) out.add(Found("uptrend", "Uptrend", 1, "Higher highs and higher lows: the classic definition of an uptrend. Trade with it."))
            if (!hh && !hl) out.add(Found("downtrend", "Downtrend", -1, "Lower highs and lower lows: the classic definition of a downtrend. Avoid fighting it."))
        }
        val prevHigh = c.subList(n - 21, n - 1).maxOf { it.h }; val prevLow = c.subList(n - 21, n - 1).minOf { it.l }
        if (k.c > prevHigh) out.add(Found("breakout", "Breakout", 1, "Price closed above the highest high of the last 20 candles. Check volume: real breakouts come with a volume jump."))
        if (k.c < prevLow) out.add(Found("breakdown", "Breakdown", -1, "Price closed below the lowest low of the last 20 candles. Check volume to see if sellers mean it."))
        lo.lastOrNull { it.v < px && (px - it.v) / px < .01 }?.let { out.add(Found("support", "Sitting on support", 1, "Price is within 1% above a recent swing low (${"%.2f".format(it.v)}), a level where buyers stepped in before.")) }
        hi.lastOrNull { it.v > px && (it.v - px) / px < .01 }?.let { out.add(Found("resistance", "Near resistance", -1, "Price is within 1% below a recent swing high (${"%.2f".format(it.v)}), a level where sellers appeared before.")) }
        return out.distinctBy { it.key }
    }
}
