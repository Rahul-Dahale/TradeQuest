package com.tradequest.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import java.security.MessageDigest

/** 4-digit app lock. The PIN is stored (hashed) on this phone only, one per account. */
object Lock {
    private lateinit var sp: SharedPreferences
    fun init(c: Context) { sp = c.getSharedPreferences("tq_lock", Context.MODE_PRIVATE); Prefs.init(sp) }
    private fun uid() = FirebaseAuth.getInstance().currentUser?.uid ?: "none"
    private fun h(p: String) = MessageDigest.getInstance("SHA-256").digest("tq|${uid()}|$p".toByteArray()).joinToString("") { "%02x".format(it) }
    var bio: Boolean
        get() = sp.getBoolean("bio_" + uid(), false)
        set(v) { sp.edit().putBoolean("bio_" + uid(), v).apply() }
    fun hasPin() = sp.contains("pin_" + uid())
    fun set(p: String) { sp.edit().putString("pin_" + uid(), h(p)).apply() }
    fun check(p: String) = sp.getString("pin_" + uid(), null) == h(p)
    fun clear() { sp.edit().remove("pin_" + uid()).apply() }
}

/** Device settings: theme = "auto", "light" or "dark". */
object Prefs {
    private lateinit var sp: SharedPreferences
    var theme by mutableStateOf("auto")
        private set
    fun init(s: SharedPreferences) { sp = s; theme = s.getString("theme", "auto") ?: "auto" }
    fun chooseTheme(t: String) { theme = t; sp.edit().putString("theme", t).apply() }
}
