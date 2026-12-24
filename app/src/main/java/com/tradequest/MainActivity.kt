package com.tradequest

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tradequest.data.*
import com.tradequest.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Broker.init(this); Lock.init(this)
        setContent {
            val dark = when (Prefs.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF042F2E), background = Color(0xFF0B1220), surface = Color(0xFF0B1220), surfaceVariant = Color(0xFF17233A), secondaryContainer = Color(0xFF134E4A))
                else lightColorScheme(primary = Color(0xFF0F766E), background = Color(0xFFF5F8FA), surface = Color(0xFFF5F8FA), surfaceVariant = Color(0xFFFFFFFF), secondaryContainer = Color(0xFFCCFBF1)),
                shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp))) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(Unit) { Market.start(scope) }
                    // boot -> welcome / login / signup -> set PIN (first time on this phone) -> main. PIN lock on every open.
                    var stage by remember { mutableStateOf("boot") }
                    LaunchedEffect(Unit) {
                        stage = if (Cloud.signedIn && Cloud.pull()) { Cloud.startWatch(); if (Lock.hasPin()) "lock" else "setpin" } else "welcome"
                    }
                    // limit orders, SIP auto-debit and IPO allotment are checked every second while the app is open
                    LaunchedEffect(Unit) { while (true) { delay(1000); if (stage == "main" && Broker.username.isNotEmpty()) Broker.process() } }
                    // lock again if the app was in the background for more than 2 minutes
                    val away = remember { longArrayOf(0L) }
                    val owner = LocalLifecycleOwner.current
                    DisposableEffect(owner) {
                        val ob = LifecycleEventObserver { _, e ->
                            if (e == Lifecycle.Event.ON_STOP) away[0] = System.currentTimeMillis()
                            else if (e == Lifecycle.Event.ON_START && stage == "main" && away[0] > 0 && System.currentTimeMillis() - away[0] > 120_000 && Lock.hasPin()) stage = "lock"
                        }
                        owner.lifecycle.addObserver(ob); onDispose { owner.lifecycle.removeObserver(ob) }
                    }
                    val enter = { Cloud.startWatch(); stage = if (Lock.hasPin()) "main" else "setpin" }
                    when (stage) {
                        "boot" -> {}
                        "welcome" -> WelcomeScreen({ stage = "login" }, { stage = "signup" })
                        "login" -> LoginScreen({ stage = "welcome" }, { stage = "signup" }) { enter() }
                        "signup" -> SignupScreen({ stage = "welcome" }, { stage = "login" }) { enter() }
                        "setpin" -> SetPinScreen { stage = "main" }
                        "lock" -> LockScreen({ stage = "main" }) { scope.launch { Lock.clear(); Cloud.signOut(); stage = "welcome" } }
                        else -> MainShell { scope.launch { Cloud.signOut(); stage = "welcome" } }
                    }
                }
            }
        }
    }
}
