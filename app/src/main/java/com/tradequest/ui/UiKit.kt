package com.tradequest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.data.Order
import com.tradequest.data.Quote
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Up = Color(0xFF0B9A6D); val Dn = Color(0xFFE0394A)
fun fm(d: Double, dp: Int = 2): String = String.format(Locale.US, "%,.${dp}f", d)
fun sg(d: Double) = (if (d >= 0) "+" else "") + fm(d)
fun pc(d: Double) = if (d >= 0) Up else Dn
fun pct(a: Double, b: Double) = if (b != 0.0) sg(a / b * 100) + "%" else "0.00%"
fun dstr(t: Long): String = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(t))
fun dday(t: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(t))

@Composable fun SectionTitle(t: String) =
    Text(t.uppercase(), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(20.dp, 20.dp, 20.dp, 6.dp))

@Composable fun IconBox(icon: ImageVector, color: Color, size: Int = 40) =
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = .15f)), Alignment.Center) { Icon(icon, null, tint = color) }

@Composable fun KV(k: String, v: String, color: Color = Color.Unspecified) =
    Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.SpaceBetween) { Text(k, color = Color.Gray); Text(v, fontWeight = FontWeight.SemiBold, color = color) }

@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth().padding(16.dp, 6.dp)) { Column(Modifier.padding(vertical = 4.dp), content = content) }

@Composable fun Empty(t: String) = Text(t, Modifier.fillMaxWidth().padding(24.dp), color = Color.Gray)

@Composable fun MenuRow(icon: ImageVector, color: Color, title: String, sub: String = "", onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp, 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBox(icon, color)
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Medium); if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = Color.Gray) }
        Icon(Icons.Filled.ChevronRight, null, tint = Color.Gray)
    }

@Composable fun Tile(icon: ImageVector, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.clickable(onClick = onClick).padding(8.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) { IconBox(icon, color); Text(label, fontSize = 12.sp) }

@Composable fun Hero(title: String, value: String, stats: List<Pair<String, String>>, action: @Composable (() -> Unit)? = null) =
    Box(Modifier.padding(16.dp, 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF0E7490), Color(0xFF2563EB)))).padding(16.dp)) {
        Column {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                Column { Text(title, color = Color.White.copy(alpha = .85f), fontSize = 13.sp); Text(value, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold) }
                action?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                stats.forEach { (k, v) -> Column(Modifier.weight(1f)) { Text(k, color = Color.White.copy(alpha = .8f), fontSize = 11.sp); Text(v, color = Color.White, fontWeight = FontWeight.Bold) } }
            }
        }
    }

@Composable fun <T> Chips(items: List<T>, sel: T, label: (T) -> String, onSel: (T) -> Unit) =
    LazyRow(contentPadding = PaddingValues(16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { FilterChip(selected = it == sel, onClick = { onSel(it) }, label = { Text(label(it)) }) }
    }

@Composable fun QuoteRow(q: Quote, onClick: () -> Unit) {
    val c = Color.hsv(q.s.sym.hashCode().mod(360).toFloat(), .6f, .75f)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.copy(alpha = .16f)), Alignment.Center) { Text(q.s.sym.take(2), color = c, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        Column(Modifier.weight(1f)) { Text(q.s.name, fontWeight = FontWeight.SemiBold); Text("${q.s.sym} · ${q.s.sector}", fontSize = 12.sp, color = Color.Gray) }
        Column(horizontalAlignment = Alignment.End) { Text(fm(q.ltp), fontWeight = FontWeight.SemiBold); Text(sg(q.chg) + "%", color = pc(q.chg), fontSize = 12.sp) }
    }
}

val TYPE_LABEL = mapOf('D' to "Delivery", 'I' to "Intraday", 'O' to "Options", 'M' to "SIP")

@Composable fun OrderRow(o: Order, onClick: (() -> Unit)? = null) =
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp, 10.dp), Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text((if (o.side == 'B') "Buy " else "Sell ") + o.sym + (if (o.type == 'M') "" else " × ${o.qty}"), fontWeight = FontWeight.SemiBold)
            Text("${TYPE_LABEL[o.type]} · ${o.exch} · ${dstr(o.time)}", fontSize = 12.sp, color = Color.Gray)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(fm(o.price))
            if (o.status == "EXECUTED") Text("fees " + fm(o.charges), fontSize = 12.sp, color = Color.Gray)
            else Text(o.status.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = Dn)
        }
    }
