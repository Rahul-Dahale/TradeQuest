import numpy as np, pandas as pd, warnings; warnings.filterwarnings('ignore')
from sklearn.linear_model import LogisticRegression, Ridge
from sklearn.ensemble import HistGradientBoostingClassifier, HistGradientBoostingRegressor
from sklearn.preprocessing import StandardScaler
from sklearn.metrics import roc_auc_score
from load import load_stocks, load_indices
from feats import make, FEATS
S = load_stocks(); I = load_indices()
st = pd.concat([make(v).assign(sym=k) for k,v in S.items()], ignore_index=True).dropna(subset=FEATS)
ix = pd.concat([make(v).assign(sym=k) for k,v in I.items()], ignore_index=True).dropna(subset=FEATS)
TR_END, VAL_END = pd.Timestamp('2018-12-31'), pd.Timestamp('2022-02-01')
tr = st[st.Date <= TR_END - pd.Timedelta(days=10)]; va = st[(st.Date > TR_END) & (st.Date < VAL_END)]
XF = FEATS + ['ln_atrp']
for D in (tr,va,ix): D['ln_atrp'] = np.log(D.atrp)
sc = StandardScaler().fit(tr[XF].values); Z = lambda D: np.clip(sc.transform(D[XF].values), -4, 4)
print('--- A) expected next-day range (%% of price) ---')
d = tr.dropna(subset=['y_lr']); rg = Ridge(alpha=10).fit(Z(d), d.y_lr.values)
resid = d.y_lr.values - rg.predict(Z(d)); smear = np.mean(np.exp(resid)); print('smearing factor', round(smear,4))
for tag,D in (('validate',va),('TEST idx',ix)):
    B = D.dropna(subset=['y_lr']); act = np.exp(B.y_lr.values); mp = np.exp(rg.predict(Z(B)))*smear; atrb = B.atrp.values
    # baseline: scale ATR% by its own training-set ratio
    k = np.mean(np.exp(d.y_lr.values))/np.mean(d.atrp.values)
    print(f'{tag:9s} n={len(B):6d} MAE model={np.mean(abs(act-mp)):.3f}pp  MAE ATR14 baseline={np.mean(abs(act-atrb*k)):.3f}pp  corr model={np.corrcoef(act,mp)[0,1]:.3f} corr ATR={np.corrcoef(act,atrb)[0,1]:.3f}  mean actual={act.mean():.3f} mean pred={mp.mean():.3f}')
print('\n--- B) "above-normal move tomorrow": next-day range > 1.2x its normal ---')
for D in (tr,va,ix): D['y_hi'] = np.where(D.y_trn.notna(), (D.y_trn > 1.2).astype(float), np.nan)
d = tr.dropna(subset=['y_hi']); lg = LogisticRegression(C=.3, max_iter=500).fit(Z(d), d.y_hi.values)
for tag,D in (('validate',va),('TEST idx',ix)):
    B = D.dropna(subset=['y_hi']); q = lg.predict_proba(Z(B))[:,1]; y = B.y_hi.values
    top = q >= np.quantile(q, .8); bot = q <= np.quantile(q, .2)
    print(f'{tag:9s} base rate={y.mean()*100:4.1f}%  AUC={roc_auc_score(y,q):.3f}  top-20% predicted: {y[top].mean()*100:4.1f}% were big days | bottom-20%: {y[bot].mean()*100:4.1f}%  | persistence AUC={roc_auc_score(y,B.trx.values):.3f}')
print('\n--- C) breakout SETUP: close above the 20-day high within 5 days (not yet broken out) ---')
for D in (tr,va,ix): D['sel'] = (D.is_brk==0)
d = tr[tr.sel & tr.y_soon.notna()]; lb = LogisticRegression(C=.3, max_iter=500).fit(Z(d), d.y_soon.values)
gb = HistGradientBoostingClassifier(max_depth=3, learning_rate=.05, max_iter=200, min_samples_leaf=200, l2_regularization=5, random_state=0).fit(d[XF].values, d.y_soon.values)
for tag,D in (('validate',va),('TEST idx',ix)):
    B = D[D.sel & D.y_soon.notna()]; y = B.y_soon.values; q = lb.predict_proba(Z(B))[:,1]; qg = gb.predict_proba(B[XF].values)[:,1]
    print(f'{tag:9s} base rate={y.mean()*100:4.1f}% n={len(B)}  logit AUC={roc_auc_score(y,q):.3f} gbm AUC={roc_auc_score(y,qg):.3f}  proximity-only AUC={roc_auc_score(y,-B.dhi.values):.3f}')
    for lo,hi in ((.5,.6),(.6,.7),(.7,1.01)):
        m = (q>=lo)&(q<hi)
        if m.sum()>30: print(f'     predicted {lo*100:.0f}-{min(hi,1)*100:.0f}%: {m.sum():5d} cases, actually broke out {y[m].mean()*100:4.1f}%')
    top = q>=np.quantile(q,.9); print(f'     top 10%: precision {y[top].mean()*100:.1f}% (lift {y[top].mean()/y.mean():.1f}x)')
# follow-through after breakout: does bigger volume / squeeze change outcome?
bb = tr[(tr.is_brk==1)&tr.y_brk5.notna()]; print('\n--- D) after a breakout close: 5-day follow-through rate by volume ratio (train) ---')
print(bb.groupby(pd.cut(bb.volr,[0,.8,1.2,1.6,5]))['y_brk5'].agg(['mean','count']).round(3).to_string())
