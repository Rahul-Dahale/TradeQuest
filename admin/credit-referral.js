// Records a referral that was missed (for example because the rules were not published yet).
// Usage: node credit-referral.js referrer@gmail.com newfriend@gmail.com
// The referrer's app credits the referral bonus the next time it is open and lists the friend under Rewards & referrals.
const admin = require("./_init");
const [a, b] = process.argv.slice(2);
if (!a || !b) { console.log("Usage: node credit-referral.js referrer@email friend@email"); process.exit(1); }
(async () => {
  const r = await admin.auth().getUserByEmail(a), n = await admin.auth().getUserByEmail(b);
  const nd = (await admin.firestore().collection("users").doc(n.uid).get()).data() || {};
  await admin.firestore().collection("referrals").doc(n.uid).set({ referrer: r.uid, newUid: n.uid, name: nd.name || "Friend", claimed: false, ts: Date.now() });
  console.log("Referral recorded for " + a + " (friend: " + b + ").");
  process.exit(0);
})().catch(e => { console.error(e.message); process.exit(1); });
