"""Builds split-adjusted daily OHLCV series from the data in ml/data (layout in README.md)."""
import glob, os, numpy as np, pandas as pd
HERE = os.path.dirname(os.path.abspath(__file__))
D = os.environ.get('TQ_DATA', os.path.join(HERE, 'data'))   # see README.md for the folder layout

def chain(df, r):
    """df has Open/High/Low/Close/Volume; r = daily close-to-close return already corrected for splits. Returns adjusted OHLC."""
    r = np.asarray(r, float).copy()
    corp = (r < 0.3) | (abs(r - .5) < .03) | (abs(r - 1/3) < .025) | (abs(r - 2/3) < .025)   # splits / bonus issues look like these ratios
    r[corp] = 1.0
    c = df['Close'].values; adj = np.empty(len(df)); adj[0] = c[0]
    for i in range(1, len(df)): adj[i] = adj[i-1] * r[i]
    f = adj / c
    return pd.DataFrame({'Date': df['Date'].values, 'Open': df['Open'].values*f, 'High': df['High'].values*f, 'Low': df['Low'].values*f,
                         'Close': adj, 'Volume': df['Volume'].values.astype(float)})

def load_stocks():
    out = {}
    nse = {os.path.basename(p)[:-4]: p for p in glob.glob(f'{D}/stocks/*.csv')}
    nse.pop('NIFTY50_all', None)
    if 'MM' in nse: nse['M&M'] = nse.pop('MM')
    arc = pd.read_csv(f'{D}/Indian Stock Market Data.csv'); arc['Date'] = pd.to_datetime(arc['Date'], errors='coerce')
    arc = arc.dropna(subset=['Date', 'Close']).sort_values(['Company', 'Date'])
    arcg = {k: g.reset_index(drop=True) for k, g in arc.groupby('Company')}
    for sym, p in nse.items():
        d = pd.read_csv(p); d['Date'] = pd.to_datetime(d['Date']); d = d.dropna(subset=['Close', 'Prev Close', 'Open', 'High', 'Low']).sort_values('Date').reset_index(drop=True)
        d = d[(d.Close > 0) & (d['Prev Close'] > 0)].reset_index(drop=True)
        if len(d) < 300: continue
        r = (d['Close'] / d['Prev Close']).values.copy(); r[0] = 1.0   # NSE Prev Close is corporate-action adjusted, so this return is split-safe
        a = chain(d, r)
        if sym in arcg:   # extend with the archive after the NSE file ends
            g = arcg[sym]; g = g[g.Date > a.Date.iloc[-1]]
            if len(g):
                full = arcg[sym]; ret = (full['Close'] / full['Close'].shift(1)).loc[g.index].values
                ext = chain(pd.concat([a.tail(1).assign(Close=a.Close.iloc[-1]), g[['Date', 'Open', 'High', 'Low', 'Close', 'Volume']]]).reset_index(drop=True),
                            np.concatenate([[1.0], ret]))
                # chain() restarts at the first row's close; rescale not needed because first row is the last NSE adjusted row
                ext = ext.iloc[1:]
                # the archive prices are on a different level than the adjusted NSE chain, so rebuild OHLC from the chained close
                fac = ext['Close'].values / g['Close'].values
                ext = pd.DataFrame({'Date': g['Date'].values, 'Open': g['Open'].values*fac, 'High': g['High'].values*fac, 'Low': g['Low'].values*fac, 'Close': ext['Close'].values, 'Volume': g['Volume'].values})
                a = pd.concat([a, ext]).reset_index(drop=True)
        out[sym] = a
    for sym, g in arcg.items():          # symbols only in the archive
        if sym in out or sym in nse: continue
        g = g[g.Volume.notna()].reset_index(drop=True)
        if len(g) < 300: continue
        out[sym] = chain(g, (g['Close'] / g['Close'].shift(1)).fillna(1.0).values)
    td = os.environ.get('HISTORY_DIR', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'history'))
    if os.path.isdir(td):                 # extend with data downloaded by fetch_history.py (prices are split-adjusted by the provider)
        for sym in list(out):
            p = os.path.join(td, sym.replace('&', '_').replace('/', '_') + '.csv')
            if not os.path.exists(p): continue
            g = pd.read_csv(p); g['Date'] = pd.to_datetime(g['Date']); g = g.dropna(subset=['Close']).sort_values('Date').reset_index(drop=True)
            a = out[sym]; ret = (g['Close'] / g['Close'].shift(1)); new = g[g.Date > a.Date.iloc[-1]]
            if len(new) < 5: continue
            r = ret.loc[new.index].values.copy(); r[~np.isfinite(r)] = 1.0
            corp = (r < 0.3) | (abs(r - .5) < .03) | (abs(r - 1/3) < .025) | (abs(r - 2/3) < .025); r[corp] = 1.0
            adj = a.Close.iloc[-1] * np.cumprod(r); fac = adj / new['Close'].values
            out[sym] = pd.concat([a, pd.DataFrame({'Date': new['Date'].values, 'Open': new['Open'].values*fac, 'High': new['High'].values*fac, 'Low': new['Low'].values*fac, 'Close': adj, 'Volume': new['Volume'].values})]).reset_index(drop=True)
    return out

def load_indices():
    out = {}
    for p in glob.glob(f'{D}/indices/**/*.csv', recursive=True):
        sym = os.path.basename(p).split('-21-12-2025')[0]
        d = pd.read_csv(p); d.columns = [c.strip() for c in d.columns]
        d['Date'] = pd.to_datetime(d['Date'].astype(str).str.strip(), format='%d-%b-%Y', errors='coerce')
        for c in ['Open', 'High', 'Low', 'Close']: d[c] = pd.to_numeric(d[c], errors='coerce')
        d['Volume'] = pd.to_numeric(d.get('Shares Traded', 0), errors='coerce')
        d = d.dropna(subset=['Date', 'Open', 'High', 'Low', 'Close']).sort_values('Date').reset_index(drop=True)
        d = d[(d.Close > 0)]
        if len(d) < 150: continue
        ok = ((d.High > d.Low) & (d.Close <= d.High*1.0001) & (d.Close >= d.Low*.9999) & (d.Open <= d.High*1.0001) & (d.Open >= d.Low*.9999)).mean()
        if ok < .97 or ((d.High-d.Low)/d.Close*100).median() < .15: continue    # close-only or fixed-income style indices have no real intraday range
        out[sym] = d[['Date', 'Open', 'High', 'Low', 'Close', 'Volume']]
    return out

if __name__ == '__main__':
    s = load_stocks(); i = load_indices()
    print('stocks', len(s), 'rows', sum(len(v) for v in s.values()), 'range', min(v.Date.min() for v in s.values()), max(v.Date.max() for v in s.values()))
    print('indices', len(i), 'rows', sum(len(v) for v in i.values()), min(v.Date.min() for v in i.values()), max(v.Date.max() for v in i.values()))
    for k in ['RELIANCE', 'TCS']:
        if k in s: print(k, len(s[k]), s[k].Date.iloc[0].date(), s[k].Date.iloc[-1].date(), s[k].Close.iloc[[0, -1]].round(2).tolist())
    r = pd.concat([v.Close.pct_change() for v in s.values()]).abs(); print('max abs daily ret after adjust', r.max().round(3), 'n>0.25', int((r > .25).sum()))
