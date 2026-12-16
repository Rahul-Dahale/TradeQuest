<div align="center">

<img src="docs/banner.png" alt="TradeQuest banner" width="100%"/>
<p 
</p>

<br>

<img src="app/src/main/res/drawable-nodpi/logo.png" width="110" alt="TradeQuest icon"/>

<h1 align="center">TradeQuest</h1>
<p align="center"><b>Learn how the stock market works, one trade at a time.</b>
A modern Android app to practise stocks, options and SIPs with free coins.</p>
</br>
</div>

<p align="center">
  <a href="https://github.com/Rahul-Dahale/TradeQuest/releases/download/v1.0.1/TradeQuest_v01.0.2.apk">
    <img src="https://img.shields.io/badge/%E2%AC%87%20Download-TradeQuest.apk-4338CA?style=for-the-badge&logo=android&logoColor=white" alt="Download APK"/>
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?logo=android&logoColor=white" alt="Android"/>
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin"/>
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose"/>
  <img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black" alt="Firebase"/>
  <img src="https://img.shields.io/github/license/Rahul-Dahale/TradeQuest" alt="License"/>
  <img src="https://img.shields.io/github/v/release/Rahul-Dahale/TradeQuest?label=version" alt="Latest release"/>
</p>

---

## 📲 Download and install

1. Tap **Download TradeQuest.apk** above (or open the [latest release](https://github.com/Rahul-Dahale/TradeQuest/releases/latest)).
2. Open the downloaded file on your Android phone.
3. If asked, allow **Install unknown apps** for your browser or file manager.
4. Open **TradeQuest**, create an account, and start trading with 10,000 free coins.

> Requires Android 7.0 (API 24) or newer and an internet connection.

## ✨ Features

| | |
|---|---|
| 🔐 **Accounts & security** | Email + password sign-up, forgot-password by email, show/hide password, 4-digit **PIN lock** on every open |
| 📈 **Stocks & charts** | Candlestick, line, area and bar charts with 1 / 5 / 15-candle timeframes, moving averages, Bollinger bands, volume, RSI and MACD, touch-to-read prices, plain-language chart signals and a built-in strategy guide. Nifty 50, Sensex and Nifty Bank open their own index charts |
| 🛒 **Trading** | Full order ticket: **NSE / BSE**, Delivery or Intraday (5x), Market or **Limit** orders, **Day / IOC** validity, **disclosed quantity** and **stop-loss** on intraday trades, with realistic brokerage, STT, stamp duty, exchange fees and GST shown before you confirm |
| 🔔 **Notifications** | A bell with alerts for buys and sells, limit orders, stop-loss triggers, SIP auto-debits, IPO results and coin transfers |
| 🧾 **Orders** | Open (pending) orders you can cancel, plus executed and cancelled history with full order details |
| 🚀 **IPO** | Browse IPOs, apply with lots, and track allotment and refunds |
| 🧭 **Screeners** | Top gainers & losers, trending, most bought, Open = Low, intraday recovery, momentum burst, RSI oversold, bullish crossover, exchange arbitrage |
| 🧮 **Options** | Option chain for Nifty 50, Sensex and Nifty Bank with buy and exit |
| 🔁 **SIP & mutual funds** | A separate SIP section: start monthly SIPs, automatic monthly debit, stop, resume or redeem. SIPs are kept apart from the stock portfolio |
| 💼 **Portfolio** | Current value, total and 1-day returns, sector allocation, holdings, positions, options and SIPs with P&L |
| 📑 **Reports** | Ledger, transactions, profit & loss, tax, tax-loss harvesting, dividends, bill, contracts, margin, retention, interest |
| 🛠 **Account actions** | Corporate actions, margin pledge, MTF and post-trade authorisation, revoke scripts, fraud report |
| 🪙 **Coins** | 10,000 free coins to start, 1,000 free coins from a 5-second timer, and **5,000 coins for both people** when a referral code is used |
| 📷 **QR coin transfer** | Every account has its own QR code. Scan a friend's code to send coins, with animated success screens (PhonePe-style) |
| 🗑 **Account control** | Change password, change PIN, log out, or delete your account for good from Profile |
| 🎨 **Look & feel** | Light, dark and auto theme, first-time tutorial, clean card-based design |
| ☁️ **Cloud sync** | Your account, coins, holdings and orders follow you to any phone through Firebase |


## 🖼 Screenshots

<p align="center">
  <img src="docs/screenshots/login.png" width="15%" alt="Login"/>
  <img src="docs/screenshots/home.png" width="15%" alt="Home"/>
  <img src="docs/screenshots/stock.png" width="15%" alt="Stock chart"/>
  <img src="docs/screenshots/portfolio.png" width="15%" alt="Portfolio"/>
  <img src="docs/screenshots/options.png" width="15%" alt="Options"/>
  <img src="docs/screenshots/account.png" width="15%" alt="Account"/>
</p>

## 🧱 Built with

- **Kotlin** and **Jetpack Compose** (Material 3) for the whole UI
- **Firebase Authentication** (email + password) and **Cloud Firestore** for accounts and data
- **ZXing** for QR code creation and scanning
- Coroutines and Compose state for live price updates

## ⚠️ Disclaimer

TradeQuest is an educational project for practising trading with virtual coins. Company names are fictional and prices are generated for learning, so nothing in the app is investment advice. It is not affiliated with any exchange, broker or financial institution.

## If you like the project, please give it a ⭐

## 📄 License

Released under the [MIT License](LICENSE).
