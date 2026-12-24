package com.tradequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private fun vcolor(v: String) = when (v) { "BUY" -> Up; "SELL" -> Dn; else -> Color.Gray }
private fun vword(v: String) = when (v) { "BUY" -> "Bullish"; "SELL" -> "Bearish"; else -> "No clear edge" }

/** Realtime prediction card for one stock or index: next 15 minutes and next trading day, each with its own honest back-test. */
@Composable
fun PredictionPanel(q: Quote) {
    var tick by remember { mutableIntStateOf(0) }
    var intra by remember(q.s.sym) { mutableStateOf<Prediction?>(null) }
    var day by remember(q.s.sym) { mutableStateOf<Prediction?>(null) }
    var busy by remember(q.s.sym) { mutableStateOf(true) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    LaunchedEffect(q.s.sym, q.live, q.daily.size, tick) {
        if (!q.live) { busy = false; return@LaunchedEffect }
        val c1 = q.candles.toList(); val d = q.daily
        val r = withContext(Dispatchers.Default) { Predictor.analyze(c1, 15, "Next 15 minutes") to Predictor.analyze(d, 1, "Next trading day") }
        intra = r.first; day = r.second; busy = false
    }
    SectionTitle("AI prediction · realtime")
    Panel {
        if (!q.live) { Text("Predictions need live market data. Connect to the internet and wait a few seconds for prices to load.", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(14.dp)); return@Panel }
        if (busy && intra == null && day == null) { Text("Analysing price history…", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(14.dp)); return@Panel }
        val a = intra; val b = day
        if (a != null && b != null && a.ok && b.ok) {
            val agree = a.verdict == b.verdict && a.verdict != "WAIT"
            val txt = if (agree) "Both timeframes agree: ${vword(a.verdict).uppercase()}. This is the highest-conviction setup the app can show, but still not a guarantee."
                else if (a.verdict != "WAIT" && b.verdict != "WAIT") "The two timeframes disagree. Stay out or trade small until they line up."
                else "At least one timeframe sees no clear edge. Waiting is a valid trade."
            Text(txt, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (agree) vcolor(a.verdict) else Color.Gray, modifier = Modifier.padding(14.dp, 8.dp))
        }
        listOfNotNull(a, b).forEach { PredCard(it) }
        val rs = (if (b?.ok == true) b else a)?.reasons.orEmpty()
        if (rs.isNotEmpty()) {
            Text("WHY", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(14.dp, 8.dp, 14.dp, 0.dp))
            rs.forEach { (t, s) ->
                Row(Modifier.padding(14.dp, 3.dp)) {
                    Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(when (s) { 1 -> Up; -1 -> Dn; else -> Color.Gray }))
                    Spacer(Modifier.width(10.dp)); Text(t, fontSize = 13.sp)
                }
            }
        }
        Text("Learning tool, not advice. A study of about 245,000 daily bars found no reliable next-day direction edge (around 50%), so lean on the volatility and breakout signals below for planning. Figures are back-tests and will not repeat exactly.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(14.dp, 8.dp, 14.dp, 10.dp))
    }
}

/** Volatility outlook and breakout watch from the offline-trained model (data/Signals.kt). Uses daily candles. */
@Composable
fun SignalsPanel(q: Quote) {
    var sig by remember(q.s.sym) { mutableStateOf<Triple<VolSignal, BreakoutSignal, Boolean>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); tick++ } }
    LaunchedEffect(q.s.sym, q.live, q.daily.size, tick) {
        if (!q.live) return@LaunchedEffect
        val d = q.daily; val forming = Market.barForming(d.lastOrNull()?.t ?: 0L)
        val done = if (forming) d.dropLast(1) else d; val price = q.ltp
        sig = withContext(Dispatchers.Default) {
            val vb = Signals.analyze(done)
            Triple(vb.first, if (forming) Signals.breakoutLive(done, price) else vb.second, forming)
        }
    }
    val s = sig ?: return
    val v = s.first; val b = s.second
    if (!v.ok) return
    val amber = Color(0xFFF59E0B)
    SectionTitle("Volatility and breakout watch")
    Text(if (s.third) "Built from completed daily bars up to yesterday's close. Today's candle is still forming, so it is left out. Breakout distance uses the live price." else "Includes today's completed daily bar.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 6.dp))
    Panel {
        Column(Modifier.padding(14.dp, 10.dp)) {
            Text(if (s.third) "TODAY'S MOVE" else "TOMORROW'S MOVE", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(v.level, fontWeight = FontWeight.Bold, color = if (v.probBig >= .5) amber else if (v.probBig >= .33) Color.Gray else Up)
                Text("${(v.probBig * 100).roundToInt()}% chance of a big day", fontSize = 12.sp, color = Color.Gray)
            }
            Text("A big day means a high-to-low range more than 1.2x this stock's normal. It happens on about 35% of days. Normal range ${fm(v.normalPct)}% of price, ATR ${fm(v.atrPct)}%. Size your position and stop to match: wider stops on big days, smaller size.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
        }
        HorizontalDivider(Modifier.padding(horizontal = 14.dp))
        Column(Modifier.padding(14.dp, 10.dp)) {
            Text("BREAKOUT WATCH", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
            if (b.brokeToday) {
                Text("Closed above its 20-day high of ${fm(b.level)}", fontWeight = FontWeight.Bold, color = Up)
                Text("Past data shows follow-through after such a breakout is close to a coin flip (about 50% higher five days later), even on high volume. Treat it as a level to protect: a stop just under ${fm(b.level)} is the usual plan.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
            } else {
                Text("${fm(b.distAtr, 1)} ATR below its 20-day high of ${fm(b.level)}", fontWeight = FontWeight.Bold, color = if (b.probSoon >= .4) amber else Color.Gray)
                Text("In past data, ${(b.probSoon * 100).roundToInt()}% of setups at this distance closed above that high within 5 trading days (all setups: 21%). " + if (b.probSoon >= .4) "This one is close: watch for a close above it with rising volume." else "It is not close enough to call a breakout setup yet.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Text("Trained offline on 245,000 daily bars (54 Nifty stocks 2000-2022 and 122 NSE indices 2026). On unseen data, the top fifth of big-day calls were big days 58% of the time versus 35% overall, and setups within 0.5 ATR of the high broke out 56-66% of the time versus 21%.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(14.dp, 2.dp, 14.dp, 10.dp))
    }
}

@Composable
private fun PredCard(p: Prediction) {
    Column(Modifier.fillMaxWidth().padding(14.dp, 8.dp)) {
        if (!p.ok) { Text(p.label, fontWeight = FontWeight.SemiBold); Text(p.note, fontSize = 12.sp, color = Color.Gray); return@Column }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Text(p.label, fontWeight = FontWeight.SemiBold); Text("${(p.probUp * 100).roundToInt()}% chance higher · ${((1 - p.probUp) * 100).roundToInt()}% lower", fontSize = 12.sp, color = Color.Gray) }
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(vcolor(p.verdict).copy(alpha = .15f)).padding(10.dp, 5.dp)) {
                Text(p.verdict + if (p.strong && p.verdict != "WAIT") " · Strong" else "", color = vcolor(p.verdict), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(progress = { p.probUp.toFloat() }, color = Up, trackColor = Dn, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
        Text("Expected range ${fm(p.lo)} to ${fm(p.hi)}", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp))
        if (p.verdict != "WAIT") Text("Idea: target ${fm(p.target)} · stop-loss ${fm(p.stop)} (about 1.5 : 1 reward to risk)", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text("Back-test on ${p.n} unseen candles: ${(p.acc * 100).roundToInt()}% right. Plain guessing \"always up\" scored ${(p.baseAcc * 100).roundToInt()}%." +
            if (p.strongN >= 20) " Strong signals only: ${(p.strongAcc * 100).roundToInt()}% right over ${p.strongN} calls." else "", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
    }
    HorizontalDivider(Modifier.padding(horizontal = 14.dp))
}

/** Small live-feed status line for the home screen. */
@Composable
fun FeedStatus() {
    val c = if (Live.connected) (if (Market.isOpen()) Up else Color(0xFFF59E0B)) else Dn
    Row(Modifier.padding(16.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c)); Spacer(Modifier.width(8.dp))
        Text(Live.status, fontSize = 12.sp, color = Color.Gray)
    }
}
