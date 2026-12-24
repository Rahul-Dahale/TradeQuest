@file:OptIn(ExperimentalMaterial3Api::class)
package com.tradequest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val DASH = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))

@Composable private fun P(t: String) = Text(t, fontSize = 14.sp, modifier = Modifier.padding(16.dp, 4.dp))
@Composable private fun H(t: String) = Text(t, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp))
@Composable private fun Note(t: String) = Panel { Text(t, fontSize = 13.sp, modifier = Modifier.padding(14.dp, 8.dp)) }

// ======================================================================================
// Learn hub
// ======================================================================================
@Composable
fun LearnPage() {
    var sub by remember { mutableStateOf<String?>(null) }
    BackHandler(sub != null) { sub = null }
    when (sub) {
        "patterns" -> PatternLibrary()
        "options" -> OptionsTutorial()
        "predict" -> PredictionExplainer()
        else -> Column {
            H("Learn trading")
            P("Short, practical lessons that use live prices from the app. Nothing here is investment advice.")
            Panel {
                MenuRow(Icons.Filled.ShowChart, Color(0xFF0F766E), "Chart patterns for beginners", "Candlesticks, triangles, double tops and more, with pictures") { sub = "patterns" }
                MenuRow(Icons.Filled.School, Color(0xFF2563EB), "Options trading tutorial", "Calls, puts, Greeks and a payoff lab, step by step") { sub = "options" }
                MenuRow(Icons.Filled.TrendingUp, Color(0xFF0EA5A4), "How the predictions work", "What the AI signal can and cannot tell you") { sub = "predict" }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ======================================================================================
// Chart pattern library
// ======================================================================================
@Composable
fun Sketch(l: Lesson) {
    val col = when (l.bias) { 1 -> Up; -1 -> Dn; else -> Color.Gray }
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(horizontal = 12.dp, vertical = 4.dp)) {
        val w = size.width; val h = size.height
        if (l.candle) {
            val slot = w / (l.bars.size + 1)
            l.bars.forEachIndexed { i, b ->
                val x = slot * (i + 1)
                val yo = h * (1 - b[0]); val yc = h * (1 - b[3]); val kc = if (b[3] >= b[0]) Up else Dn
                drawLine(kc, Offset(x, h * (1 - b[1])), Offset(x, h * (1 - b[2])), 4f)
                drawRect(kc, Offset(x - slot * .18f, min(yo, yc)), Size(slot * .36f, max(4f, abs(yo - yc))))
            }
            if (l.bias != 0) {
                val up = l.bias == 1
                val entry = h * (1 - if (up) l.bars.last()[1] else l.bars.last()[2])
                val stop = h * (1 - if (up) l.bars.minOf { it[2] } else l.bars.maxOf { it[1] })
                drawLine(Color(0xFF3B82F6), Offset(0f, entry), Offset(w, entry), 3f, pathEffect = DASH)
                drawLine(Color(0xFFF59E0B), Offset(0f, stop), Offset(w, stop), 3f, pathEffect = DASH)
            }
        } else {
            l.guides.forEach { g -> drawLine(Color.Gray.copy(alpha = .7f), Offset(g[0] * w, h * (1 - g[1])), Offset(g[2] * w, h * (1 - g[3])), 3f, pathEffect = DASH) }
            val p = Path()
            l.pts.forEachIndexed { i, v -> val x = w * i / (l.pts.size - 1); val y = h * (1 - v); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
            drawPath(p, col, style = Stroke(6f))
        }
    }
}

@Composable
private fun Labeled(label: String, body: String) {
    Text(label.uppercase(), fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    Text(body, fontSize = 13.sp)
}

@Composable
fun LessonBody(l: Lesson) = Column(Modifier.padding(14.dp, 4.dp, 14.dp, 10.dp)) {
    Sketch(l)
    if (l.candle && l.bias != 0) Text("Blue dashed line: entry trigger · Orange dashed line: stop-loss", fontSize = 11.sp, color = Color.Gray)
    Labeled("What it is", l.what); Labeled("How to spot it", l.spot); Labeled("How to trade it", l.trade)
    Labeled("Where to put the stop-loss", l.stop); Labeled("How reliable is it", l.reliab)
}

private fun biasName(b: Int) = when (b) { 1 -> "Bullish"; -1 -> "Bearish"; else -> "Neutral" }
private fun biasColor(b: Int) = when (b) { 1 -> Up; -1 -> Dn; else -> Color.Gray }

@Composable
private fun LessonCard(l: Lesson) {
    var open by remember { mutableStateOf(false) }
    Panel {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(biasColor(l.bias)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(l.name, fontWeight = FontWeight.SemiBold); Text("${biasName(l.bias)} · ${if (l.candle) "Candlestick" else "Chart pattern"}", fontSize = 12.sp, color = Color.Gray) }
            Text(if (open) "Hide" else "Learn", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        if (open) LessonBody(l)
    }
}

@Composable
fun PatternLibrary() {
    var f by remember { mutableStateOf("All") }
    Column {
        H("Chart patterns for beginners")
        P("A pattern is a shape that price has often made before a move. It is a probability, never a promise. Tap a card to see a picture and how to trade it.")
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Start here: the 5 basics", fontWeight = FontWeight.Bold)
                Text("1. A candlestick shows open, high, low and close for one period. The thick part is the body, the thin lines are wicks. Green closed higher, red closed lower.", fontSize = 13.sp)
                Text("2. Trend: higher highs and higher lows is an uptrend. Lower highs and lower lows is a downtrend. Trade with the trend.", fontSize = 13.sp)
                Text("3. Support is a floor where price kept bouncing. Resistance is a ceiling where price kept stalling.", fontSize = 13.sp)
                Text("4. Volume is how much traded. A move on high volume is more believable than one on low volume.", fontSize = 13.sp)
                Text("5. Confirm, then trade: wait for the candle after the pattern, and always decide your stop-loss before you buy.", fontSize = 13.sp)
            }
        }
        Chips(listOf("All", "Candlestick", "Chart patterns", "Bullish", "Bearish"), f, { it }) { f = it }
        LESSONS.filter { when (f) { "Candlestick" -> it.candle; "Chart patterns" -> !it.candle; "Bullish" -> it.bias == 1; "Bearish" -> it.bias == -1; else -> true } }.forEach { key(it.key) { LessonCard(it) } }
        Note("Tip: open any stock chart. The app scans it live and lists the patterns it finds under \"Patterns spotted\", with the same explanations.")
        Spacer(Modifier.height(24.dp))
    }
}

/** Shown under every chart: the patterns the scanner found right now, each with a plain-language lesson. */
@Composable
fun PatternsPanel(candles: List<Candle>) {
    val found = remember(candles.size, candles.lastOrNull()?.c) { Patterns.detect(candles) }
    SectionTitle("Patterns spotted on this chart")
    Panel {
        if (found.isEmpty()) Text("No clear pattern right now. That is normal: most of the time there is none. Switch the timeframe to look again.", fontSize = 13.sp, modifier = Modifier.padding(14.dp, 8.dp))
        found.forEach { fp ->
            key(fp.key) {
                var open by remember { mutableStateOf(false) }
                Column(Modifier.clickable { open = !open }.padding(14.dp, 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(biasColor(fp.bias)))
                        Spacer(Modifier.width(10.dp))
                        Text(fp.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(biasName(fp.bias), fontSize = 12.sp, color = biasColor(fp.bias))
                    }
                    Text(fp.note, fontSize = 12.sp, color = Color.Gray)
                    if (open) LESSON_BY_KEY[fp.key]?.let { LessonBody(it) } else if (LESSON_BY_KEY[fp.key] != null) Text("Tap to learn how to trade it", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Text("Patterns raise or lower the odds. They do not guarantee anything.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(14.dp, 2.dp, 14.dp, 8.dp))
    }
}

// ======================================================================================
// How predictions work
// ======================================================================================
@Composable
fun PredictionExplainer() = Column {
    H("How the predictions work")
    P("For every stock and index the app looks at the real price history and asks one question: will the price be higher or lower after the next 15 minutes, and after the next trading day?")
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("The inputs", fontWeight = FontWeight.Bold)
            Text("Recent returns, RSI, MACD, distance from the 10, 20 and 50-candle averages, Bollinger position, volume spikes, volatility (ATR) and candle shape.", fontSize = 13.sp)
            Text("The two models", fontWeight = FontWeight.Bold)
            Text("A logistic regression learns which inputs usually came before up or down moves. A nearest-neighbour model finds the 25 past situations most similar to now and checks what happened next. The two are averaged into one probability.", fontSize = 13.sp)
            Text("The honest test", fontWeight = FontWeight.Bold)
            Text("Each prediction card shows a back-test: the model is trained on the older 70% of the history and scored on the newest 30% it has never seen. That number is the real track record, not a marketing number.", fontSize = 13.sp)
            Text("Target and stop", fontWeight = FontWeight.Bold)
            Text("These come from the stock's average true range (ATR), so they adapt to how much it normally moves.", fontSize = 13.sp)
        }
    }
    H("What 245,000 historical bars showed")
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Trained on 54 Nifty stocks (2000-2022) and tested on later years and on 122 NSE indices from 2026:", fontSize = 13.sp)
            Text("Next-day direction: about 50%. No usable edge, with or without machine learning.", fontSize = 13.sp)
            Text("Big-move days: ranked with AUC 0.66-0.70. The top fifth of calls were big days 58% of the time versus 35% overall.", fontSize = 13.sp)
            Text("Breakout setups: price within 0.5 ATR of its 20-day high broke out within 5 days 56-66% of the time versus 21% overall.", fontSize = 13.sp)
            Text("Breakout follow-through: after a breakout close, price was higher 5 days later only about 50% of the time, with or without high volume.", fontSize = 13.sp)
        }
    }
    H("Why not 80-90% accuracy?")
    P("Markets are noisy and everyone sees the same charts, so an easy edge gets competed away. Published models on public price data usually land between 50% and 60% for direction, and any app claiming 80-90% on future prices is either testing on data it already saw or cherry-picking.")
    Note("How to use a 55-60% edge: it only pays if you also control risk. Use the suggested stop, risk 1-2% of your coins per trade, and prefer setups where both timeframes agree and the signal is marked Strong. Practise here first.")
    Spacer(Modifier.height(24.dp))
}

// ======================================================================================
// Options tutorial
// ======================================================================================
private class OptQ(val q: String, val a: List<String>, val right: Int, val why: String)
private val QUIZ = listOf(
    OptQ("You buy a Nifty call option. When do you make money?", listOf("When Nifty rises enough to beat the premium you paid", "When Nifty falls", "Only if Nifty stays the same"), 0, "A call gains value as the index rises. You need the rise to be bigger than the premium plus charges."),
    OptQ("What is the most a beginner can lose when BUYING an option?", listOf("Unlimited", "The premium paid", "Twice the premium"), 1, "Buyers risk only the premium. Sellers of naked options can face very large losses."),
    OptQ("Time decay (theta) hurts option buyers because...", listOf("Options gain value every day", "Time value shrinks as expiry nears, faster in the last days", "Brokerage rises"), 1, "Every day an option loses a bit of time value, and the loss speeds up near expiry."),
    OptQ("A call with strike 24,000 when Nifty is 24,300 is...", listOf("Out of the money", "At the money", "In the money"), 2, "A call is in the money when the index is above the strike."),
    OptQ("A delta of 0.50 means the option price moves about...", listOf("Rs 0.50 for every Rs 1 move in the index", "Rs 50 for every Rs 1 move", "It does not move"), 0, "Delta is the approximate change in option price for a 1-point move in the underlying."))

@Composable
fun OptionsTutorial() {
    var step by remember { mutableIntStateOf(0) }
    val titles = listOf("What is an option?", "Calls and puts", "Strike, premium, expiry, lot", "ITM, ATM, OTM", "Payoff lab", "The Greeks", "Why most buyers lose", "Strategies", "Quiz")
    BackHandler(step > 0) { step-- }
    Column {
        LinearProgressIndicator(progress = { (step + 1f) / titles.size }, modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp))
        Text("Lesson ${step + 1} of ${titles.size}", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
        H(titles[step])
        when (step) {
            0 -> OL1(); 1 -> OL2(); 2 -> OL3(); 3 -> OL4(); 4 -> PayoffLab(); 5 -> OL6(); 6 -> OL7(); 7 -> OL8(); else -> OptionsQuiz()
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.SpaceBetween) {
            OutlinedButton({ if (step > 0) step-- }, enabled = step > 0) { Text("Back") }
            Button({ if (step < titles.size - 1) step++ }, enabled = step < titles.size - 1) { Text("Next") }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun nearest(i: Int): Pair<Double, Int> { val ix = Market.indices[i]; val sp = Market.indexValue(ix); return sp to (sp / ix.step).roundToInt() * ix.step }

@Composable private fun OL1() {
    P("An option is a contract that gives you the right, but not the duty, to buy or sell something at a fixed price before a fixed date.")
    P("Think of paying a small token to book a flat at today's price. If prices jump, you use the booking and gain. If prices fall, you walk away and lose only the token.")
    P("In the stock market the \"something\" is usually an index like Nifty 50. The token you pay is called the premium, and it is the most you can lose as a buyer.")
    Note("Options are leveraged: a small premium controls a big position. That makes gains and losses move fast, so learn here with practice coins before anything else.")
}

@Composable private fun OL2() {
    P("A CALL option gains value when the market goes UP. You buy a call when you expect a rise.")
    P("A PUT option gains value when the market goes DOWN. You buy a put when you expect a fall, or to protect your shares.")
    P("Every option has a buyer and a seller. The buyer pays the premium and has limited risk. The seller collects the premium but can lose much more than that if the market moves against them. In this app you can only BUY options and then exit, which is the safest way to learn.")
    Note("Quick memory trick: Call = Climb, Put = Plunge.")
}

@Composable private fun OL3() {
    val ix = Market.indices[0]; val (sp, atm) = nearest(0)
    P("Strike price: the fixed price in the contract. Premium: what the option costs per unit. Expiry: the date it ends (weekly options end on a Thursday here). Lot size: options trade in bundles called lots.")
    Panel {
        KV("${ix.name} right now", fm(sp)); KV("Nearest strike (ATM)", "$atm"); KV("Next expiry", Market.expiryLabel())
        KV("$atm CE premium", fm(Market.prem(0, atm, "CE"))); KV("Lot size", "${ix.lot}")
        KV("Cost of 1 lot", fm(Market.prem(0, atm, "CE") * ix.lot), Up)
    }
    P("Cost of one lot = premium x lot size. If the premium moves by 10 points, one lot gains or loses 10 x ${ix.lot} = ${10 * ix.lot} coins.")
    Note("Volatility matters: the premiums above use the live India VIX when available. Higher VIX means pricier options.")
}

@Composable private fun OL4() {
    val ix = Market.indices[0]; val (sp, atm) = nearest(0)
    P("A call is IN the money (ITM) when the index is above its strike, AT the money (ATM) when they are about equal, and OUT of the money (OTM) when the index is below the strike. For puts it is the opposite.")
    P("Premium = intrinsic value + time value. Intrinsic is the real value if you exercised right now. Time value is the extra price for the chance of a bigger move before expiry.")
    Panel {
        Row(Modifier.fillMaxWidth().padding(14.dp, 6.dp), Arrangement.SpaceBetween) { listOf("Call strike", "Status", "Premium", "Intrinsic", "Time").forEach { Text(it, fontSize = 11.sp, color = Color.Gray) } }
        (-2..2).forEach { i ->
            val k = atm + i * ix.step; val pr = Market.prem(0, k, "CE"); val iv = max(0.0, sp - k)
            Row(Modifier.fillMaxWidth().padding(14.dp, 6.dp), Arrangement.SpaceBetween) {
                Text("$k", fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Text(if (i == 0) "ATM" else if (k < sp) "ITM" else "OTM", fontSize = 12.sp)
                Text(fm(pr), fontSize = 12.sp); Text(fm(iv), fontSize = 12.sp); Text(fm(max(0.0, pr - iv)), fontSize = 12.sp)
            }
        }
    }
    Note("OTM options are cheap but need a bigger move to pay off, so most of them expire worthless. ITM options cost more but behave more like the index itself.")
}

@Composable private fun OL6() {
    val ix = Market.indices[0]; val (sp, atm) = nearest(0)
    val ce = Market.bs(sp, atm.toDouble(), "CE"); val pe = Market.bs(sp, atm.toDouble(), "PE")
    P("The Greeks measure how an option's price reacts to changes. You only need four.")
    Panel {
        Row(Modifier.fillMaxWidth().padding(14.dp, 6.dp), Arrangement.SpaceBetween) { Text("ATM $atm", fontSize = 11.sp, color = Color.Gray); Text("Call", fontSize = 11.sp, color = Color.Gray); Text("Put", fontSize = 11.sp, color = Color.Gray) }
        listOf(Triple("Delta", fm(ce.delta), fm(pe.delta)), Triple("Gamma", fm(ce.gamma, 4), fm(pe.gamma, 4)), Triple("Theta / day", fm(ce.theta), fm(pe.theta)), Triple("Vega / 1% vol", fm(ce.vega), fm(pe.vega))).forEach { (n, a, b) ->
            Row(Modifier.fillMaxWidth().padding(14.dp, 6.dp), Arrangement.SpaceBetween) { Text(n, Modifier.weight(1f)); Text(a, Modifier.weight(1f)); Text(b) }
        }
    }
    P("Delta: how many points the option moves for a 1-point move in the index. Near 0.5 for ATM calls, near 1 for deep ITM, near 0 for far OTM. Puts have negative delta.")
    P("Gamma: how fast delta itself changes. It is highest ATM and near expiry, which is why expiry-day options swing wildly.")
    P("Theta: the premium lost every day just from time passing. Above, one ATM call loses about ${fm(abs(ce.theta))} points per day (${fm(abs(ce.theta) * ix.lot)} coins per lot). Buyers pay it, sellers earn it.")
    P("Vega: the change in premium for a 1% change in volatility. When fear (India VIX) rises, premiums rise. When it falls after an event, premiums drop even if the index did not move, which is called IV crush.")
}

@Composable private fun OL7() {
    P("Studies of retail option traders consistently find that most lose money. These are the usual reasons.")
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("1. Time decay. You must be right on direction AND on timing. Being right too late still loses.", fontSize = 13.sp)
            Text("2. Cheap OTM options. They look like bargains but usually expire worthless.", fontSize = 13.sp)
            Text("3. IV crush. Buying before an event when premiums are inflated, then watching them collapse.", fontSize = 13.sp)
            Text("4. Oversized bets. Putting too many coins into one trade because the premium looks small.", fontSize = 13.sp)
            Text("5. No exit plan. Hoping instead of exiting when your idea is wrong.", fontSize = 13.sp)
        }
    }
    P("A sensible routine: risk only 1-2% of your coins on one trade, choose strikes close to ATM, avoid the last two days before expiry, set an exit price for loss and for profit before you enter, and never sell naked options while learning.")
}

@Composable private fun OL8() {
    P("Each strategy trades off cost, risk and the move you need. Try each one in the Payoff lab (lesson 5).")
    Panel {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Buy call: you expect a clear rise. Risk: premium. Profit: unlimited.", fontSize = 13.sp)
            Text("Buy put: you expect a clear fall, or want protection. Risk: premium.", fontSize = 13.sp)
            Text("Bull call spread: buy a call and sell a higher call. Cheaper than a plain call, profit is capped. Good for a moderate rise.", fontSize = 13.sp)
            Text("Bear put spread: buy a put and sell a lower put. Cheaper than a plain put, profit is capped. Good for a moderate fall.", fontSize = 13.sp)
            Text("Long straddle: buy a call and a put at the same strike. You profit from a big move either way, but you pay two premiums and time decay hurts.", fontSize = 13.sp)
            Text("Covered call (needs shares): sell a call against shares you own to earn income. Caps your upside.", fontSize = 13.sp)
            Text("Selling naked calls or puts: collects a small premium but risk is very large. Not for beginners.", fontSize = 13.sp)
        }
    }
    Note("In this app you can practise buying calls and puts. Open Home > Options, pick a strike close to ATM, set a plan, and exit when it triggers.")
}

@Composable private fun OptionsQuiz() {
    val ans = remember { mutableStateMapOf<Int, Int>() }
    QUIZ.forEachIndexed { qi, q ->
        Panel {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${qi + 1}. ${q.q}", fontWeight = FontWeight.SemiBold)
                q.a.forEachIndexed { ai, t ->
                    val chosen = ans[qi]
                    val color = if (chosen == null) Color.Unspecified else if (ai == q.right) Up else if (ai == chosen) Dn else Color.Gray
                    OutlinedButton({ if (chosen == null) ans[qi] = ai }, Modifier.fillMaxWidth()) { Text(t, color = color, fontSize = 13.sp) }
                }
                ans[qi]?.let { Text(if (it == q.right) "Correct. ${q.why}" else "Not quite. ${q.why}", fontSize = 12.sp, color = if (it == q.right) Up else Dn) }
            }
        }
    }
    if (ans.size == QUIZ.size) { val s = QUIZ.indices.count { ans[it] == QUIZ[it].right }; Note("Your score: $s / ${QUIZ.size}. " + if (s == QUIZ.size) "Excellent. Try a small practice trade next." else "Review the lessons you missed and try again.") }
}

// ---------------- interactive payoff lab ----------------
private class Leg(val t: String, val off: Int, val q: Int)
private val STRATS = listOf(
    "Buy Call" to listOf(Leg("CE", 0, 1)), "Buy Put" to listOf(Leg("PE", 0, 1)),
    "Bull Call Spread" to listOf(Leg("CE", 0, 1), Leg("CE", 2, -1)), "Bear Put Spread" to listOf(Leg("PE", 0, 1), Leg("PE", -2, -1)),
    "Long Straddle" to listOf(Leg("CE", 0, 1), Leg("PE", 0, 1)), "Sell Call (risky!)" to listOf(Leg("CE", 0, -1)))

@Composable
private fun PayoffLab() {
    var ixI by remember { mutableIntStateOf(0) }; var si by remember { mutableIntStateOf(0) }; var off by remember { mutableIntStateOf(0) }
    val ix = Market.indices[ixI]; val (sp, atm) = nearest(ixI); val legs = STRATS[si].second
    val days = (Market.expiryMillis() - System.currentTimeMillis()) / 86_400_000.0
    fun kOf(l: Leg) = (atm + (off + l.off) * ix.step).toDouble()
    val net = legs.sumOf { it.q * Market.bs(sp, kOf(it), it.t).price }
    fun atExp(s: Double) = legs.sumOf { l -> l.q * (if (l.t == "CE") max(0.0, s - kOf(l)) else max(0.0, kOf(l) - s)) } - net
    fun today(s: Double) = legs.sumOf { l -> l.q * Market.bs(s, kOf(l), l.t, days).price } - net
    val n = 60; val lo = sp * .94; val hi = sp * 1.06
    val xs = (0..n).map { lo + (hi - lo) * it / n }
    val e = xs.map { atExp(it) }; val t = xs.map { today(it) }
    val wide = (0..400).map { sp * .5 + sp * it / 400.0 }; val wp = wide.map { atExp(it) }
    val maxP = wp.max(); val minP = wp.min()
    val unlimitedGain = wp.last() >= maxP - 1e-6 && wp.last() > wp[wp.size - 20] + 1.0
    val unlimitedLoss = wp.last() <= minP + 1e-6 && wp.last() < wp[wp.size - 20] - 1.0
    val be = ArrayList<Double>(); for (i in 1 until wide.size) if ((wp[i - 1] < 0 && wp[i] >= 0) || (wp[i - 1] > 0 && wp[i] <= 0)) be.add(wide[i])

    Chips(Market.indices.indices.toList(), ixI, { Market.indices[it].name }) { ixI = it }
    Chips(STRATS.indices.toList(), si, { STRATS[it].first }) { si = it }
    Text("Strike offset: ${if (off >= 0) "+" else ""}$off step${if (abs(off) == 1) "" else "s"} from ATM ($atm)", fontSize = 13.sp, modifier = Modifier.padding(16.dp, 4.dp))
    Slider(off.toFloat(), { off = it.roundToInt() }, Modifier.padding(horizontal = 16.dp), valueRange = -4f..4f, steps = 7)
    val all = e + t + listOf(0.0); val mn = all.min(); val mx = all.max(); val r = if (mx - mn > 0) mx - mn else 1.0
    Canvas(Modifier.fillMaxWidth().height(190.dp).padding(16.dp, 8.dp)) {
        fun x(i: Int) = size.width * i / n
        fun y(v: Double) = (size.height * (1 - (v - mn) / r)).toFloat()
        drawLine(Color.Gray, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), 2f)
        val sx = (size.width * (sp - lo) / (hi - lo)).toFloat(); drawLine(Color.Gray.copy(alpha = .5f), Offset(sx, 0f), Offset(sx, size.height), 2f, pathEffect = DASH)
        val pt = Path(); t.forEachIndexed { i, v -> if (i == 0) pt.moveTo(x(i), y(v)) else pt.lineTo(x(i), y(v)) }; drawPath(pt, Color(0xFF0E7490), style = Stroke(4f, pathEffect = DASH))
        val pe = Path(); e.forEachIndexed { i, v -> if (i == 0) pe.moveTo(x(i), y(v)) else pe.lineTo(x(i), y(v)) }; drawPath(pe, if (e.last() >= e.first()) Up else Dn, style = Stroke(6f))
    }
    Text("Solid line: profit or loss per unit at expiry. Dashed purple: value if the index moved today. Vertical line: current level ${fm(sp)}.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
    Panel {
        KV(if (net >= 0) "You pay (net premium)" else "You receive (net premium)", "${fm(abs(net))} per unit · ${fm(abs(net) * ix.lot)} per lot")
        KV("Max profit", if (unlimitedGain) "Unlimited" else "${fm(maxP * ix.lot)} per lot", Up)
        KV("Max loss", if (unlimitedLoss) "Unlimited!" else "${fm(-minP * ix.lot)} per lot", Dn)
        KV("Break-even at expiry", if (be.isEmpty()) "None" else be.joinToString(" and ") { fm(it, 0) })
    }
    if (STRATS[si].first.contains("risky")) Note("Warning: selling a naked call has unlimited risk. This is shown for learning only, and the app does not let you sell options.")
}
