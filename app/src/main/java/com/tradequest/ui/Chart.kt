@file:OptIn(ExperimentalMaterial3Api::class)
package com.tradequest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.Candle
import com.tradequest.data.Ind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ChartType { LINE, AREA, CANDLE, BARS }

private val BLUE = Color(0xFF2563EB); private val AMBER = Color(0xFFF59E0B); private val PURPLE = Color(0xFF0E7490)

/**
 * A trading-style chart: candlesticks, moving averages, Bollinger bands, volume, RSI, MACD,
 * 1 / 5 / 15 candle timeframes, touch-to-read prices, and plain-language signals.
 */
@Composable
fun StockChart(candles: List<Candle>, up: Boolean, daily: List<Candle> = emptyList()) {
    var tf by remember { mutableIntStateOf(1) }
    var ct by remember { mutableStateOf(ChartType.CANDLE) }
    var sma by remember { mutableStateOf(true) }; var ema by remember { mutableStateOf(false) }; var bb by remember { mutableStateOf(false) }
    var vol by remember { mutableStateOf(true) }; var rsiOn by remember { mutableStateOf(false) }; var macdOn by remember { mutableStateOf(false) }
    var guide by remember { mutableStateOf(false) }
    var ci by remember { mutableStateOf<Int?>(null) }
    var zoom by remember { mutableIntStateOf(60) }; var back by remember { mutableIntStateOf(0) }
    val all = if (tf == 0) daily else Ind.aggregate(candles, tf)
    Chips(if (daily.size >= 30) listOf(1, 5, 15, 0) else listOf(1, 5, 15), tf, { if (it == 0) "1D" else "${it}m" }) { tf = it; ci = null; zoom = 60; back = 0 }
    if (daily.size >= 30) Chips(listOf(22, 66, 110), if (tf == 0) zoom else 0, { "${it / 22}M" }) { tf = 0; zoom = it; back = 0; ci = null }
    Chips(ChartType.values().toList(), ct, { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }) { ct = it }
    LazyRow(contentPadding = PaddingValues(16.dp, 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("SMA 20", "EMA 9", "Bollinger", "Volume", "RSI", "MACD")) { k ->
            val on = when (k) { "SMA 20" -> sma; "EMA 9" -> ema; "Bollinger" -> bb; "Volume" -> vol; "RSI" -> rsiOn; else -> macdOn }
            FilterChip(selected = on, onClick = { when (k) { "SMA 20" -> sma = !sma; "EMA 9" -> ema = !ema; "Bollinger" -> bb = !bb; "Volume" -> vol = !vol; "RSI" -> rsiOn = !rsiOn; else -> macdOn = !macdOn } }, label = { Text(k) })
        }
    }
    if (all.size < 5) { Empty("Loading chart…"); return }
    val n = zoom.coerceIn(minOf(15, all.size), all.size); val shift = back.coerceIn(0, all.size - n); val off = all.size - n - shift
    val cs = all.subList(off, off + n)
    fun time(t: Long) = if (t <= 0) "" else java.text.SimpleDateFormat(if (tf == 0) "dd MMM" else "dd MMM HH:mm", java.util.Locale.ENGLISH)
        .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata") }.format(java.util.Date(t))
    val closes = all.map { it.c }
    val s20 = Ind.sma(closes, 20); val e9 = Ind.ema(closes, 9); val bands = Ind.boll(closes); val rs = Ind.rsi(closes); val mc = Ind.macd(closes)
    val idx = (ci ?: (n - 1)).coerceIn(0, n - 1); val c = cs[idx]
    val col = if (up) Up else Dn
    var mn = cs.minOf { it.l }; var mx = cs.maxOf { it.h }
    if (bb) for (i in 0 until n) { bands.second[off + i]?.let { mx = max(mx, it) }; bands.third[off + i]?.let { mn = min(mn, it) } }
    val r = if (mx - mn > 0) mx - mn else 1.0

    Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween) {
        Text("O ${fm(c.o)}", fontSize = 12.sp); Text("H ${fm(c.h)}", fontSize = 12.sp); Text("L ${fm(c.l)}", fontSize = 12.sp); Text("C ${fm(c.c)}", fontSize = 12.sp, color = pc(c.c - c.o))
    }
    Text(buildString {
        if (sma) s20[off + idx]?.let { append("SMA20 ${fm(it)}  ") }; if (ema) e9[off + idx]?.let { append("EMA9 ${fm(it)}  ") }
        if (rsiOn) rs[off + idx]?.let { append("RSI ${fm(it, 1)}  ") }; if (vol) append("Vol ${fm(c.v, 0)}")
    }, fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))

    Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ zoom = (n * 2 / 3).coerceAtLeast(15); ci = null }) { Text("Zoom +") }
        TextButton({ zoom = n * 3 / 2; ci = null }) { Text("Zoom −") }
        TextButton({ back = shift + n / 3; ci = null }) { Text("◀ Older") }
        TextButton({ back = (shift - n / 3).coerceAtLeast(0); ci = null }) { Text("Newer ▶") }
    }
    Text(time(c.t), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
    Row(Modifier.fillMaxWidth().padding(8.dp)) {
        Canvas(Modifier.weight(1f).height(250.dp)
            .pointerInput(n, tf) { detectTapGestures { ci = (it.x / size.width * n).toInt() } }
            .pointerInput(n, tf) { detectDragGestures { ch, _ -> ci = (ch.position.x / size.width * n).toInt() } }) {
            val w = size.width / n
            fun y(v: Double) = (size.height * (1 - (v - mn) / r)).toFloat()
            fun x(i: Int) = i * w + w / 2
            fun line(v: List<Double?>, color: Color, sw: Float) {
                val p = Path(); var started = false
                for (i in 0 until n) { val t = v[off + i] ?: continue; if (!started) { p.moveTo(x(i), y(t)); started = true } else p.lineTo(x(i), y(t)) }
                if (started) drawPath(p, color, style = Stroke(sw))
            }
            for (g in 0..4) drawLine(Color.LightGray.copy(alpha = .5f), Offset(0f, size.height * g / 4), Offset(size.width, size.height * g / 4), 1f)
            if (bb) { line(bands.second, Color(0xFF94A3B8), 2f); line(bands.third, Color(0xFF94A3B8), 2f); line(bands.first, Color(0xFF94A3B8).copy(alpha = .6f), 2f) }
            when (ct) {
                ChartType.LINE, ChartType.AREA -> {
                    val p = Path(); cs.forEachIndexed { i, k -> if (i == 0) p.moveTo(x(0), y(k.c)) else p.lineTo(x(i), y(k.c)) }
                    if (ct == ChartType.AREA) { val a = Path().apply { addPath(p); lineTo(x(n - 1), size.height); lineTo(x(0), size.height); close() }; drawPath(a, col.copy(alpha = .15f)) }
                    drawPath(p, col, style = Stroke(4f))
                }
                ChartType.CANDLE -> cs.forEachIndexed { i, k -> val kc = if (k.c >= k.o) Up else Dn
                    drawLine(kc, Offset(x(i), y(k.h)), Offset(x(i), y(k.l)), 2f)
                    drawRect(kc, Offset(x(i) - w * .3f, y(max(k.o, k.c))), Size(w * .6f, max(2f, abs(y(k.o) - y(k.c))))) }
                ChartType.BARS -> cs.forEachIndexed { i, k -> val kc = if (k.c >= k.o) Up else Dn
                    drawLine(kc, Offset(x(i), y(k.h)), Offset(x(i), y(k.l)), 3f)
                    drawLine(kc, Offset(x(i) - w * .3f, y(k.o)), Offset(x(i), y(k.o)), 3f); drawLine(kc, Offset(x(i), y(k.c)), Offset(x(i) + w * .3f, y(k.c)), 3f) }
            }
            if (sma) line(s20, BLUE, 3f)
            if (ema) line(e9, AMBER, 3f)
            ci?.let { val xi = x(it.coerceIn(0, n - 1)); drawLine(Color.Gray, Offset(xi, 0f), Offset(xi, size.height), 2f) }
        }
        Column(Modifier.height(250.dp).padding(start = 4.dp), Arrangement.SpaceBetween) { for (g in 4 downTo 0) Text(fm(mn + r * g / 4), fontSize = 9.sp, color = Color.Gray) }
    }

    Row(Modifier.fillMaxWidth().padding(8.dp, 0.dp, 44.dp, 4.dp), Arrangement.SpaceBetween) {
        listOf(0, n / 2, n - 1).forEach { Text(time(cs[it].t), fontSize = 9.sp, color = Color.Gray) }
    }
    if (vol) {
        Text("Volume", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(start = 16.dp))
        Canvas(Modifier.fillMaxWidth().padding(8.dp, 0.dp, 44.dp, 0.dp).height(56.dp)) {
            val w = size.width / n; val mv = max(1.0, cs.maxOf { it.v })
            cs.forEachIndexed { i, k -> val h = (size.height * (k.v / mv)).toFloat(); drawRect((if (k.c >= k.o) Up else Dn).copy(alpha = .7f), Offset(i * w + w * .15f, size.height - h), Size(w * .7f, h)) }
            ci?.let { val xi = it.coerceIn(0, n - 1) * w + w / 2; drawLine(Color.Gray, Offset(xi, 0f), Offset(xi, size.height), 2f) }
        }
    }
    if (rsiOn) {
        Text("RSI (14) · above 70 is overbought, below 30 is oversold", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
        Canvas(Modifier.fillMaxWidth().padding(8.dp, 0.dp, 44.dp, 0.dp).height(80.dp)) {
            val w = size.width / n
            fun y(v: Double) = (size.height * (1 - v / 100)).toFloat()
            drawLine(Dn.copy(alpha = .5f), Offset(0f, y(70.0)), Offset(size.width, y(70.0)), 2f); drawLine(Up.copy(alpha = .5f), Offset(0f, y(30.0)), Offset(size.width, y(30.0)), 2f)
            val p = Path(); var st = false
            for (i in 0 until n) { val t = rs[off + i] ?: continue; if (!st) { p.moveTo(i * w + w / 2, y(t)); st = true } else p.lineTo(i * w + w / 2, y(t)) }
            if (st) drawPath(p, PURPLE, style = Stroke(3f))
            ci?.let { val xi = it.coerceIn(0, n - 1) * w + w / 2; drawLine(Color.Gray, Offset(xi, 0f), Offset(xi, size.height), 2f) }
        }
    }
    if (macdOn) {
        Text("MACD (12, 26, 9) · bars above zero mean upward momentum", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
        Canvas(Modifier.fillMaxWidth().padding(8.dp, 0.dp, 44.dp, 0.dp).height(80.dp)) {
            val w = size.width / n
            var m = 1e-9; for (i in 0 until n) { listOf(mc.first[off + i], mc.second[off + i], mc.third[off + i]).forEach { v -> if (v != null) m = max(m, abs(v)) } }
            fun y(v: Double) = (size.height / 2 * (1 - v / m)).toFloat()
            drawLine(Color.LightGray, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
            for (i in 0 until n) { val h = mc.third[off + i] ?: continue; drawRect((if (h >= 0) Up else Dn).copy(alpha = .6f), Offset(i * w + w * .2f, min(y(h), size.height / 2)), Size(w * .6f, abs(y(h) - size.height / 2))) }
            fun line(v: List<Double?>, color: Color) { val p = Path(); var st = false; for (i in 0 until n) { val t = v[off + i] ?: continue; if (!st) { p.moveTo(i * w + w / 2, y(t)); st = true } else p.lineTo(i * w + w / 2, y(t)) }; if (st) drawPath(p, color, style = Stroke(3f)) }
            line(mc.first, BLUE); line(mc.second, AMBER)
            ci?.let { val xi = it.coerceIn(0, n - 1) * w + w / 2; drawLine(Color.Gray, Offset(xi, 0f), Offset(xi, size.height), 2f) }
        }
    }
    Text("Touch or drag on the chart to read prices", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(16.dp, 4.dp))

    SectionTitle("What the chart is saying")
    Panel {
        Ind.signals(all).forEach { (t, s) ->
            Row(Modifier.padding(14.dp, 6.dp)) {
                Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(when (s) { 1 -> Up; -1 -> Dn; else -> Color.Gray }))
                Spacer(Modifier.width(10.dp)); Text(t, fontSize = 13.sp)
            }
        }
        Text("Signals explain what indicators show. They are for learning, not advice.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(14.dp, 4.dp, 14.dp, 8.dp))
    }
    OddsPanel(all)
    PatternsPanel(all)
    TextButton({ guide = !guide }, Modifier.padding(horizontal = 8.dp)) { Text(if (guide) "Hide strategy guide" else "How to use these indicators") }
    if (guide) Panel { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Candles: each candle shows the open, high, low and close for one period. Green means price closed higher, red means lower.", fontSize = 13.sp)
        Text("SMA / EMA: moving averages smooth the price. Price above the line suggests an uptrend; below suggests a downtrend. When a short average crosses above a longer one, traders call it a bullish crossover.", fontSize = 13.sp)
        Text("Bollinger bands: a band around the average. Price touching the outer bands means it is stretched and often snaps back.", fontSize = 13.sp)
        Text("RSI: measures speed of recent moves from 0 to 100. Above 70 is overbought, below 30 is oversold.", fontSize = 13.sp)
        Text("MACD: compares two averages. Bars turning positive show momentum moving up, negative shows momentum moving down.", fontSize = 13.sp)
        Text("Volume: how much traded. A move with high volume is more convincing than one with low volume.", fontSize = 13.sp)
        Text("Risk control: always decide your stop-loss before you buy, so one bad trade cannot hurt much.", fontSize = 13.sp)
    } }
}

/** Replay idea from day-trader-skill (MIT): resample recent candle returns to simulate the next 10 candles. */
@Composable
private fun OddsPanel(all: List<Candle>) {
    val last = all.last()
    val o = remember(last.t, last.c) {
        val r = all.takeLast(121).zipWithNext { a, b -> b.c / a.c }
        val rnd = kotlin.random.Random(last.t)
        val ends = DoubleArray(2000) { var p = last.c; repeat(10) { p *= r[rnd.nextInt(r.size)] }; p }.also { it.sort() }
        listOf(ends.count { it > last.c } / 20.0, ends[200], ends[1800])
    }
    SectionTitle("Next 10 candles: simulated odds")
    Panel { Column(Modifier.padding(14.dp)) {
        Text("Finishes higher in ${fm(o[0], 0)}% of replays")
        Text("8 in 10 replays end between ${fm(o[1])} and ${fm(o[2])}")
        Text("Based only on recent price moves. Not a forecast or advice.", fontSize = 11.sp, color = Color.Gray)
    } }
}
