// Loads your private service-account key. NEVER share or upload serviceAccountKey.json.
const admin = require("firebase-admin");
let key;
try { key = require("./serviceAccountKey.json"); }
catch (e) { console.error("Missing admin/serviceAccountKey.json. See ADMIN_GUIDE.md step 2."); process.exit(1); }
admin.initializeApp({ credential: admin.credential.cert(key) });
module.exports = admin;
