# Owner-only tools (only you can use these)

These work because only YOU can open your Firebase project and download its private key.
Friends who use the app cannot do any of this.

## A) Change coins from the Firebase console (no code)
1. console.firebase.google.com > your project > Build > Firestore Database > Data.
2. Open `users`. Every person is one document. The `coins` field shows how many coins they have (read it here).
3. To change someone's coins, open their document and click **Add field**:
   - To add or remove coins: field `adminAdjust`, type **number**, value `500` (add) or `-200` (remove).
   - To set an exact amount: field `adminSetCoins`, type **number**, value `25000`.
4. Save. The app applies it within seconds if the person has the app open, otherwise the next time they open it.
   The app then removes the field and records "Coins added by admin" in their Ledger.
   Do not edit the `coins` or `data` fields themselves; the app overwrites them.

## B) Change coins or passwords with scripts (needs Node.js, free)
1. Install Node.js from nodejs.org. In this `admin` folder run: `npm install`
2. Firebase console > Project settings (gear) > **Service accounts** > **Generate new private key**.
   Save the downloaded file as `admin/serviceAccountKey.json`. Never share it or upload it anywhere.
3. Commands (run inside the `admin` folder):
   - See everyone's coins:        `node list-users.js`
   - Set exact coins:             `node set-coins.js friend@gmail.com set 25000`
   - Add / remove coins:          `node set-coins.js friend@gmail.com add 500`
   - Change someone's password:   `node set-password.js friend@gmail.com NewPass123`

## C) Passwords from the console
The console itself can only email a reset link: Authentication > Users > the 3 dots on a user > **Reset password**.
To type a new password for someone directly, use `set-password.js` above.

## Accounts made before this update
Old accounts used `username@tradequest.app` as the email. They can still log in by typing that address,
but password-reset emails cannot reach them. Use `set-password.js` for those, or delete them under
Authentication > Users and let people sign up again with a real email.

## D) Fix a missed referral
If a friend used someone's code but the referrer never got the bonus (for example the new rules were not published yet):
`node credit-referral.js referrer@gmail.com friend@gmail.com`
The referrer's app then credits the bonus and lists the friend under Rewards & referrals.

## Referral rewards that were not recorded
Referral bonuses are tracked automatically for sign-ups made after the latest rules were published.
If a friend used someone's code earlier and the Rewards page shows nothing, credit it by hand:
`node set-coins.js owner@gmail.com add 5000` (once per friend).
