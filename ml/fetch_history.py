#!/usr/bin/env python3
"""
Downloads daily NSE history from the backup feed to fill the 2022-2026 gap in the training data.
Uses only the Python standard library. Run it on your own computer (not inside the app).

  1. Put your key in an environment variable so it never ends up in a file you share:
       Windows (PowerShell):  $env:BACKUP_FEED_KEY="your_key"
       Mac / Linux:           export BACKUP_FEED_KEY=your_key
  2. Check that your plan can read NSE:     python3 fetch_history.py --check
  3. Download everything (about 8 minutes): python3 fetch_history.py
  4. Re-train:                              python3 final.py

The free plan allows 8 requests a minute and 800 a day. This script uses 1 request per stock (about 53 in total),
waits between requests, retries when rate-limited, and skips stocks that are already downloaded, so you can stop and re-run it any time.
Files are written to ml/history/SYMBOL.csv with the columns Date,Open,High,Low,Close,Volume.
"""
import argparse, csv, datetime as dt, json, os, sys, time, urllib.error, urllib.parse, urllib.request

BASE = os.environ.get('HISTORY_BASE', 'https://api.twelvedata.com')
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.environ.get('HISTORY_DIR', os.path.join(HERE, 'history'))
# The stocks used to train the model. HDFC merged into HDFC Bank in 2023 and MM is the old file name of M&M, so neither is requested.
SYMBOLS = ['ADANIPORTS', 'ASIANPAINT', 'AXISBANK', 'BAJAJ-AUTO', 'BAJAJFINSV', 'BAJFINANCE', 'BHARTIARTL', 'BPCL', 'BRITANNIA', 'CIPLA', 'COALINDIA', 'DIVISLAB',
           'DRREDDY', 'EICHERMOT', 'GAIL', 'GRASIM', 'HCLTECH', 'HDFCBANK', 'HDFCLIFE', 'HEROMOTOCO', 'HINDALCO', 'HINDUNILVR', 'ICICIBANK', 'INDUSINDBK', 'INFY', 'IOC',
           'ITC', 'JSWSTEEL', 'KOTAKBANK', 'LT', 'M&M', 'MARUTI', 'NESTLEIND', 'NTPC', 'ONGC', 'POWERGRID', 'RELIANCE', 'SBILIFE', 'SBIN', 'SHREECEM', 'SUNPHARMA',
           'TATACONSUM', 'TATAMOTORS', 'TATASTEEL', 'TCS', 'TECHM', 'TITAN', 'ULTRACEMCO', 'UPL', 'VEDL', 'WIPRO', 'ZEEL']

def key():
    k = os.environ.get('BACKUP_FEED_KEY', '').strip()
    if not k: sys.exit('Set the BACKUP_FEED_KEY environment variable first (see the top of this file).')
    return k

def get(path, params, retries=4):
    q = urllib.parse.urlencode(dict(params, apikey=key()))
    for attempt in range(retries):
        try:
            req = urllib.request.Request(f'{BASE}/{path}?{q}', headers={'User-Agent': 'tradequest-ml/1.0'})
            with urllib.request.urlopen(req, timeout=30) as r: d = json.loads(r.read().decode())
        except urllib.error.HTTPError as e:
            d = {'status': 'error', 'code': e.code, 'message': f'HTTP {e.code}'}
        except Exception as e:
            d = {'status': 'error', 'code': 0, 'message': str(e)}
        if d.get('status') == 'error':
            msg = str(d.get('message', '')); code = d.get('code')
            if code == 429 and 'day' in msg.lower(): raise SystemExit('Daily limit reached. Run the script again tomorrow; finished stocks are skipped.')
            if code == 429 or code == 0:
                wait = 65 if code == 429 else 5 * (attempt + 1)
                print(f'   rate limit or network problem ({msg[:60]}), waiting {wait}s'); time.sleep(wait); continue
        return d
    return {'status': 'error', 'code': -1, 'message': 'gave up after retries'}

def check():
    d = get('quote', {'symbol': 'RELIANCE', 'exchange': 'NSE'})
    if d.get('status') == 'error' or 'close' not in d:
        print('NSE is NOT available on this key/plan:', d.get('message', d)); print('You may need a paid plan with Indian exchange coverage, or use another source.'); return 1
    print('OK, NSE works on your plan.'); print({k: d.get(k) for k in ('symbol', 'name', 'exchange', 'datetime', 'close', 'previous_close', 'volume', 'is_market_open')})
    print('Compare "datetime" with the real time to see whether the price is real-time or delayed.'); return 0

def fetch(sym, start, end):
    d = get('time_series', {'symbol': sym, 'exchange': 'NSE', 'interval': '1day', 'start_date': start, 'end_date': end, 'outputsize': 5000, 'order': 'ASC'})
    if d.get('status') == 'error' or 'values' not in d: return None, d.get('message', str(d))[:120]
    rows = []
    for v in d['values']:
        try: rows.append([v['datetime'][:10], float(v['open']), float(v['high']), float(v['low']), float(v['close']), float(v.get('volume') or 0)])
        except (KeyError, ValueError): continue
    return rows, ''

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--check', action='store_true', help='test one NSE quote and exit')
    ap.add_argument('--start', default='2021-12-01', help='first date (default overlaps the end of the existing data)')
    ap.add_argument('--refresh', action='store_true', help='download again even if a file exists')
    ap.add_argument('--sleep', type=float, default=7.8, help='seconds between requests (free plan: 8 per minute)')
    ap.add_argument('--symbols', nargs='*', help='only these symbols')
    a = ap.parse_args()
    if a.check: sys.exit(check())
    os.makedirs(OUT, exist_ok=True); end = dt.date.today().isoformat(); failed = []; done = 0
    syms = a.symbols or SYMBOLS
    for i, s in enumerate(syms, 1):
        path = os.path.join(OUT, s.replace('&', '_').replace('/', '_') + '.csv')
        if os.path.exists(path) and not a.refresh: print(f'[{i}/{len(syms)}] {s}: already downloaded'); continue
        rows, err = fetch(s, a.start, end)
        if not rows: print(f'[{i}/{len(syms)}] {s}: FAILED ({err})'); failed.append(s)
        else:
            with open(path, 'w', newline='') as f:
                w = csv.writer(f); w.writerow(['Date', 'Open', 'High', 'Low', 'Close', 'Volume']); w.writerows(rows)
            done += 1; print(f'[{i}/{len(syms)}] {s}: {len(rows)} days, {rows[0][0]} to {rows[-1][0]}')
        time.sleep(a.sleep)
    print(f'\nDownloaded {done}. Failed: {failed or "none"}')
    if failed: print('Failed symbols may have changed name or be missing on your plan; the model still trains on the others.')

if __name__ == '__main__': main()
