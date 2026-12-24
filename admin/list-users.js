// Usage: node list-users.js      -> prints every user with their coins (highest first)
const admin = require("./_init");
admin.firestore().collection("users").get().then(snap => {
  const rows = snap.docs.map(d => d.data()).sort((a, b) => (b.coins || 0) - (a.coins || 0));
  console.log("\nCoins   | Name / username / email");
  rows.forEach(r => console.log(String(Math.round(r.coins || 0)).padEnd(8) + "| " + (r.name || "") + " / @" + (r.username || "") + " / " + (r.email || "")));
  console.log("\nTotal users: " + rows.length); process.exit(0);
}).catch(e => { console.error(e.message); process.exit(1); });
