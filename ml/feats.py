import numpy as np, pandas as pd
FEATS = ['ret1','ret2','ret3','ret5','ret10','ret20','rsi','macdh','d10','d20','d50','pctb','bbw','bbw_pct','atrp','atr_comp','trx','volr','rpos','dhi','dlo','nr7','gap','body','rvr']

def make(df):
    """df: Date, Open, High, Low, Close, Volume (adjusted, ascending). Returns features + labels aligned on rows."""
    o,h,l,c,v = [df[k].values.astype(float) for k in ['Open','High','Low','Close','Volume']]
    n = len(c); S = lambda a: pd.Series(a)
    f = {}
    for k in (1,2,3,5,10,20): f[f'ret{k}'] = S(c).pct_change(k).values*100
    d = np.diff(c, prepend=c[0]); up = np.clip(d,0,None); dn = np.clip(-d,0,None)
    au = S(up).ewm(alpha=1/14, adjust=False).mean().values; ad = S(dn).ewm(alpha=1/14, adjust=False).mean().values
    rsi = np.where(ad==0, 100.0, 100-100/(1+au/np.where(ad==0,1,ad))); f['rsi'] = rsi/100-.5
    e12 = S(c).ewm(span=12, adjust=False).mean().values; e26 = S(c).ewm(span=26, adjust=False).mean().values
    m = e12-e26; sg = S(m).ewm(span=9, adjust=False).mean().values; f['macdh'] = (m-sg)/c*100
    for k in (10,20,50): f[f'd{k}'] = (c/S(c).rolling(k).mean().values-1)*100
    ma20 = S(c).rolling(20).mean().values; sd20 = S(c).rolling(20).std(ddof=0).values
    f['pctb'] = np.where(sd20>0, (c-(ma20-2*sd20))/(4*sd20)-.5, 0.0); bbw = 4*sd20/ma20*100; f['bbw'] = bbw
    f['bbw_pct'] = S(bbw).rolling(120).apply(lambda x: (x<=x[-1]).mean(), raw=True).values
    pc = np.concatenate([[c[0]], c[:-1]]); tr = np.maximum(h-l, np.maximum(abs(h-pc), abs(l-pc)))
    atr = S(tr).ewm(alpha=1/14, adjust=False).mean().values
    f['atrp'] = atr/c*100; f['atr_comp'] = S(tr).rolling(5).mean().values/S(tr).rolling(20).mean().values; f['trx'] = tr/atr
    va = S(v).rolling(20).mean().values; f['volr'] = np.where(va>0, np.clip(v/np.where(va>0,va,1),0,5), 1.0)
    hh20 = S(h).rolling(20).max().values; ll20 = S(l).rolling(20).min().values
    f['rpos'] = np.where(hh20>ll20, (c-ll20)/(hh20-ll20)-.5, 0.0)
    ph = S(h).shift(1).rolling(20).max().values; pl = S(l).shift(1).rolling(20).min().values
    f['dhi'] = (ph-c)/atr; f['dlo'] = (c-pl)/atr
    f['nr7'] = (tr<=S(tr).rolling(7).min().values).astype(float)
    f['gap'] = (o/pc-1)*100; f['body'] = np.where(h>l, (c-o)/np.where(h>l,h-l,1), 0.0)
    r1 = S(c).pct_change().values; f['rvr'] = S(r1).rolling(5).std(ddof=0).values/S(r1).rolling(20).std(ddof=0).values
    X = pd.DataFrame(f)[FEATS]; X.insert(0,'Date',df['Date'].values)
    # ---- labels (look forward) ----
    fwd = lambda a,k: S(a).shift(-k).values
    X['y_dir'] = (fwd(c,1)>c).astype(float); X.loc[np.isnan(fwd(c,1)),'y_dir'] = np.nan
    X['y_trx'] = fwd(tr,1)/atr                                   # next-day range relative to today's ATR
    X['y_brk5'] = (fwd(c,5)>c).astype(float); X.loc[np.isnan(fwd(c,5)),'y_brk5'] = np.nan
    X['is_brk'] = (c>ph).astype(float)
    fmax = np.max(np.vstack([fwd(c,k) for k in range(1,6)]), axis=0)
    X['y_soon'] = (fmax>hh20).astype(float); X.loc[np.isnan(fmax),'y_soon'] = np.nan
    X['y_lr'] = np.log(np.clip(fwd(tr,1)/c*100, 1e-3, None))                  # log of next-day true range in % of price
    X['y_trn'] = fwd(tr,1)/S(tr).rolling(60).median().values                  # next-day range vs the stock's normal (60-day median)
    X['fwd5'] = (fwd(c,5)/c-1)*100
    return X.replace([np.inf,-np.inf], np.nan)
