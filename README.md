<div align="center">

<img src="docs/banner.svg" alt="TradeQuest banner with candlestick chart" width="100%"/>

**Practise stocks, options and SIPs with virtual coins, on Android and Windows.**

<a href="https://github.com/Rahul-Dahale/TradeQuest/releases/latest"><img src="https://img.shields.io/badge/%E2%AC%87%20Download-Latest%20release-0F766E?style=for-the-badge&logo=android&logoColor=white" alt="Download latest release"/></a>

<img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+"/>
<img src="https://img.shields.io/badge/Windows-desktop-0078D6?logo=windows&logoColor=white" alt="Windows"/>
<img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin and Compose"/>
<img src="https://img.shields.io/badge/Firebase-Auth%20%2B%20Firestore-FFCA28?logo=firebase&logoColor=black" alt="Firebase"/>
<img src="https://img.shields.io/github/license/Rahul-Dahale/TradeQuest" alt="License"/>

<br/><br/>
<img src="docs/candles.gif" width="640" alt="Animated candlestick chart illustration"/>

</div>

<img src="docs/divider.svg" width="100%" alt=""/>

## ✨ Features

| | |
|---|---|
| 📡 **Market data** | 40+ NSE stocks, Nifty, Sensex, sector indices and India VIX from Yahoo Finance's public feed (usually about 15 minutes delayed). Falls back to a simulator when offline |
| 📈 **Charts** | Candle, line, area and bar; 1/5/15-candle and 1/3/5-month views; zoom, time axis, moving averages, Bollinger, volume, RSI, MACD |
| 🔎 **Explore** | Search by company or symbol, plus screeners: gainers, losers, trending, momentum, RSI oversold and more |
| 🧾 **Paper trading** | NSE/BSE, delivery or intraday (5x), market and limit orders, stop-loss, and realistic charges |
| 🧮 **Options** | Index option chains with Black-Scholes model premiums, delta and theta (not live exchange option prices) |
| 🤖 **Signals** | Big-move-day probability, breakout watch and simulated 10-candle odds |
| 🕯 **Learn** | Pattern scanner, pattern pictures, options tutorial with payoff lab and quiz |
| 💼 **Portfolio** | Returns, sector allocation, holdings, positions, SIPs, IPOs and reports |
| 🪙 **Coins** | 1,000,000 practice coins to start, timer rewards, referrals and QR transfers |
| 🔐 **Security** | Email login, PIN lock, optional fingerprint unlock (Android) |
| 🎨 **Look** | Light, dark and auto themes |

## 🖼 Screenshots

### Windows app
*Captured from the app with demo data; the prices are not real.*

| Home | Stock chart |
|---|---|
| <img src="docs/screenshots/win-home.png" alt="Home"/> | <img src="docs/screenshots/win-stock.png" alt="Stock chart"/> |
| **Options** | **Learn** |
| <img src="docs/screenshots/win-options.png" alt="Options"/> | <img src="docs/screenshots/win-learn.png" alt="Learn"/> |

### Android app
*Design previews of the new interface with sample data. They are drawn mockups, not captures from a phone.*

<p align="center">
<img src="docs/screenshots/login.png" width="15%" alt="Login"/>
<img src="docs/screenshots/home.png" width="15%" alt="Home"/>
<img src="docs/screenshots/stock.png" width="15%" alt="Stock"/>
<img src="docs/screenshots/portfolio.png" width="15%" alt="Portfolio"/>
<img src="docs/screenshots/options.png" width="15%" alt="Options"/>
<img src="docs/screenshots/account.png" width="15%" alt="Account"/>
</p>

<img src="docs/divider.svg" width="100%" alt=""/>

## 🚀 Build it yourself

1. Follow [FIREBASE_SETUP.md](FIREBASE_SETUP.md) and save `google-services.json` in `app/`.
2. **Android:** run `gradlew.bat assembleDebug` (Mac/Linux: `./gradlew assembleDebug`). The APK is in `app/build/outputs/apk/debug/`.
3. **Windows:** copy `google-services.json` into `desktop/` and run `Start TradeQuest.bat` (needs Python).

Full steps, including GitHub Actions builds, are in [GUIDE.md](GUIDE.md).

## 📁 Project layout

| Folder | Contents |
|---|---|
| `app/` | Android app (Kotlin, Jetpack Compose) |
| `desktop/` | Windows app (Python and a local web window) |
| `ml/` | Offline training for volatility and breakout signals |
| `admin/` | Owner tools (Node.js) |

## 🎯 About predictions

Next-day price direction showed no reliable edge in testing (about 50%), so treat every signal as a learning aid.

## 🙏 Credits

The replay-simulation idea comes from [day-trader-skill](https://github.com/jakeschincariol/day-trader-skill). Desktop charts use TradingView Lightweight Charts.

## ⚠️ Disclaimer

TradeQuest is for education. All trades use virtual coins and IPO companies are fictional. Nothing here is investment advice, and the project is not affiliated with any exchange or broker.

## 📄 License

[MIT](LICENSE). If you like the project, give it a ⭐
