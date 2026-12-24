package com.tradequest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tradequest.R
import com.tradequest.data.Broker
import com.tradequest.data.Cloud
import com.tradequest.data.Lock
import kotlinx.coroutines.launch

private val G = listOf(Color(0xFF0F766E), Color(0xFF0E7490), Color(0xFF2563EB))

@Composable private fun GradientBox(content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(G)), content = content)

@Composable private fun Logo(size: Int) =
    Image(painterResource(R.drawable.logo), null, Modifier.size(size.dp).clip(RoundedCornerShape((size * .22f).dp)))

private fun cleanName(s: String) = s.filter { it.isLetterOrDigit() || it == '_' }.take(15)
private fun validEmail(s: String) = android.util.Patterns.EMAIL_ADDRESS.matcher(s.trim()).matches()

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(), keyboard: KeyboardType = KeyboardType.Password) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = modifier,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Show or hide password") } })
}

@Composable
fun WelcomeScreen(onLogin: () -> Unit, onSignup: () -> Unit) = GradientBox {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Logo(96)
        Spacer(Modifier.height(16.dp))
        Text("TradeQuest", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
        Text("Paper-trade real NSE prices with 1,000,000 coins", color = Color.White.copy(alpha = .9f), fontSize = 16.sp)
        Canvas(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 16.dp)) {
            val pts = listOf(0f to .8f, .15f to .6f, .3f to .7f, .45f to .35f, .6f to .5f, .78f to .2f, .9f to .3f, 1f to .05f)
            val line = Path(); pts.forEachIndexed { i, (x, y) -> if (i == 0) line.moveTo(x * size.width, y * size.height) else line.lineTo(x * size.width, y * size.height) }
            val fill = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(fill, Color.White.copy(alpha = .16f)); drawPath(line, Color.White, style = Stroke(6f))
        }
        Spacer(Modifier.weight(1f))
        Button(onSignup, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E))) { Text("Create account", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onLogin, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("Log in", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun AuthScaffold(title: String, subtitle: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = GradientBox {
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp)) { IconButton(onBack) { Icon(Icons.Filled.ArrowBack, null, tint = Color.White) } }
        Column(Modifier.padding(24.dp, 0.dp, 24.dp, 20.dp)) {
            Logo(56); Spacer(Modifier.height(12.dp))
            Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = Color.White.copy(alpha = .85f))
        }
        Surface(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), content = content)
        }
    }
}

@Composable
fun LoginScreen(onBack: () -> Unit, onSignup: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }; var pw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AuthScaffold("Welcome back", "Log in to continue", onBack) {
        OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(8.dp))
        PasswordField(pw, { pw = it }, "Password")
        Row(Modifier.fillMaxWidth(), Arrangement.End) { TextButton({ forgot = true }) { Text("Forgot password?") } }
        err?.let { Text(it, color = Dn) }
        Spacer(Modifier.height(8.dp))
        Button(enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), onClick = {
            if (!validEmail(email) || pw.isEmpty()) err = "Enter your email and password"
            else { busy = true; scope.launch { val e = Cloud.logIn(email, pw); busy = false; if (e == null) onDone() else err = e } }
        }) { Text(if (busy) "Please wait…" else "Log in", fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) { Text("New here?"); TextButton(onSignup) { Text("Create account") } }
    }
    if (forgot) ForgotDialog(email) { forgot = false }
}

@Composable
private fun ForgotDialog(start: String, done: () -> Unit) {
    var email by remember { mutableStateOf(start) }; var msg by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = done, title = { Text("Reset password") },
        text = { Column {
            Text("Enter the email you signed up with. We'll send you a link to set a new password.")
            OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            msg?.let { Text(it, modifier = Modifier.padding(top = 8.dp)) } } },
        confirmButton = { Button(enabled = !busy, onClick = {
            if (!validEmail(email)) msg = "Enter a valid email address"
            else { busy = true; scope.launch { val e = Cloud.sendReset(email); busy = false; msg = e ?: "Link sent. Check your inbox and spam folder." } }
        }) { Text(if (busy) "Sending…" else "Send link") } },
        dismissButton = { TextButton(done) { Text("Close") } })
}

@Composable
fun SignupScreen(onBack: () -> Unit, onLogin: () -> Unit, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }; var un by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }; var ref by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AuthScaffold("Create account", "Start with 1,000,000 practice coins", onBack) {
        OutlinedTextField(name, { name = it.take(30) }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(un, { un = cleanName(it) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        PasswordField(pw, { pw = it }, "Password (min 6 characters)")
        OutlinedTextField(ref, { ref = cleanName(it) }, label = { Text("Friend's username (optional, +5,000 coins)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Use a real email. You'll need it to reset your password.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
        err?.let { Text(it, color = Dn) }
        Spacer(Modifier.height(12.dp))
        Button(enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), onClick = {
            if (name.trim().length < 2) err = "Enter your name"
            else if (un.length < 3) err = "Username must be 3–15 letters, numbers or _"
            else if (!validEmail(email)) err = "Enter a valid email address"
            else if (pw.length < 6) err = "Password must be at least 6 characters"
            else { busy = true; scope.launch { val e = Cloud.signUp(name.trim(), un, email, pw, ref); busy = false; if (e == null) onDone() else err = e } }
        }) { Text(if (busy) "Please wait…" else "Create account", fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) { Text("Already have an account?"); TextButton(onLogin) { Text("Log in") } }
    }
}

@Composable
fun PasswordForm() {
    var cur by remember { mutableStateOf("") }; var new by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(16.dp)) {
        PasswordField(cur, { cur = it }, "Current password")
        PasswordField(new, { new = it }, "New password (min 6)")
        msg?.let { Text(it, modifier = Modifier.padding(top = 4.dp)) }
        Button({ if (new.length < 6) msg = "New password must be at least 6 characters"
                else scope.launch { msg = Cloud.changePassword(cur, new) ?: "Password updated"; cur = ""; new = "" } }, Modifier.padding(top = 12.dp)) { Text("Update password") }
    }
}

// ---------- PIN lock ----------
@Composable
private fun PinPad(title: String, sub: String, error: String?, onComplete: (String) -> Unit, footer: @Composable () -> Unit = {}) = Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF115E59))))) {
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(pin) { if (pin.length == 4) { val p = pin; pin = ""; onComplete(p) } }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Logo(64); Spacer(Modifier.height(16.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(error ?: sub, color = if (error != null) Color(0xFFFFD1D6) else Color.White.copy(alpha = .85f), fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { repeat(4) { Box(Modifier.size(16.dp).clip(CircleShape).background(if (it < pin.length) Color.White else Color.White.copy(alpha = .3f))) } }
        Spacer(Modifier.height(28.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { k ->
                    if (k.isEmpty()) Spacer(Modifier.size(70.dp))
                    else Box(Modifier.size(70.dp).clip(CircleShape).background(Color.White.copy(alpha = .16f))
                        .clickable { if (k == "⌫") pin = pin.dropLast(1) else if (pin.length < 4) pin += k }, Alignment.Center) { Text(k, color = Color.White, fontSize = 26.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        footer()
    }
}

@Composable
fun SetPinScreen(onDone: () -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf<String?>(null) }
    PinPad(if (first == null) "Create a PIN" else "Confirm your PIN", "You'll use it to unlock the app on this phone", err, {
        if (first == null) { first = it; err = null }
        else if (first == it) { Lock.set(it); onDone() }
        else { first = null; err = "PINs didn't match. Try again" }
    })
}

@Composable
fun LockScreen(onDone: () -> Unit, onForgot: () -> Unit) {
    var err by remember { mutableStateOf<String?>(null) }
    val act = androidx.compose.ui.platform.LocalContext.current as androidx.fragment.app.FragmentActivity
    val ask = {
        val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder().setTitle("Unlock TradeQuest").setNegativeButtonText("Use PIN").build()
        androidx.biometric.BiometricPrompt(act, androidx.core.content.ContextCompat.getMainExecutor(act), object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) { onDone() }
        }).authenticate(info)
    }
    LaunchedEffect(Unit) { if (Lock.bio) ask() }
    PinPad("Enter your PIN", "Welcome back, ${Broker.name.split(" ").firstOrNull() ?: ""}", err, { if (Lock.check(it)) onDone() else err = "Wrong PIN. Try again" },
        footer = { if (Lock.bio) TextButton({ ask() }) { Text("Use fingerprint", color = Color.White) }; TextButton(onForgot) { Text("Forgot PIN? Log in again", color = Color.White) } })
}
