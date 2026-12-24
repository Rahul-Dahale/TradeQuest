# TradeQuest: compile and upload guide

This guide takes you from the unzipped folder to a working APK and a GitHub repository. Windows commands come first; Mac and Linux differences are noted.

## 0. What you have

| Part | Where | Runs on |
|---|---|---|
| Mobile app (live paper trading, predictions, lessons) | `app/` and the Gradle files in the root | Android phone (built with Android Studio or GitHub Actions) |
| ML project (volatility and breakout model) | `ml/` | Your PC, with Python |
| TradeQuest for Windows (same login and account as the phone) | `desktop/` | Windows PC, with Python |
| PC owner tools (coins and passwords) | `admin/` | Your PC, with Node.js |

## 1. Install once

1. **Git**: git-scm.com
2. **Android Studio** (includes the Java it needs): developer.android.com/studio. In Settings, Build Tools, Gradle, set Gradle JDK to 17 or 21.
3. **Python 3.10 or newer**: python.org (tick "Add to PATH").
4. **Node.js LTS**: nodejs.org (only for the `admin/` tools).

## 2. Firebase (the app needs it to build)

Follow `FIREBASE_SETUP.md`. In short: create a free Firebase project, enable Email/Password sign-in, create Firestore with the rules from `firestore.rules`, add an Android app with package name `com.tradequest`, and save the downloaded file as **`app/google-services.json`**. Without it the build fails. The file is git-ignored, so it will never be uploaded by accident.

## 3. Build the APK on your PC

1. Optional backup price feed: copy `local.properties.example` to `local.properties` and put your key after `BACKUP_FEED_KEY=`. Leave it empty if you have none.
2. Open Android Studio, choose **Open**, pick this folder, and wait for Gradle sync (the first time takes several minutes and needs internet).
3. Menu **Build, Build Bundle(s) / APK(s), Build APK(s)**. The file appears at `app/build/outputs/apk/debug/app-debug.apk`.
4. Command-line alternative: `gradlew.bat assembleDebug` (Mac and Linux: `./gradlew assembleDebug`).
5. Copy the APK to your phone, allow "install unknown apps" for your file manager, and install it.

On the home screen the status line shows "LIVE", "Market closed" or "Offline · showing simulated prices".
Note: I could not compile the app in my environment (no Android SDK there), so the first build may show a compile error. If it does, copy the first red error line to me and I will fix it.

## 4. Upload to GitHub

Create an empty repository on github.com (**Private** is recommended). Then, in this folder:

```
git init
git add .
git status
```
Check the list: it must NOT contain `google-services.json`, `serviceAccountKey.json`, `local.properties`, or anything under `ml/data/`. They are git-ignored, so they should not appear. Then:

```
git commit -m "TradeQuest: live paper trading, predictions and ML project"
git branch -M main
git remote add origin https://github.com/YOUR_NAME/TradeQuest.git
git push -u origin main
```
GitHub asks you to sign in through the browser the first time.

## 5. Build the APK online (GitHub Actions)

1. In the repository: **Settings, Secrets and variables, Actions, New repository secret**.
2. Secret `GOOGLE_SERVICES_JSON` = your `app/google-services.json` encoded in base64.
   - Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json")) | Set-Clipboard`, then paste.
   - Mac: `base64 -i app/google-services.json | pbcopy`. Linux: `base64 -w0 app/google-services.json`.
3. Optional secret `BACKUP_FEED_KEY` = your backup feed key.
4. Run it: **Actions, Build APK, Run workflow**. Or publish a release: `git tag v1.0` then `git push origin v1.0`.
5. Download `TradeQuest.apk` from the run's **Artifacts**, or from **Releases** when you pushed a tag.

This is a debug build, fine for personal use. A Play Store release needs release signing, which this guide does not cover.

## 6. The ML project (on your PC)

```
cd ml
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
```
(Mac and Linux: `source .venv/bin/activate`.)

1. Put your data in `ml/data/` using the layout in `ml/README.md`.
2. `python load.py` should print about 53 stocks and 122 indices.
3. More history (2022 onward): set your key, then run the downloader.
   - PowerShell: `$env:BACKUP_FEED_KEY="your_key"`. Mac and Linux: `export BACKUP_FEED_KEY=your_key`.
   - `python fetch_history.py --check`, then `python fetch_history.py` (about 8 minutes on a free plan).
4. `python final.py` trains, prints the honest test results, and writes `model.json`.
5. `python export_kotlin.py` copies the new numbers into the app. Rebuild the app (step 3), then commit and push.

## 7. PC owner tools (admin)

```
cd admin
npm install
```
In the Firebase console, open Project settings, Service accounts, Generate new private key, and save it as `admin/serviceAccountKey.json` (never share or upload it). Then, for example, `node list-users.js` or `node set-coins.js friend@gmail.com add 500`. Full list in `admin/ADMIN_GUIDE.md`.

## 7b. TradeQuest for Windows (same login as the phone)

Folder `desktop/`. It signs in to the same Firebase project and reads and writes the same account data as the phone app.

1. Copy `app\google-services.json` into the `desktop` folder (it is git-ignored).
2. Double-click `Start TradeQuest.bat`. A TradeQuest window opens. Log in with your phone email and password.
3. Optional single program: double-click `Build EXE.bat`, which creates `desktop\dist\TradeQuest.exe`. Keep `google-services.json` next to the .exe.
4. Optional backup price feed: copy `settings.json.example` to `settings.json` and add your key.

Use one device at a time: the phone app only sees changes made on the PC when it is opened or logged in again. IPO, SIP, rewards, QR transfers and referral claims stay on the phone. Details are in `desktop/README.txt`.

If you retrain the ML model, run `python desktop/tools/sync_model.py` too, so the Windows app gets the same numbers as the phone.

## 8. Before every push

Never commit: `google-services.json` (also the copy in `desktop/`), `serviceAccountKey.json`, `local.properties`, `desktop/settings.json`, `*.jks` or `*.keystore`, raw data in `ml/data/`, and any API key. If a key is ever pushed by mistake, revoke it at its provider right away and create a new one; deleting the file later does not remove it from the history.

## 9. What to expect

* **Prices:** real NSE prices from an unofficial public feed, usually about 15 minutes delayed. It can change or block without notice. If it fails, the app switches to the backup feed (if you set a key), then to the built-in simulator.
* **Predictions:** next-day direction has no reliable edge (about 50% in testing), and the app says so. The useful signals are the big-move-day probability and the breakout watch. During market hours they use yesterday's completed daily bar, and after about 15:50 India time they include today's.
* **Not run end to end:** the app has not been compiled or run against the live feed by me. The prediction and ML code was tested separately.
* **Not investment advice:** all trading in the app uses practice coins.

## 10. Troubleshooting

| Problem | Fix |
|---|---|
| Gradle sync fails | Set Gradle JDK to 17 or 21; check internet; File, Invalidate Caches, Restart |
| Build error about `google-services.json` | Put the real file at `app/google-services.json` |
| Actions build fails at "Add Firebase config" | The `GOOGLE_SERVICES_JSON` secret is missing or not base64 |
| App says "Offline · showing simulated prices" | No internet, or the price feed is blocked on your network; try mobile data |
| `python load.py` finds 0 stocks | Check the folder names in `ml/README.md` or set `TQ_DATA` |
| `git push` rejected | `git pull --rebase origin main`, then push again |
