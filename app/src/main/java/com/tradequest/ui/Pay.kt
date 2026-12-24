package com.tradequest.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.tradequest.R
import com.tradequest.data.Broker
import com.tradequest.data.Cloud
import com.tradequest.data.Incoming
import com.tradequest.data.Recipient
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PREFIX = "tradequest://pay/"

// ---------------------------------------------------------------- QR code
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val m = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1, 1, mapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to 0, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    }
    Canvas(modifier) {
        val n = m.width; val cell = size.width / n
        for (x in 0 until n) for (y in 0 until m.height) if (m.get(x, y))
            drawRect(Color(0xFF000000), Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
    }
}

// ---------------------------------------------------------------- animations
@Composable
fun SuccessCheck(size: Dp = 120.dp, color: Color = Up) {
    val scale = remember { Animatable(0f) }; val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        drawn.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    val inf = rememberInfiniteTransition(label = "ring")
    val r by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearOutSlowInEasing)), label = "r")
    Canvas(Modifier.size(size)) {
        val rad = this.size.minDimension / 2; val w = this.size.width; val h = this.size.height
        drawCircle(color.copy(alpha = (1f - r) * .35f), radius = rad * (.72f + .28f * r))
        drawCircle(color, radius = rad * .72f * scale.value)
        val a = Offset(w * .32f, h * .52f); val b = Offset(w * .45f, h * .65f); val c = Offset(w * .70f, h * .38f)
        val l1 = (b - a).getDistance(); val l2 = (c - b).getDistance(); val d = drawn.value * (l1 + l2); val sw = rad * .12f
        if (drawn.value > 0f) {
            drawLine(Color.White, a, if (d >= l1) b else a + (b - a) * (d / l1), sw, StrokeCap.Round)
            if (d > l1) drawLine(Color.White, b, b + (c - b) * ((d - l1) / l2), sw, StrokeCap.Round)
        }
    }
}

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val parts = remember { List(30) { Triple(Random.nextFloat() * 6.2832f, .35f + Random.nextFloat() * .65f, Color.hsv(Random.nextFloat() * 360f, .65f, .95f)) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1500, easing = LinearOutSlowInEasing)) }
    Canvas(modifier) {
        val c = center; val maxR = size.minDimension / 2
        parts.forEach { (ang, sp, col) ->
            val dist = maxR * sp * t.value
            drawCircle(col.copy(alpha = (1f - t.value).coerceIn(0f, 1f)), radius = 5f + 4f * sp, center = Offset(c.x + cos(ang) * dist, c.y + sin(ang) * dist))
        }
    }
}

@Composable
private fun ScanFrame(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "scan")
    val ly by inf.animateFloat(.08f, .92f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "line")
    Canvas(modifier) {
        val w = size.width; val h = size.height; val len = w * .22f; val sw = 10f
        fun corner(x: Float, y0: Float, dx: Float, dy: Float) {
            drawLine(Color.White, Offset(x, y0), Offset(x + dx * len, y0), sw, StrokeCap.Round)
            drawLine(Color.White, Offset(x, y0), Offset(x, y0 + dy * len), sw, StrokeCap.Round)
        }
        corner(0f, 0f, 1f, 1f); corner(w, 0f, -1f, 1f); corner(0f, h, 1f, -1f); corner(w, h, -1f, -1f)
        drawLine(Color(0xFF7CF5C4), Offset(w * .1f, h * ly), Offset(w * .9f, h * ly), 6f, StrokeCap.Round)
    }
}

@Composable
private fun CountUp(to: Int, color: Color, size: Int) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(to) { a.animateTo(to.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
    Text("${fm(a.value.toDouble(), 0)} coins", color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)
}

// ---------------------------------------------------------------- entry tiles (shown in Profile)
@Composable
private fun PayTile(icon: Int, label: String, sub: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) .94f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "press")
    Card(modifier.scale(sc).clickable(interactionSource = src, indication = null, onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = .15f)), Alignment.Center) {
                Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(26.dp))
            }
            Text(label, fontWeight = FontWeight.Bold); Text(sub, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
fun PaySection(onPick: (Int) -> Unit) {
    SectionTitle("Pay & receive coins")
    Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PayTile(R.drawable.ic_qr, "My QR code", "Let friends pay you", Color(0xFF0F766E), Modifier.weight(1f)) { onPick(0) }
        PayTile(R.drawable.ic_scan, "Scan & pay", "Send coins by QR", Color(0xFF0EA5A4), Modifier.weight(1f)) { onPick(1) }
    }
}

// ---------------------------------------------------------------- full-screen pay flow
@Composable
fun PayFlowDialog(startScan: Boolean, onClose: () -> Unit) {
    var mode by remember { mutableStateOf(if (startScan) "camera" else "myqr") }   // myqr, scan, camera, find, pay, busy, done
    var target by remember { mutableStateOf<Recipient?>(null) }
    var amount by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    fun handle(t: String) {
        if (!t.startsWith(PREFIX)) { msg = "That is not a TradeQuest QR code"; mode = "scan"; return }
        mode = "find"
        scope.launch {
            val u = t.removePrefix(PREFIX).trim().lowercase()
            if (u == Broker.username.lowercase()) { msg = "That is your own QR code"; mode = "scan" }
            else {
                val rc = Cloud.findUser(u)
                if (rc == null) { msg = "Could not find that account"; mode = "scan" } else { target = rc; amount = ""; msg = null; mode = "pay" }
            }
        }
    }
    fun openCamera() { msg = null; mode = "camera" }

    Dialog(onDismissRequest = { when (mode) { "busy" -> {}; "camera" -> mode = "scan"; else -> onClose() } }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        if (mode == "camera") QrScannerScreen({ handle(it) }, { mode = "scan" }) else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0F766E), Color(0xFF0E7490), Color(0xFF2563EB))))) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ if (mode != "busy") onClose() }) { Icon(Icons.Filled.Close, null, tint = Color.White) }
                    Text(when (mode) { "pay", "busy" -> "Send coins"; "done" -> "Payment successful"; else -> "Pay with QR" }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (mode == "myqr" || mode == "scan") Row(Modifier.padding(16.dp, 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .15f)).padding(4.dp)) {
                    listOf("myqr" to "My QR", "scan" to "Scan").forEach { (k, label) ->
                        val bg by animateColorAsState(if (mode == k) Color.White else Color.Transparent, label = "tab")
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { msg = null; mode = k }.padding(10.dp), Alignment.Center) {
                            Text(label, fontWeight = FontWeight.Bold, color = if (mode == k) Color(0xFF0F766E) else Color.White) }
                    }
                }
                AnimatedContent(mode, Modifier.weight(1f), transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 12 }) togetherWith fadeOut(tween(120)) }, label = "pay") { m ->
                    when (m) {
                        "myqr" -> MyQr()
                        "scan" -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            ScanFrame(Modifier.size(230.dp)); Spacer(Modifier.height(24.dp))
                            Text("Scan any TradeQuest QR code to send coins", color = Color.White, textAlign = TextAlign.Center, fontSize = 16.sp)
                            msg?.let { Text(it, color = Color(0xFFFFD1D6), modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center) }
                            Spacer(Modifier.height(20.dp))
                            Button({ openCamera() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E))) {
                                Icon(painterResource(R.drawable.ic_scan), null); Spacer(Modifier.width(8.dp)); Text("Open camera", fontWeight = FontWeight.Bold) }
                        }
                        "pay" -> PayStep(target!!, amount, { amount = it.filter(Char::isDigit).take(9) }, msg) {
                            val amt = amount.toIntOrNull() ?: 0; msg = null; mode = "busy"
                            scope.launch { val e = Cloud.sendCoins(target!!, amt); if (e == null) { sent = amt; mode = "done" } else { msg = e; mode = "pay" } }
                        }
                        "find" -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = Color.White); Spacer(Modifier.height(16.dp)); Text("Looking up account…", color = Color.White, fontSize = 16.sp)
                        }
                        "busy" -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            val inf = rememberInfiniteTransition(label = "busy")
                            val s by inf.animateFloat(.85f, 1.15f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(96.dp), strokeWidth = 5.dp)
                                Icon(painterResource(R.drawable.ic_send), null, tint = Color.White, modifier = Modifier.size(36.dp).scale(s))
                            }
                            Spacer(Modifier.height(20.dp)); Text("Sending coins…", color = Color.White, fontSize = 18.sp)
                        }
                        else -> Box(Modifier.fillMaxSize()) {
                            Confetti(Modifier.fillMaxSize())
                            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                SuccessCheck(150.dp, Color(0xFF16C784)); Spacer(Modifier.height(16.dp))
                                CountUp(sent, Color.White, 34)
                                Text("sent to ${target?.name}", color = Color.White.copy(alpha = .9f), fontSize = 18.sp)
                                Text("@${target?.username}", color = Color.White.copy(alpha = .7f))
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date()), color = Color.White.copy(alpha = .7f), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                                Spacer(Modifier.height(28.dp))
                                Button(onClose, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E))) { Text("Done", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyQr() {
    val inf = rememberInfiniteTransition(label = "pulse")
    val s by inf.animateFloat(1f, 1.1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    val a by inf.animateFloat(.28f, 0f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(300.dp).scale(s).clip(RoundedCornerShape(40.dp)).background(Color.White.copy(alpha = a)))
            Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Broker.name, color = Color(0xFF111827), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text("@${Broker.username}", color = Color.Gray); Spacer(Modifier.height(12.dp))
                    Box(Modifier.background(Color.White).padding(10.dp)) { QrCode(PREFIX + Broker.username.lowercase(), Modifier.size(230.dp)) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Scan this code to send me coins", color = Color.White, fontSize = 16.sp)
    }
}

@Composable
private fun PayStep(to: Recipient, amount: String, onAmount: (String) -> Unit, error: String?, onPay: () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
    val amt = amount.toIntOrNull() ?: 0
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(84.dp).scale(appear.value).clip(CircleShape).background(Color.White), Alignment.Center) {
            Text(to.name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(), color = Color(0xFF0F766E), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(12.dp))
        Text(to.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("@${to.username}", color = Color.White.copy(alpha = .75f))
        Spacer(Modifier.height(24.dp))
        BasicTextField(amount, onAmount, singleLine = true, cursorBrush = SolidColor(Color.White),
            textStyle = TextStyle(color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            decorationBox = { inner -> Box(Modifier.fillMaxWidth(), Alignment.Center) { if (amount.isEmpty()) Text("0", color = Color.White.copy(alpha = .4f), fontSize = 52.sp, fontWeight = FontWeight.ExtraBold); inner() } })
        Text("coins", color = Color.White.copy(alpha = .8f))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 500, 1000, 5000).forEach { v ->
                Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .18f)).clickable { onAmount(v.toString()) }.padding(14.dp, 8.dp)) { Text(fm(v.toDouble(), 0), color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Available: ${fm(Broker.coins, 0)} coins", color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
        Text(error ?: if (amt > Broker.coins) "You don't have enough coins" else "", color = Color(0xFFFFD1D6), fontSize = 13.sp, modifier = Modifier.height(22.dp).padding(top = 2.dp))
        Spacer(Modifier.height(8.dp))
        Button(onPay, Modifier.fillMaxWidth().height(54.dp), enabled = amt in 1..Broker.coins.toInt(), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E), disabledContainerColor = Color.White.copy(alpha = .3f), disabledContentColor = Color.White.copy(alpha = .7f))) {
            Icon(painterResource(R.drawable.ic_send), null); Spacer(Modifier.width(8.dp)); Text(if (amt > 0) "Pay ${fm(amt.toDouble(), 0)} coins" else "Enter amount", fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------------------------------------------------------- "You received coins" popup
@Composable
fun ReceivedDialog(item: Incoming, onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone) {
        Card(shape = RoundedCornerShape(28.dp)) {
            Box {
                Confetti(Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    SuccessCheck(100.dp); Spacer(Modifier.height(8.dp))
                    Text(item.title, color = Color.Gray)
                    CountUp(item.amount, MaterialTheme.colorScheme.onSurface, 30)
                    Text(item.sub, color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(16.dp))
                    Button(onDone, Modifier.fillMaxWidth()) { Text("Great") }
                }
            }
        }
    }
}
