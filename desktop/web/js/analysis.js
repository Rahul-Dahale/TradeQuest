/* Market maths shared by the desktop app: indicators, volatility/breakout signals, chart patterns, Black-Scholes. Same logic as the phone app (Signals.kt, Patterns.kt, Market.kt). */
(function (root, factory) { if (typeof module === 'object' && module.exports) module.exports = factory(require('./model.js')); else root.TQA = factory(root.TQ_MODEL); })(this, function (MODEL) {
  const IST = 19800000;
  const sum = (a) => a.reduce((x, y) => x + y, 0);
  const mean = (a) => (a.length ? sum(a) / a.length : 0);

  // ---------- time (India) ----------
  function istParts(ms) { const d = new Date(ms + IST); return { y: d.getUTCFullYear(), mo: d.getUTCMonth(), d: d.getUTCDate(), dow: d.getUTCDay(), min: d.getUTCHours() * 60 + d.getUTCMinutes() }; }
  function isOpen(now) { const p = istParts(now); return p.dow !== 0 && p.dow !== 6 && p.min >= 9 * 60 + 15 && p.min <= 15 * 60 + 30; }
  function barForming(lastT, now) { if (!lastT || lastT <= 0) return false; if (Math.floor((lastT + IST) / 86400000) !== Math.floor((now + IST) / 86400000)) return false; return istParts(now).min < 15 * 60 + 50; }
  function expiryMillis(now) { const p = istParts(now); for (let i = 0; i < 14; i++) { const ms = Date.UTC(p.y, p.mo, p.d + i, 15, 30) - IST; const dow = new Date(ms + IST).getUTCDay(); if (dow === 4 && ms > now) return ms; } return now + 7 * 86400000; }
  function expiryLabel(now) { const d = new Date(expiryMillis(now) + IST); return String(d.getUTCDate()).padStart(2, '0') + ' ' + ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'][d.getUTCMonth()]; }

  // ---------- indicators ----------
  function aggregate(c, n) { if (n <= 1) return c; const out = []; for (let i = 0; i < c.length; i += n) { const g = c.slice(i, i + n); out.push({ o: g[0].o, h: Math.max(...g.map((x) => x.h)), l: Math.min(...g.map((x) => x.l)), c: g[g.length - 1].c, v: sum(g.map((x) => x.v || 0)), t: g[0].t || 0 }); } return out; }
  function smaArr(v, n) { const o = Array(v.length).fill(null); let s = 0; for (let i = 0; i < v.length; i++) { s += v[i]; if (i >= n) s -= v[i - n]; if (i >= n - 1) o[i] = s / n; } return o; }
  function emaArr(v, n) { const k = 2 / (n + 1), o = []; let e = v[0]; for (let i = 0; i < v.length; i++) { e = i === 0 ? v[0] : v[i] * k + e * (1 - k); o.push(e); } return o; }
  function rsiArr(v, n = 14) { const o = Array(v.length).fill(null); let au = 0, ad = 0; for (let i = 1; i < v.length; i++) { const d = v[i] - v[i - 1], u = Math.max(d, 0), dn = Math.max(-d, 0); au = (au * (n - 1) + u) / n; ad = (ad * (n - 1) + dn) / n; if (i >= n) o[i] = ad === 0 ? 100 : 100 - 100 / (1 + au / ad); } return o; }
  function macdArr(v) { const a = emaArr(v, 12), b = emaArr(v, 26), m = a.map((x, i) => x - b[i]), s = emaArr(m, 9); return { macd: m, signal: s, hist: m.map((x, i) => x - s[i]) }; }
  function readout(c) { // plain-language indicator votes for the stock page
    const cl = c.map((x) => x.c), n = cl.length - 1, out = []; if (n < 50) return out; const p = cl[n];
    const s20 = smaArr(cl, 20)[n], s50 = smaArr(cl, 50)[n], r = rsiArr(cl)[n], m = macdArr(cl).hist[n];
    out.push([p > s20 ? 'Price is above its 20-candle average (uptrend)' : 'Price is below its 20-candle average (downtrend)', p > s20 ? 1 : -1]);
    out.push([p > s50 ? 'Price is above its 50-candle average (bigger trend up)' : 'Price is below its 50-candle average (bigger trend down)', p > s50 ? 1 : -1]);
    out.push(r < 30 ? ['RSI ' + Math.round(r) + ': oversold, a bounce is likely', 1] : r > 70 ? ['RSI ' + Math.round(r) + ': overbought, a pullback is likely', -1] : ['RSI ' + Math.round(r) + ': neutral', 0]);
    out.push([m > 0 ? 'MACD is positive: buyers have momentum' : 'MACD is negative: sellers have momentum', m > 0 ? 1 : -1]);
    return out;
  }

  // ---------- volatility and breakout signals (trained offline, see ml/) ----------
  function trAtr(c) { const n = c.length, tr = new Array(n); let atr = 0; for (let i = 0; i < n; i++) { const pc = i === 0 ? c[0].c : c[i - 1].c; tr[i] = Math.max(c[i].h - c[i].l, Math.abs(c[i].h - pc), Math.abs(c[i].l - pc)); atr = i === 0 ? tr[0] : (atr * 13) / 14 + tr[i] / 14; } return { tr, atr }; }
  function binProb(dist) { let bi = MODEL.breakout_bins.length; for (let i = 0; i < MODEL.breakout_bins.length; i++) if (dist <= MODEL.breakout_bins[i]) { bi = i; break; } return MODEL.breakout_prob[bi]; }
  function signals(c) {
    const NO = { vol: { ok: false }, brk: { ok: false } }, n = c.length; if (n < 150) return NO;
    const { tr, atr } = trAtr(c), t = n - 1, px = c[t].c; if (px <= 0 || atr <= 0) return NO;
    const mn = (a, f, to) => mean(a.slice(f, to + 1));
    const bbw = []; for (let k = 0; k < 120; k++) { const e = t - 119 + k; let m = 0; for (let i = e - 19; i <= e; i++) m += c[i].c; m /= 20; let v = 0; for (let i = e - 19; i <= e; i++) v += (c[i].c - m) ** 2; bbw.push(((4 * Math.sqrt(v / 20)) / m) * 100); }
    const bbwPct = bbw.filter((x) => x <= bbw[119]).length / 120;
    const retStd = (len) => { const r = []; for (let j = 0; j < len; j++) { const i = t - len + 1 + j; r.push(c[i].c / c[i - 1].c - 1); } const m = mean(r); return Math.sqrt(sum(r.map((x) => (x - m) ** 2)) / len); };
    const s20 = retStd(20), rvr = s20 > 0 ? retStd(5) / s20 : 1;
    let trMin7 = Infinity; for (let i = t - 6; i <= t; i++) trMin7 = Math.min(trMin7, tr[i]);
    const va = mean(c.slice(t - 19, t + 1).map((x) => x.v || 0)); const volr = va > 0 ? Math.min(Math.max((c[t].v || 0) / va, 0), 5) : 1;
    const x = [Math.log((atr / px) * 100), mn(tr, t - 4, t) / mn(tr, t - 19, t), tr[t] / atr, bbwPct, rvr, tr[t] <= trMin7 ? 1 : 0, volr, Math.abs(c[t].o / c[t - 1].c - 1) * 100, Math.abs(px / c[t - 1].c - 1) * 100, Math.abs(px / c[t - 5].c - 1) * 100];
    let z = MODEL.intercept; for (let j = 0; j < x.length; j++) z += MODEL.coef[j] * Math.min(4, Math.max(-4, (x[j] - MODEL.mean[j]) / MODEL.scale[j]));
    const p = 1 / (1 + Math.exp(-z)), level = p >= 0.5 ? 'Bigger-than-normal move likely' : p >= 0.33 ? 'About a normal day' : 'Quiet day likely';
    const sorted = tr.slice(t - 59, t + 1).sort((a, b) => a - b), normal = (((sorted[29] + sorted[30]) / 2) / px) * 100;
    let ph = -Infinity; for (let i = t - 20; i <= t - 1; i++) ph = Math.max(ph, c[i].h); const dist = (ph - px) / atr;
    return { vol: { ok: true, probBig: p, level, atrPct: (atr / px) * 100, normalPct: normal }, brk: { ok: true, level: ph, distAtr: dist, probSoon: binProb(dist), brokeToday: px > ph } };
  }
  function breakoutLive(done, price) {
    const n = done.length; if (n < 30 || price <= 0) return { ok: false }; const { atr } = trAtr(done); if (atr <= 0) return { ok: false };
    let ph = -Infinity; for (let i = n - 20; i < n; i++) ph = Math.max(ph, done[i].h); const dist = (ph - price) / atr;
    return { ok: true, level: ph, distAtr: dist, probSoon: binProb(dist), brokeToday: price > ph };
  }

  // ---------- chart patterns ----------
  function pivots(c, w, high) { const out = []; for (let i = w; i < c.length - w; i++) { const v = high ? c[i].h : c[i].l; let ok = true; for (let k = i - w; k <= i + w; k++) { if (k === i) continue; const o = high ? c[k].h : c[k].l; if (high ? o > v : o < v) { ok = false; break; } } if (ok && (!out.length || i - out[out.length - 1].i > w)) out.push({ i, v }); } return out; }
  const f2 = (x) => x.toFixed(2);
  function patterns(all) {
    if (all.length < 25) return []; const c = all.slice(-120), n = c.length, out = [], k = c[n - 1], p = c[n - 2], q = c[n - 3];
    const avgR = Math.max(mean(c.slice(-14).map((x) => x.h - x.l)), 1e-9), body = (x) => Math.abs(x.c - x.o), rng = (x) => x.h - x.l, upper = (x) => x.h - Math.max(x.o, x.c), lower = (x) => Math.min(x.o, x.c) - x.l, green = (x) => x.c > x.o, red = (x) => x.c < x.o;
    const down = c[n - 1].c < c[n - 6].c, up = c[n - 1].c > c[n - 6].c, add = (key, name, bias, note) => out.push({ key, name, bias, note });
    if (rng(k) >= 0.5 * avgR && body(k) <= 0.1 * rng(k)) add('doji', 'Doji', 0, 'Open and close are almost equal: buyers and sellers are balanced. A turn may be near.');
    if (down && body(k) > 0 && lower(k) >= 2 * body(k) && upper(k) <= 0.25 * rng(k) && rng(k) >= 0.5 * avgR) add('hammer', 'Hammer', 1, 'Sellers pushed price down but buyers pulled it back up after a fall.');
    if (up && body(k) > 0 && upper(k) >= 2 * body(k) && lower(k) <= 0.25 * rng(k) && rng(k) >= 0.5 * avgR) add('shooting_star', 'Shooting star', -1, 'Buyers pushed price up but sellers hit it back down after a rise.');
    if (red(p) && green(k) && k.o <= p.c && k.c >= p.o && body(k) > body(p)) add('bull_engulf', 'Bullish engulfing', 1, 'A green candle fully covers the red one before it: buyers took control.');
    if (green(p) && red(k) && k.o >= p.c && k.c <= p.o && body(k) > body(p)) add('bear_engulf', 'Bearish engulfing', -1, 'A red candle fully covers the green one before it: sellers took control.');
    if (red(p) && green(k) && k.o > p.c && k.c < p.o && body(k) < body(p) * 0.6) add('bull_harami', 'Bullish harami', 1, 'A small green candle sits inside a big red one: selling is slowing down.');
    if (green(p) && red(k) && k.o < p.c && k.c > p.o && body(k) < body(p) * 0.6) add('bear_harami', 'Bearish harami', -1, 'A small red candle sits inside a big green one: buying is slowing down.');
    if (red(q) && body(q) > 0.6 * avgR && body(p) < 0.4 * body(q) && green(k) && k.c > (q.o + q.c) / 2) add('morning_star', 'Morning star', 1, 'Big red, small indecision candle, then big green: a three-candle bottom signal.');
    if (green(q) && body(q) > 0.6 * avgR && body(p) < 0.4 * body(q) && red(k) && k.c < (q.o + q.c) / 2) add('evening_star', 'Evening star', -1, 'Big green, small indecision candle, then big red: a three-candle top signal.');
    if (green(k) && green(p) && green(q) && k.c > p.c && p.c > q.c && p.o >= q.o && p.o <= q.c && k.o >= p.o && k.o <= p.c) add('three_soldiers', 'Three white soldiers', 1, 'Three green candles in a row, each closing higher: steady buying.');
    if (red(k) && red(p) && red(q) && k.c < p.c && p.c < q.c && p.o >= q.c && p.o <= q.o && k.o >= p.c && k.o <= p.o) add('three_crows', 'Three black crows', -1, 'Three red candles in a row, each closing lower: steady selling.');
    const w = n >= 60 ? 3 : 2, hi = pivots(c, w, true), lo = pivots(c, w, false), px = k.c;
    if (hi.length >= 2) { const a = hi[hi.length - 2], b = hi[hi.length - 1], tr = Math.min(...c.slice(a.i, b.i + 1).map((x) => x.l));
      if (Math.abs(a.v - b.v) / a.v < 0.015 && b.i - a.i >= 5 && (Math.min(a.v, b.v) - tr) / a.v > 0.012 && px < Math.min(a.v, b.v)) { const done = px < tr; add('double_top', done ? 'Double top (confirmed)' : 'Double top (forming)', -1, 'Price failed twice near ' + f2(Math.max(a.v, b.v)) + '. ' + (done ? 'It has now broken below the middle low, which confirms the pattern.' : 'A break below ' + f2(tr) + ' would confirm it.')); } }
    if (lo.length >= 2) { const a = lo[lo.length - 2], b = lo[lo.length - 1], pk = Math.max(...c.slice(a.i, b.i + 1).map((x) => x.h));
      if (Math.abs(a.v - b.v) / a.v < 0.015 && b.i - a.i >= 5 && (pk - Math.max(a.v, b.v)) / a.v > 0.012 && px > Math.max(a.v, b.v)) { const done = px > pk; add('double_bottom', done ? 'Double bottom (confirmed)' : 'Double bottom (forming)', 1, 'Price held twice near ' + f2(Math.min(a.v, b.v)) + '. ' + (done ? 'It has now broken above the middle high, which confirms the pattern.' : 'A break above ' + f2(pk) + ' would confirm it.')); } }
    if (hi.length >= 3) { const a = hi[hi.length - 3], b = hi[hi.length - 2], d = hi[hi.length - 1]; if (b.v > a.v * 1.01 && b.v > d.v * 1.01 && Math.abs(a.v - d.v) / b.v < 0.03 && px < d.v) add('head_shoulders', 'Head and shoulders', -1, 'Three peaks with the middle one highest: a classic top. A close below the neckline adds confirmation.'); }
    if (lo.length >= 3) { const a = lo[lo.length - 3], b = lo[lo.length - 2], d = lo[lo.length - 1]; if (b.v < a.v * 0.99 && b.v < d.v * 0.99 && Math.abs(a.v - d.v) / b.v < 0.03 && px > d.v) add('inv_head_shoulders', 'Inverse head and shoulders', 1, 'Three lows with the middle one lowest: a classic bottom. A close above the neckline adds confirmation.'); }
    if (hi.length >= 3 && lo.length >= 3) {
      const h3 = hi[hi.length - 3], l3 = lo[lo.length - 3], dH = (hi[hi.length - 1].v - h3.v) / h3.v, dL = (lo[lo.length - 1].v - l3.v) / l3.v;
      if (Math.abs(dH) < 0.008 && dL > 0.012) add('asc_triangle', 'Ascending triangle', 1, 'A flat ceiling with rising lows: buyers keep pushing up. Breakouts usually go up.');
      else if (Math.abs(dL) < 0.008 && dH < -0.012) add('desc_triangle', 'Descending triangle', -1, 'A flat floor with falling highs: sellers keep pushing down. Breakdowns usually go down.');
      else if (dH < -0.008 && dL > 0.008) add('sym_triangle', 'Symmetrical triangle', 0, 'Highs falling and lows rising: price is squeezing. A big move out of the squeeze is coming, direction unknown.');
      else if (dH > 0.008 && dL > 0.008 && dL > dH * 1.2) add('rising_wedge', 'Rising wedge', -1, 'Price rises but the range narrows: the rally is tiring. Often ends with a drop.');
      else if (dH < -0.008 && dL < -0.008 && dH < dL * 1.2) add('falling_wedge', 'Falling wedge', 1, 'Price falls but the range narrows: the selling is tiring. Often ends with a rise.');
      const hh = hi[hi.length - 1].v > hi[hi.length - 2].v, hl = lo[lo.length - 1].v > lo[lo.length - 2].v;
      if (hh && hl) add('uptrend', 'Uptrend', 1, 'Higher highs and higher lows: the classic definition of an uptrend. Trade with it.');
      if (!hh && !hl) add('downtrend', 'Downtrend', -1, 'Lower highs and lower lows: the classic definition of a downtrend. Avoid fighting it.');
    }
    const prevHigh = Math.max(...c.slice(n - 21, n - 1).map((x) => x.h)), prevLow = Math.min(...c.slice(n - 21, n - 1).map((x) => x.l));
    if (k.c > prevHigh) add('breakout', 'Breakout', 1, 'Price closed above the highest high of the last 20 candles. Check volume: real breakouts come with a volume jump.');
    if (k.c < prevLow) add('breakdown', 'Breakdown', -1, 'Price closed below the lowest low of the last 20 candles. Check volume to see if sellers mean it.');
    for (let i = lo.length - 1; i >= 0; i--) if (lo[i].v < px && (px - lo[i].v) / px < 0.01) { add('support', 'Sitting on support', 1, 'Price is within 1% above a recent swing low (' + f2(lo[i].v) + '), a level where buyers stepped in before.'); break; }
    for (let i = hi.length - 1; i >= 0; i--) if (hi[i].v > px && (hi[i].v - px) / px < 0.01) { add('resistance', 'Near resistance', -1, 'Price is within 1% below a recent swing high (' + f2(hi[i].v) + '), a level where sellers appeared before.'); break; }
    const seen = new Set(); return out.filter((x) => (seen.has(x.key) ? false : (seen.add(x.key), true)));
  }

  // ---------- options: Black-Scholes ----------
  function cdf(x) { const t = 1 / (1 + 0.2316419 * Math.abs(x)), d = 0.3989423 * Math.exp((-x * x) / 2), p = d * t * (0.3193815 + t * (-0.3565638 + t * (1.781478 + t * (-1.821256 + t * 1.330274)))); return x >= 0 ? 1 - p : p; }
  function bs(spot, k, type, days, vol, r = 0.065) {
    const T = Math.max(days, 0.02) / 365, sq = Math.sqrt(T), d1 = (Math.log(spot / k) + (r + (vol * vol) / 2) * T) / (vol * sq), d2 = d1 - vol * sq, call = type === 'CE', disc = Math.exp(-r * T), pdf = Math.exp((-d1 * d1) / 2) * 0.3989423;
    const price = call ? spot * cdf(d1) - k * disc * cdf(d2) : k * disc * cdf(-d2) - spot * cdf(-d1);
    const theta = ((-spot * pdf * vol) / (2 * sq) + (call ? -r * k * disc * cdf(d2) : r * k * disc * cdf(-d2))) / 365;
    return { price: Math.max(0.05, Math.round(price * 20) / 20), delta: call ? cdf(d1) : cdf(d1) - 1, gamma: pdf / (spot * vol * sq), theta, vega: (spot * pdf * sq) / 100 };
  }
  return { istParts, isOpen, barForming, expiryMillis, expiryLabel, aggregate, smaArr, emaArr, rsiArr, macdArr, readout, signals, breakoutLive, patterns, bs, cdf };
});
