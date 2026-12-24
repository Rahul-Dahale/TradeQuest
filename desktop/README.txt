TRADEQUEST FOR WINDOWS
======================
The same TradeQuest as the phone app, for your PC: same login, same account, same coins and trades.
Real NSE prices (about 15 minutes delayed), charts, paper trading, options, volatility and breakout signals, pattern lessons and the options tutorial.

WHAT YOU NEED (once)
1. Windows 10 or 11 with Microsoft Edge or Chrome (Edge is already installed).
2. Python 3.10 or newer: https://www.python.org/downloads/  (tick "Add python.exe to PATH"). No extra packages are needed.
3. Your Firebase file google-services.json: the same file you used for the Android app (it is at app\google-services.json in the project, or download it from the Firebase console).
   Copy it into THIS folder, next to "Start TradeQuest.bat".

RUN IT
Double-click "Start TradeQuest.bat". A TradeQuest window opens. Log in with the same email and password as on your phone, or create an account here.
Keep the black console window open while you use the app. To stop, click "Quit TradeQuest" on the Account page (closing the window also stops it after about 2 minutes).

OPTIONAL: MAKE A SINGLE .EXE
Double-click "Build EXE.bat". When it finishes you get dist\TradeQuest.exe. Put google-services.json in the same folder as the .exe and double-click it.
(Windows may show a SmartScreen warning for programs it does not know: choose More info, then Run anyway. The program is built on your own PC.)

OPTIONAL: BACKUP PRICE FEED
Copy settings.json.example to settings.json and put your key after backup_feed_key. It is only used if the main price feed fails.

SAME ACCOUNT AS THE PHONE: IMPORTANT
- Use one device at a time. The phone app reads your account when you open it or log in. If you leave the phone app open on an old screen, its next save can overwrite trades you made on the PC.
- Works here: login and sign-up, buying and selling (delivery and intraday, market and limit, stop-loss), options (buy and exit), watchlist, portfolio, orders, ledger, notifications, charts, signals, patterns, lessons.
- Phone only: IPO applications, SIP set-up and auto-debit, free coin rewards, QR coin transfers, referral claims, BSE orders, change password, delete account. They stay safe in your account and are shown here when they exist.
- Limit orders, stop-losses and end-of-day square-off only run while this program (or the phone app) is open.

PRIVACY
The program runs only on your PC (127.0.0.1). It talks to Google (login and your account data) and Yahoo Finance (prices). If you choose "Stay signed in", a refresh token is saved in %APPDATA%\TradeQuest\session.json; untick it on a shared PC.

PRICES AND SIGNALS
Prices come from an unofficial public feed that can change or fail; the status line at the bottom left shows what is happening. Predictions have no reliable edge for next-day direction (about 50% in testing); the volatility and breakout signals are the useful ones, and the app explains their tested accuracy. Practice coins only, not investment advice.

TROUBLESHOOTING
- "google-services.json was not found": copy it into this folder.
- "Wrong email or password": use the same email and password as the phone app, or use "Forgot password".
- "No internet": check your connection; Google and Yahoo must be reachable.
- Prices say "Waiting": the feed may be blocked on your network. Try another network.
- Window does not open: open http://127.0.0.1:PORT/ (the address is printed in the console) in your browser.
