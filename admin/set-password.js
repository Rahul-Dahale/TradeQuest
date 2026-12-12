// Usage: node set-password.js someone@gmail.com NewPassword123   (password: at least 6 characters)
const admin = require("./_init");
const [email, pw] = process.argv.slice(2);
if (!email || !pw || pw.length < 6) { console.log("Usage: node set-password.js email newPassword(min 6 chars)"); process.exit(1); }
admin.auth().getUserByEmail(email)
  .then(u => admin.auth().updateUser(u.uid, { password: pw }))
  .then(() => { console.log("Password changed for " + email); process.exit(0); })
  .catch(e => { console.error(e.message); process.exit(1); });
