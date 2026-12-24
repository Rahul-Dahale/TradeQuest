import numpy as np, pandas as pd, warnings; warnings.filterwarnings('ignore')
from sklearn.linear_model import LogisticRegression
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.preprocessing import StandardScaler
from sklearn.metrics import roc_auc_score
from load import load_stocks, load_indices
from feats import make, FEATS
S = load_stocks(); I = load_indices()
st = pd.concat([make(v).assign(sym=k) for k,v in S.items()], ignore_index=True)
ix = pd.concat([make(v).assign(sym=k) for k,v in I.items()], ignore_index=True)
st = st.dropna(subset=FEATS); ix = ix.dropna(subset=FEATS)
TR_END, VAL_END = pd.Timestamp('2018-12-31'), pd.Timestamp('2022-02-01')
tr = st[st.Date <= TR_END - pd.Timedelta(days=10)]; va = st[(st.Date > TR_END) & (st.Date < VAL_END)]
print(f'train {len(tr):,} rows ({tr.Date.min().date()}..{tr.Date.max().date()}) | validate {len(va):,} ({va.Date.min().date()}..{va.Date.max().date()}) | index test {len(ix):,} ({ix.Date.min().date()}..{ix.Date.max().date()}, {ix.sym.nunique()} indices)')
def fit(Xtr, ytr, kind):
    if kind == 'logit':
        sc = StandardScaler().fit(Xtr); m = LogisticRegression(C=.3, max_iter=500).fit(np.clip(sc.transform(Xtr),-4,4), ytr); return lambda X: m.predict_proba(np.clip(sc.transform(X),-4,4))[:,1]
    m = HistGradientBoostingClassifier(max_depth=3, learning_rate=.05, max_iter=200, min_samples_leaf=200, l2_regularization=5, random_state=0).fit(Xtr, ytr); return lambda X: m.predict_proba(X)[:,1]
def report(name, label, mask=None, thr=None):
    print(f'\n=== {name} ===')
    A = tr[tr[label].notna()] if mask is None else tr[mask(tr) & tr[label].notna()]
    for kind in ('logit','gbm'):
        p = fit(A[FEATS].values, A[label].values, kind)
        for tag, D in (('validate 2019-22 stocks', va), ('TEST 2026 indices', ix)):
            B = D[D[label].notna()] if mask is None else D[mask(D) & D[label].notna()]
            if len(B) < 100: continue
            q = p(B[FEATS].values); y = B[label].values; base = max(y.mean(), 1-y.mean())
            acc = ((q>=.5)==y).mean(); auc = roc_auc_score(y,q)
            hi = (abs(q-.5)>=.10); s = f' | conf>=60%: {((q[hi]>=.5)==y[hi]).mean()*100:.1f}% on {hi.sum()}' if hi.sum()>50 else ''
            print(f'{kind:5s} {tag:24s} n={len(B):6d} acc={acc*100:5.1f}% base(majority)={base*100:5.1f}% AUC={auc:.3f}{s}')
for D in (tr, va, ix): D['y_big'] = np.where(D.y_trx.notna(), (D.y_trx >= 1.25).astype(float), np.nan)
print('\nbase rate of big-move days: train %.1f%% val %.1f%% idx %.1f%%' % tuple(D.y_big.mean()*100 for D in (tr,va,ix)))
report('1) Next-day DIRECTION', 'y_dir')
report('2) VOLATILITY: next day range >= 1.25 x ATR ("big move tomorrow")', 'y_big')
report('3a) BREAKOUT follow-through: close higher 5 days after a 20-day-high breakout', 'y_brk5', mask=lambda D: D.is_brk==1)
report('3b) BREAKOUT soon: will it close above the 20-day high within 5 days (not broken yet)', 'y_soon', mask=lambda D: D.is_brk==0)
# naive persistence baseline for volatility
for tag,D in (('validate',va),('index',ix)):
    B = D[D.y_big.notna()]; pers = (B.trx>=1.25).astype(float); print(f'persistence baseline ({tag}): acc={(pers==B.y_big).mean()*100:.1f}%  AUC={roc_auc_score(B.y_big,B.trx):.3f}')
