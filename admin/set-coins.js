// Usage:
//   node set-coins.js someone@gmail.com set 25000   -> sets their coins to exactly 25000
//   node set-coins.js someone@gmail.com add 500     -> adds 500 coins
//   node set-coins.js someone@gmail.com add -200    -> removes 200 coins
// The app applies it as soon as that person has the app open (or the next time they open it).
const admin = require("./_init");
const [email, mode, amt] = process.argv.slice(2); const n = Number(amt);
if (!email || !["set", "add"].includes(mode) || !Number.isFinite(n) || (mode === "set" && n < 0)) {
  console.log("Usage: node set-coins.js email set|add amount"); process.exit(1); }
admin.auth().getUserByEmail(email)
  .then(u => admin.firestore().collection("users").doc(u.uid).set(mode === "set" ? { adminSetCoins: n } : { adminAdjust: n }, { merge: true }))
  .then(() => { console.log("Done. " + email + ": " + mode + " " + n); process.exit(0); })
  .catch(e => { console.error(e.message); process.exit(1); });
