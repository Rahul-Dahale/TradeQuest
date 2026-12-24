# TradeQuest ML project: volatility and breakout signals

Offline training code for the signals shown in the app's "Volatility and breakout watch" panel.
It runs on a PC with Python. The phone never trains anything: it only uses the numbers in `model.json`, which are copied into `app/.../data/Signals.kt`.

## Results (data the model never saw)

| Question | Result |
|---|---|
| Next-day direction | 50 to 51% (AUC 0.50). No edge, so the app does not rely on it. |
| Big-move day tomorrow (range over 1.2x normal, base rate 35%) | AUC 0.66 (stocks 2019-22) and 0.70 (indices Jul-Dec 2026). The top fifth of calls were big days about 58% of the time, the bottom fifth 17 to 21%. Calibrated. |
| Expected range in % | No better than ATR14, so ATR is used. |
| Breakout setup (close above the 20-day high within 5 days, base rate 21%) | Distance to the high alone gives AUC 0.83. A calibrated table is used. |
| Follow-through after a breakout close | About 50% higher after 5 days, with or without volume. No edge. |

Shuffled-label sanity check: AUC 0.50, so the pipeline does not leak the future.

## Setup

```
cd ml
python3 -m venv .venv
.venv\Scripts\activate          (Windows)   or   source .venv/bin/activate   (Mac/Linux)
pip install -r requirements.txt
```

## Data (not stored in the repo; put it in `ml/data/`)

```
ml/data/stocks/*.csv                      one file per stock: Date,Symbol,Series,Prev Close,Open,High,Low,Last,Close,VWAP,Volume,...
ml/data/Indian Stock Market Data.csv      Date,Company,Open,High,Low,Close,Adj Close,Volume (50 stocks, 2017 to Jan 2022)
ml/data/indices/*.csv                     NSE index history, one file per index (Date,Open,High,Low,Close,Shares Traded,Turnover)
ml/history/*.csv                          optional, created by fetch_history.py (2022 onward)
```
The stock files used here come from the public NSE-Data repository (`Nifty50 Stocks 20 Year Data`). Another folder can be used with the `TQ_DATA` environment variable.
Do not commit raw data to a public repo: check each source's terms first. `data/` and `history/` are git-ignored.

## Commands

| Step | Command |
|---|---|
| Check the data loads | `python3 load.py` |
| Optional: download 2022 onward (see header of the file) | `python3 fetch_history.py --check` then `python3 fetch_history.py` |
| Experiments (direction, volatility, breakout) | `python3 train.py` and `python3 train2.py` |
| Train the final model, write `model.json` | `python3 final.py` |
| Put the model into the app | `python3 export_kotlin.py`, then rebuild the app |

## Notes
* Splits and bonus issues in the NSE files are detected by ratio and neutralised. Index files that only have closing prices are skipped.
* Split used: train to 2018, validate 2019 to Jan 2022, final test on Jul to Dec 2026 index data. Features need a 120-day warm-up.
* `final.py` also reports a 2022-26 stock test automatically once `history/` is filled.
* If you change the features, `Signals.kt` must be changed to match (`export_kotlin.py` refuses if the count differs).
* This is a learning tool, not investment advice.
