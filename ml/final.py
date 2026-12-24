import numpy as np, pandas as pd, json, warnings; warnings.filterwarnings('ignore')
from sklearn.linear_model import LogisticRegression
from sklearn.preprocessing import StandardScaler
from sklearn.metrics import roc_auc_score
from load import load_stocks, load_indices
from feats import make, FEATS
S = load_stocks(); I = load_indices()
st = pd.concat([make(v).assign(sym=k) for k,v in S.items()], ignore_index=True).dropna(subset=FEATS)
ix = pd.concat([make(v).assign(sym=k) for k,v in I.items()], ignore_index=True).dropna(subset=FEATS)
for D in (st, ix):
    D['ln_atrp'] = np.log(D.atrp); D['abs_gap'] = D.gap.abs(); D['abs_ret1'] = D.ret1.abs(); D['abs_ret5'] = D.ret5.abs()
    D['y_hi'] = np.where(D.y_trn.notna(), (D.y_trn > 1.2).astype(float), np.nan)
VOL = ['ln_atrp','atr_comp','trx','bbw_pct','rvr','nr7','volr','abs_gap','abs_ret1','abs_ret5']
tr = st[st.Date <= '2018-12-21']; va = st[(st.Date > '2018-12-31') & (st.Date < '2022-02-01')]
def fit(A, cols):
    A = A.dropna(subset=['y_hi']); sc = StandardScaler().fit(A[cols].values); m = LogisticRegression(C=.3, max_iter=1000).fit(np.clip(sc.transform(A[cols].values),-4,4), A.y_hi.values); return sc, m
def pr(sc, m, D, cols): return m.predict_proba(np.clip(sc.transform(D[cols].values),-4,4))[:,1]
late = st[st.Date >= '2022-02-01']   # only present after fetch_history.py has been run
TESTS = [('validate 2019-22 stocks', va)] + ([('TEST 2022-26 stocks', late)] if len(late) else []) + [('TEST Jul-Dec 2026 indices', ix)]
for name, cols in (('full 25+', FEATS + ['ln_atrp','abs_gap','abs_ret1','abs_ret5']), ('compact 10', VOL)):
    sc, m = fit(tr, cols); print(name)
    for tag, D in TESTS:
        B = D.dropna(subset=['y_hi']); q = pr(sc, m, B, cols); y = B.y_hi.values
        t = q >= np.quantile(q,.8); b = q <= np.quantile(q,.2)
        print(f'   {tag:27s} AUC={roc_auc_score(y,q):.3f}  base={y.mean()*100:.1f}%  top20%->{y[t].mean()*100:.1f}%  bottom20%->{y[b].mean()*100:.1f}%  accuracy@50%={((q>=.5)==y).mean()*100:.1f}%')
# shuffle sanity check: random labels must give AUC ~ 0.5
B = va.dropna(subset=['y_hi']); sc, m = fit(tr, VOL); rng = np.random.default_rng(0)
print('shuffled-label sanity AUC:', round(roc_auc_score(rng.permutation(B.y_hi.values), pr(sc, m, B, VOL)), 3))
# ---- final fit on everything (stocks to 2022 + indices) and export ----
allD = pd.concat([st, ix])   # includes the 2022-26 stocks when available; sc, m = fit(allD, VOL)
q = pr(sc, m, allD.dropna(subset=['y_hi']), VOL); print('final model in-sample AUC', round(roc_auc_score(allD.dropna(subset=['y_hi']).y_hi, q), 3), 'rows', len(allD))
# calibration of final probabilities by decile (val set, model fitted on train only)
sc0, m0 = fit(tr, VOL); B = va.dropna(subset=['y_hi']); q0 = pr(sc0, m0, B, VOL)
print('calibration (validation): ', [(round(a,2), round(b,2)) for a, b in zip(pd.Series(q0).groupby(pd.qcut(q0, 5)).mean(), B.y_hi.groupby(pd.qcut(q0, 5).codes).mean())])
json.dump({'features': VOL, 'mean': sc.mean_.tolist(), 'scale': sc.scale_.tolist(), 'coef': m.coef_[0].tolist(), 'intercept': float(m.intercept_[0]),
           'breakout_bins': [0.25,0.5,0.75,1.0,1.5,2.0,3.0,5.0], 'breakout_prob': [0.61,0.56,0.48,0.40,0.29,0.19,0.09,0.02,0.0]}, open('model.json','w'), indent=1)
print(open('model.json').read()[:600])
print('Saved model.json. Now run: python3 export_kotlin.py')
