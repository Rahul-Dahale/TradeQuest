package com.tradequest.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

data class Recipient(val uid: String, val username: String, val name: String)

/**
 * Firebase wiring (free Spark plan): Email/Password login + Firestore. No Cloud Functions.
 * Transfers and referral bonuses are "claimed" by the receiving phone, see firestore.rules.
 */
object Cloud {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private val regs = mutableListOf<ListenerRegistration>()
    private val claiming = mutableSetOf<String>()

    val signedIn get() = auth.currentUser != null

    private fun msg(e: Exception) = when (e) {
        is FirebaseAuthUserCollisionException -> "An account with this email already exists."
        is FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters."
        is FirebaseAuthInvalidUserException, is FirebaseAuthInvalidCredentialsException -> "Wrong email or password."
        is FirebaseNetworkException -> "No internet. Please try again."
        is TimeoutCancellationException -> "The network is slow. Please try again."
        else -> e.message ?: "Something went wrong."
    }

    // ---------- account ----------
    /** Returns null on success, otherwise an error message to show. */
    suspend fun signUp(name: String, u: String, email: String, pw: String, ref: String): String? {
        return try {
            auth.createUserWithEmailAndPassword(email.trim(), pw).await()
            val uid = auth.currentUser!!.uid
            val refUid = if (ref.isNotBlank() && !ref.equals(u, true))
                runCatching { db.collection("usernames").document(ref.lowercase()).get().await().getString("uid") }.getOrNull() else null
            val bonus = refUid != null && refUid != uid
            try {
                db.collection("usernames").document(u.lowercase()).set(mapOf("uid" to uid, "name" to name)).await()
            } catch (e: Exception) {
                runCatching { auth.currentUser?.delete()?.await() }; auth.signOut()
                return "That username is taken. Try another."
            }
            Broker.newAccount(u, name, email.trim(), if (bonus) ref.lowercase() else "")
            if (bonus) runCatching {
                db.collection("referrals").document(uid).set(mapOf("referrer" to refUid, "newUid" to uid, "name" to name, "claimed" to false, "ts" to System.currentTimeMillis())).await()
            }
            pushNow(wait = true); null
        } catch (e: Exception) { msg(e) }
    }

    suspend fun logIn(email: String, pw: String): String? {
        return try {
            auth.signInWithEmailAndPassword(email.trim(), pw).await()
            if (pull()) null else "Account data not found."
        } catch (e: Exception) { msg(e) }
    }

    suspend fun sendReset(email: String): String? = try { auth.sendPasswordResetEmail(email.trim()).await(); null } catch (e: Exception) { msg(e) }

    suspend fun changePassword(current: String, new: String): String? = try {
        val u = auth.currentUser!!
        u.reauthenticate(EmailAuthProvider.getCredential(u.email!!, current)).await()
        u.updatePassword(new).await(); null
    } catch (e: Exception) { msg(e) }

    /** Permanently deletes this account and its data. Needs the password again for safety. */
    suspend fun deleteAccount(password: String): String? = try {
        val u = auth.currentUser!!
        u.reauthenticate(EmailAuthProvider.getCredential(u.email!!, password)).await()
        stopWatch(); job?.cancel()
        runCatching { db.collection("usernames").document(Broker.username.lowercase()).delete().await() }
        db.collection("users").document(u.uid).delete().await()
        Lock.clear()
        u.delete().await()
        Broker.resetLocal(); null
    } catch (e: Exception) { msg(e) }

    suspend fun signOut() {
        stopWatch(); claiming.clear()
        withTimeoutOrNull(3000) { pushNow(wait = true) }
        auth.signOut(); Broker.resetLocal()
    }

    fun updateName(name: String) {
        if (!signedIn || Broker.username.isEmpty()) return
        scope.launch { runCatching { db.collection("usernames").document(Broker.username.lowercase()).set(mapOf("name" to name), SetOptions.merge()).await() } }
    }

    // ---------- data sync ----------
    /** Loads this person's saved state. Falls back to the copy cached on the phone when offline. */
    suspend fun pull(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            val js = db.collection("users").document(uid).get().await().getString("data")
            if (js != null) { Broker.loadJson(js); true } else false
        } catch (e: Exception) {
            Broker.cached()?.let { Broker.loadJson(it); true } ?: false
        }
    }

    /** Called after every change. Waits 1.2 s so many quick changes become one write. */
    fun push(@Suppress("UNUSED_PARAMETER") js: String) {
        if (!signedIn) return
        job?.cancel(); job = scope.launch { delay(1200); pushNow() }
    }

    suspend fun pushNow(js: String = Broker.toJson(), wait: Boolean = false, clear: Boolean = false) {
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val m = mutableMapOf<String, Any>("coins" to Broker.coins, "name" to Broker.name, "username" to Broker.username,
                "email" to Broker.email, "data" to js, "updated" to System.currentTimeMillis())
            if (clear) { m["adminAdjust"] = 0; m["adminSetCoins"] = FieldValue.delete() }
            val t = db.collection("users").document(uid).set(m, SetOptions.merge())
            if (wait) t.await()
        }
    }

    // ---------- live listeners: admin changes, incoming transfers, referral bonuses ----------
    fun startWatch() {
        val uid = auth.currentUser?.uid ?: return
        stopWatch()
        regs += db.collection("users").document(uid).addSnapshotListener { s, _ ->
            if (s == null || !s.exists()) return@addSnapshotListener
            val add = s.getDouble("adminAdjust") ?: 0.0
            val set = s.getDouble("adminSetCoins")
            if (add != 0.0 || set != null) { Broker.applyAdmin(set, add); scope.launch { pushNow(clear = true) } }
        }
        regs += db.collection("transfers").whereEqualTo("to", uid).whereEqualTo("claimed", false).addSnapshotListener { qs, _ ->
            qs?.documents?.forEach { d -> scope.launch { claim(d, true) } }
        }
        regs += db.collection("referrals").whereEqualTo("referrer", uid).addSnapshotListener { qs, e ->
            if (e != null || qs == null) { Broker.refError = "Could not load your referrals. Check your internet and that the latest Firestore rules are published."; return@addSnapshotListener }
            Broker.refError = null
            val list = qs.documents.map { d -> RefInfo(d.getString("name") ?: "Friend", d.getLong("ts") ?: 0L, d.getBoolean("claimed") == true) }.sortedByDescending { it.t }
            Broker.referrals.clear(); Broker.referrals.addAll(list)
            qs.documents.filter { it.getBoolean("claimed") != true }.forEach { d -> scope.launch { claim(d, false) } }
        }
    }
    private fun stopWatch() { regs.forEach { it.remove() }; regs.clear() }

    /** Marks the document as claimed first (it can only be claimed once), then credits the coins. */
    private suspend fun claim(d: DocumentSnapshot, transfer: Boolean) {
        if (!claiming.add(d.reference.path)) return
        try {
            d.reference.update("claimed", true).await()
            if (transfer) {
                val amt = (d.getLong("amount") ?: 0L).toInt(); val who = d.getString("fromName") ?: "a friend"; val user = d.getString("fromUser") ?: ""
                if (amt > 0) Broker.credit(amt, "Received from $who (@$user)", "Coins received", "From $who (@$user)")
            } else {
                val who = d.getString("name") ?: "Your friend"
                Broker.credit(Broker.REFERRAL_BONUS, "Referral bonus: $who joined", "Referral bonus", "$who joined with your username")
            }
        } catch (e: Exception) { claiming.remove(d.reference.path) }
    }

    // ---------- QR payments ----------
    suspend fun findUser(username: String): Recipient? = runCatching {
        val d = db.collection("usernames").document(username.lowercase()).get().await()
        val uid = d.getString("uid")
        if (!d.exists() || uid == null) null else Recipient(uid, username.lowercase(), d.getString("name") ?: "@${username.lowercase()}")
    }.getOrNull()

    /** Sends coins. Runs as one online transaction, so either everything happens or nothing does. */
    suspend fun sendCoins(to: Recipient, amount: Int): String? {
        val uid = auth.currentUser?.uid ?: return "Please log in again."
        if (to.uid == uid) return "You can't send coins to yourself."
        if (amount < 1) return "Enter an amount."
        if (amount > Broker.coins) return "Not enough coins."
        Broker.debitTransfer(amount, to.username, to.name)
        return try {
            val userRef = db.collection("users").document(uid); val tRef = db.collection("transfers").document()
            withContext(NonCancellable) {
                withTimeout(20_000) {
                    db.runTransaction(Transaction.Function<Void?> { tx ->
                        tx.get(userRef)
                        tx.set(tRef, mapOf("from" to uid, "to" to to.uid, "amount" to amount, "fromName" to Broker.name, "fromUser" to Broker.username,
                            "toUser" to to.username, "claimed" to false, "ts" to System.currentTimeMillis()))
                        tx.set(userRef, mapOf("coins" to Broker.coins, "data" to Broker.toJson(), "updated" to System.currentTimeMillis()), SetOptions.merge())
                        null
                    }).await()
                }
            }
            Broker.cacheOnly(); null
        } catch (e: Exception) { Broker.refundTransfer(amount); msg(e) }
    }
}
