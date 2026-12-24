/* Learn tab: chart-pattern library, options tutorial with a payoff lab, and the prediction explainer. Same lessons as the phone app. */
(function (root) {
  const A = root.TQA, B = root.TQB, F = root.TQF, fm = B.money;
  const L = { filter: 'All', step: 0, quiz: {}, lab: { ix: 0, si: 0, off: 0 } };
  const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const bcol = (b) => (b === 1 ? '#22c55e' : b === -1 ? '#ef4444' : '#8d98b8'), bname = (b) => (b === 1 ? 'Bullish' : b === -1 ? 'Bearish' : 'Neutral');
  const H = (t) => `<h2>${t}</h2>`, P = (t) => `<p>${t}</p>`, NOTE = (t) => `<div class="note">${t}</div>`;
  const live = () => F.IDX[0].q.live;

  function sketch(cv, l) {
    const dpr = root.devicePixelRatio || 1, w = (cv.clientWidth || 400) * dpr, h = 110 * dpr; cv.width = w; cv.height = h; const g = cv.getContext && cv.getContext('2d'); if (!g) return; g.clearRect(0, 0, w, h);
    if (l.candle) { const slot = w / (l.bars.length + 1); l.bars.forEach((b, i) => { const x = slot * (i + 1), yo = h * (1 - b[0]), yc = h * (1 - b[3]), col = b[3] >= b[0] ? '#22c55e' : '#ef4444';
      g.strokeStyle = col; g.fillStyle = col; g.lineWidth = 3 * dpr; g.beginPath(); g.moveTo(x, h * (1 - b[1])); g.lineTo(x, h * (1 - b[2])); g.stroke(); g.fillRect(x - slot * 0.18, Math.min(yo, yc), slot * 0.36, Math.max(4, Math.abs(yo - yc))); });
      if (l.bias) { const up = l.bias === 1, last = l.bars[l.bars.length - 1], lv = [['#3b82f6', up ? last[1] : last[2]], ['#f59e0b', up ? Math.min(...l.bars.map((b) => b[2])) : Math.max(...l.bars.map((b) => b[1]))]];
        g.lineWidth = 2 * dpr; g.setLineDash([8 * dpr, 6 * dpr]); lv.forEach(([col, v]) => { g.strokeStyle = col; g.beginPath(); g.moveTo(0, h * (1 - v)); g.lineTo(w, h * (1 - v)); g.stroke(); }); g.setLineDash([]); }
      return; }
    g.strokeStyle = 'rgba(141,152,184,.8)'; g.lineWidth = 2 * dpr; g.setLineDash([8 * dpr, 6 * dpr]); l.guides.forEach((q) => { g.beginPath(); g.moveTo(q[0] * w, h * (1 - q[1])); g.lineTo(q[2] * w, h * (1 - q[3])); g.stroke(); });
    g.setLineDash([]); g.strokeStyle = bcol(l.bias); g.lineWidth = 3.5 * dpr; g.beginPath(); l.pts.forEach((v, i) => { const x = (w * i) / (l.pts.length - 1), y = h * (1 - v); i ? g.lineTo(x, y) : g.moveTo(x, y); }); g.stroke();
  }
  const lbl = (k, v) => `<div class="lab">${k}</div><div>${esc(v)}</div>`;
  const lessonBody = (l) => `<canvas class="sk" data-sk="${l.key}"></canvas>${l.candle && l.bias ? '<div class="muted small">Blue dashed line: entry trigger · Orange dashed line: stop-loss</div>' : ''}${lbl('What it is', l.what)}${lbl('How to spot it', l.spot)}${lbl('How to trade it', l.trade)}${lbl('Where to put the stop-loss', l.stop)}${lbl('How reliable is it', l.reliab)}`;
  const lessonCard = (l) => `<div class="card lesson" data-key="${l.key}"><div class="hd" data-l="toggle"><span class="dot" style="background:${bcol(l.bias)}"></span><div class="t"><b>${esc(l.name)}</b><div class="muted small">${bname(l.bias)} · ${l.candle ? 'Candlestick' : 'Chart pattern'}</div></div><span style="color:#6366f1;font-weight:700">Learn</span></div><div class="bd">${lessonBody(l)}</div></div>`;

  function patterns() {
    const f = L.filter, list = TQ_LESSONS.filter((l) => (f === 'Candlestick' ? l.candle : f === 'Chart patterns' ? !l.candle : f === 'Bullish' ? l.bias === 1 : f === 'Bearish' ? l.bias === -1 : true));
    return H('Chart patterns for beginners') + P('A pattern is a shape that price has often made before a move. It is a probability, never a promise. Click a card to see a picture and how to trade it.') +
      `<div class="card"><b>Start here: the 5 basics</b>${TQ_BASICS.map((t) => `<p class="small" style="margin:6px 0">${esc(t)}</p>`).join('')}</div><div style="margin:12px 0">` +
      ['All', 'Candlestick', 'Chart patterns', 'Bullish', 'Bearish'].map((c) => `<button class="chip ${c === f ? 'on' : ''}" data-l="filter" data-v="${c}">${c}</button>`).join('') + '</div>' + list.map(lessonCard).join('') +
      NOTE('Tip: open any stock. The app scans its chart live and lists the patterns it finds, with the same explanations.');
  }
  function predict() {
    return H('How the predictions work') + P('For every stock and index the app looks at the real price history and works out two things for the next day: the chance of a bigger-than-normal move (volatility), and how close price is to breaking its 20-day high (breakout watch).') +
      `<div class="card"><b>The model</b><p class="small">A small logistic regression trained offline on about 245,000 daily bars: 54 Nifty stocks from 2000 to 2022 plus 122 NSE indices from 2026. Inputs include ATR, range compression, Bollinger width, volume spikes, gaps and recent moves.</p><b>The honest test</b><p class="small">On data it never saw, the top fifth of big-day calls were big days about 58% of the time versus 35% overall, and setups within 0.5 ATR of the 20-day high broke out 56-66% of the time versus 21% overall.</p></div>` +
      H('What 245,000 historical bars showed') + `<div class="card small"><p>Next-day direction: about 50%. No usable edge, with or without machine learning.</p><p>Big-move days: ranked with AUC 0.66-0.70, and well calibrated.</p><p>Breakout follow-through: after a breakout close, price was higher 5 days later only about 50% of the time, with or without high volume.</p></div>` +
      H('Why not 80-90% accuracy?') + P('Markets are noisy and everyone sees the same charts, so an easy edge gets competed away. Honest models on public price data usually land between 50% and 60% for direction, and any app claiming 80-90% on future prices is either testing on data it already saw or cherry-picking.') +
      NOTE('How to use an edge like this: it only pays if you also control risk. Use a stop-loss, risk 1-2% of your coins per trade, and size down on big-move days. Practise here first.');
  }

  // ---------- options tutorial ----------
  const spotOf = (i) => (F.IDX[i].q.live ? F.IDX[i].q.ltp : [24000, 79000, 52000][i]);
  const atmOf = (i) => Math.round(spotOf(i) / F.IDX[i].step) * F.IDX[i].step;
  const ivNow = () => Math.min(0.6, Math.max(0.08, F.VIX.live ? F.VIX.ltp / 100 : 0.14));
  const daysLeft = () => (A.expiryMillis(Date.now()) - Date.now()) / 86400000;
  const bsx = (s, k, t, d) => A.bs(s, k, t, d == null ? daysLeft() : d, ivNow());
  const kv = (k, v, c) => `<div class="kv"><span>${k}</span><span class="${c || ''}">${v}</span></div>`;
  const demo = () => (live() ? '' : NOTE('Live prices have not loaded yet, so the numbers below use an example Nifty level of 24,000.'));
  function o1() { return P('An option is a contract that gives you the right, but not the duty, to buy or sell something at a fixed price before a fixed date.') + P("Think of paying a small token to book a flat at today's price. If prices jump, you use the booking and gain. If prices fall, you walk away and lose only the token.") + P('In the stock market the "something" is usually an index like Nifty 50. The token you pay is called the premium, and it is the most you can lose as a buyer.') + NOTE('Options are leveraged: a small premium controls a big position. That makes gains and losses move fast, so learn here with practice coins first.'); }
  function o2() { return P('A CALL option gains value when the market goes UP. You buy a call when you expect a rise.') + P('A PUT option gains value when the market goes DOWN. You buy a put when you expect a fall, or to protect your shares.') + P('Every option has a buyer and a seller. The buyer pays the premium and has limited risk. The seller collects the premium but can lose much more if the market moves against them. Here you can only BUY options and then exit, which is the safest way to learn.') + NOTE('Memory trick: Call = Climb, Put = Plunge.'); }
  function o3() { const ix = F.IDX[0], sp = spotOf(0), atm = atmOf(0), ce = bsx(sp, atm, 'CE').price;
    return demo() + P('Strike price: the fixed price in the contract. Premium: what the option costs per unit. Expiry: the date it ends (weekly options end on a Thursday here). Lot size: options trade in bundles called lots.') +
      `<div class="card">${kv(ix.name + ' right now', fm(sp))}${kv('Nearest strike (ATM)', atm)}${kv('Next expiry', A.expiryLabel(Date.now()))}${kv(atm + ' CE premium', fm(ce))}${kv('Lot size', ix.lot)}${kv('Cost of 1 lot', fm(ce * ix.lot), 'up')}</div>` + P(`Cost of one lot = premium x lot size. If the premium moves by 10 points, one lot gains or loses 10 x ${ix.lot} = ${10 * ix.lot} coins.`); }
  function o4() { const ix = F.IDX[0], sp = spotOf(0), atm = atmOf(0); let rows = '';
    for (let i = -2; i <= 2; i++) { const k = atm + i * ix.step, pr = bsx(sp, k, 'CE').price, iv = Math.max(0, sp - k); rows += `<tr><td>${k}</td><td>${i === 0 ? 'ATM' : k < sp ? 'ITM' : 'OTM'}</td><td>${fm(pr)}</td><td>${fm(iv)}</td><td>${fm(Math.max(0, pr - iv))}</td></tr>`; }
    return demo() + P('A call is IN the money (ITM) when the index is above its strike, AT the money (ATM) when they are about equal, and OUT of the money (OTM) when the index is below the strike. For puts it is the opposite.') + P('Premium = intrinsic value + time value. Intrinsic is the real value if you exercised right now. Time value is the extra price for the chance of a bigger move before expiry.') +
      `<div class="card scroll-x"><table><tr><th>Call strike</th><th>Status</th><th>Premium</th><th>Intrinsic</th><th>Time value</th></tr>${rows}</table></div>` + NOTE('OTM options are cheap but need a bigger move to pay off, so most expire worthless. ITM options cost more but behave more like the index itself.'); }
  function o6() { const ix = F.IDX[0], sp = spotOf(0), atm = atmOf(0), ce = bsx(sp, atm, 'CE'), pe = bsx(sp, atm, 'PE');
    const r = (n, a, b) => `<tr><td>${n}</td><td>${a}</td><td>${b}</td></tr>`;
    return demo() + P('The Greeks measure how an option price reacts to changes. You only need four.') + `<div class="card"><table><tr><th>ATM ${atm}</th><th>Call</th><th>Put</th></tr>${r('Delta', fm(ce.delta), fm(pe.delta))}${r('Gamma', fm(ce.gamma, 4), fm(pe.gamma, 4))}${r('Theta / day', fm(ce.theta), fm(pe.theta))}${r('Vega / 1% vol', fm(ce.vega), fm(pe.vega))}</table></div>` +
      P('Delta: how many points the option moves for a 1-point move in the index. Near 0.5 for ATM calls, near 1 for deep ITM, near 0 for far OTM. Puts have negative delta.') + P('Gamma: how fast delta itself changes. It is highest ATM and near expiry, which is why expiry-day options swing wildly.') +
      P(`Theta: the premium lost every day just from time passing. Above, one ATM call loses about ${fm(Math.abs(ce.theta))} points per day (${fm(Math.abs(ce.theta) * ix.lot)} coins per lot). Buyers pay it, sellers earn it.`) + P('Vega: the change in premium for a 1% change in volatility. When fear (India VIX) rises, premiums rise. When it falls after an event, premiums drop even if the index did not move (IV crush).'); }
  function o7() { return P('Studies of retail option traders consistently find that most lose money. These are the usual reasons.') + `<div class="card small"><p>1. Time decay. You must be right on direction AND on timing. Being right too late still loses.</p><p>2. Cheap OTM options. They look like bargains but usually expire worthless.</p><p>3. IV crush. Buying before an event when premiums are inflated, then watching them collapse.</p><p>4. Oversized bets. Putting too many coins into one trade because the premium looks small.</p><p>5. No exit plan. Hoping instead of exiting when your idea is wrong.</p></div>` + P('A sensible routine: risk only 1-2% of your coins on one trade, choose strikes close to ATM, avoid the last two days before expiry, set an exit price for loss and for profit before you enter, and never sell naked options while learning.'); }
  function o8() { return P('Each strategy trades off cost, risk and the move you need. Try each one in the Payoff lab (lesson 5).') + `<div class="card small"><p>Buy call: you expect a clear rise. Risk: premium. Profit: unlimited.</p><p>Buy put: you expect a clear fall, or want protection. Risk: premium.</p><p>Bull call spread: buy a call and sell a higher call. Cheaper than a plain call, profit is capped.</p><p>Bear put spread: buy a put and sell a lower put. Cheaper than a plain put, profit is capped.</p><p>Long straddle: buy a call and a put at the same strike. You profit from a big move either way but pay two premiums.</p><p>Covered call (needs shares): sell a call against shares you own to earn income. Caps your upside.</p><p>Selling naked calls or puts: collects a small premium but risk is very large. Not for beginners.</p></div>` + NOTE('Here you can practise buying calls and puts under Options. Pick a strike close to ATM, set a plan, and exit when it triggers.'); }
  function quiz() { let h = ''; TQ_QUIZ.forEach((q, qi) => { const ch = L.quiz[qi]; h += `<div class="card" style="margin-bottom:10px"><b>${qi + 1}. ${esc(q.q)}</b>` + q.a.map((t, ai) => `<button class="btn" style="display:block;width:100%;text-align:left;margin-top:6px;${ch == null ? '' : ai === q.right ? 'color:#22c55e' : ai === ch ? 'color:#ef4444' : 'color:#8d98b8'}" data-l="ans" data-q="${qi}" data-a="${ai}">${esc(t)}</button>`).join('') + (ch == null ? '' : `<div class="small ${ch === q.right ? 'up' : 'dn'}" style="margin-top:8px">${ch === q.right ? 'Correct. ' : 'Not quite. '}${esc(q.why)}</div>`) + '</div>'; });
    if (Object.keys(L.quiz).length === TQ_QUIZ.length) { const s = TQ_QUIZ.filter((q, i) => L.quiz[i] === q.right).length; h += NOTE(`Your score: ${s} / ${TQ_QUIZ.length}. ` + (s === TQ_QUIZ.length ? 'Excellent. Try a small practice trade next.' : 'Review the lessons you missed and try again.')); } return h; }

  function labCalc() {
    const ix = F.IDX[L.lab.ix], sp = spotOf(L.lab.ix), atm = atmOf(L.lab.ix), legs = TQ_STRATS[L.lab.si].legs, days = daysLeft(), vol = ivNow(), off = L.lab.off;
    const kOf = (l) => atm + (off + l[1]) * ix.step, net = legs.reduce((s, l) => s + l[2] * bsx(sp, kOf(l), l[0]).price, 0);
    const atExp = (s) => legs.reduce((a, l) => a + l[2] * (l[0] === 'CE' ? Math.max(0, s - kOf(l)) : Math.max(0, kOf(l) - s)), 0) - net, today = (s) => legs.reduce((a, l) => a + l[2] * A.bs(s, kOf(l), l[0], days, vol).price, 0) - net;
    const n = 60, lo = sp * 0.94, hi = sp * 1.06, xs = Array.from({ length: n + 1 }, (_, i) => lo + ((hi - lo) * i) / n), e = xs.map(atExp), t = xs.map(today);
    const wide = Array.from({ length: 401 }, (_, i) => sp * 0.5 + (sp * i) / 400), wp = wide.map(atExp), maxP = Math.max(...wp), minP = Math.min(...wp), last = wp[wp.length - 1];
    const ug = last >= maxP - 1e-6 && last > wp[wp.length - 20] + 1, ul = last <= minP + 1e-6 && last < wp[wp.length - 20] - 1, be = []; for (let i = 1; i < wide.length; i++) if ((wp[i - 1] < 0 && wp[i] >= 0) || (wp[i - 1] > 0 && wp[i] <= 0)) be.push(wide[i]);
    return { ix, sp, atm, net, e, t, n, maxP, minP, ug, ul, be };
  }
  function lab() {
    const c = labCalc(), strikeTxt = `${L.lab.off >= 0 ? '+' : ''}${L.lab.off} step${Math.abs(L.lab.off) === 1 ? '' : 's'} from ATM (${c.atm})`;
    return demo() + F.IDX.map((x, i) => `<button class="chip ${i === L.lab.ix ? 'on' : ''}" data-l="labix" data-v="${i}">${x.name}</button>`).join('') + '<br>' + TQ_STRATS.map((s, i) => `<button class="chip ${i === L.lab.si ? 'on' : ''}" data-l="labsi" data-v="${i}">${s.name}</button>`).join('') +
      `<div class="small" style="margin:6px 0">Strike offset: ${strikeTxt}</div><input type="range" min="-4" max="4" step="1" value="${L.lab.off}" data-l="laboff"><canvas id="payoff" style="width:100%;height:200px;background:#0b1020;border-radius:8px;margin-top:8px"></canvas>` +
      '<div class="muted small">Solid line: profit or loss per unit at expiry. Dashed purple: value if the index moved today. Vertical line: current level ' + fm(c.sp) + '.</div>' +
      `<div class="card" style="margin-top:10px">${kv(c.net >= 0 ? 'You pay (net premium)' : 'You receive (net premium)', `${fm(Math.abs(c.net))} per unit · ${fm(Math.abs(c.net) * c.ix.lot)} per lot`)}${kv('Max profit', c.ug ? 'Unlimited' : fm(c.maxP * c.ix.lot) + ' per lot', 'up')}${kv('Max loss', c.ul ? 'Unlimited!' : fm(-c.minP * c.ix.lot) + ' per lot', 'dn')}${kv('Break-even at expiry', c.be.length ? c.be.map((x) => fm(x, 0)).join(' and ') : 'None')}</div>` +
      (TQ_STRATS[L.lab.si].name.includes('risky') ? NOTE('Warning: selling a naked call has unlimited risk. It is shown for learning only, and the app does not let you sell options.') : '');
  }
  function drawLab() {
    const cv = document.getElementById('payoff'); if (!cv || !cv.getContext) return; const c = labCalc(), dpr = root.devicePixelRatio || 1, w = (cv.clientWidth || 600) * dpr, h = 200 * dpr; cv.width = w; cv.height = h; const g = cv.getContext('2d'); if (!g) return;
    const all = c.e.concat(c.t, [0]), mn = Math.min(...all), mx = Math.max(...all), r = mx - mn || 1, X = (i) => (w * i) / c.n, Y = (v) => h * (1 - (v - mn) / r);
    g.strokeStyle = '#8d98b8'; g.lineWidth = dpr; g.beginPath(); g.moveTo(0, Y(0)); g.lineTo(w, Y(0)); g.stroke();
    g.setLineDash([8 * dpr, 6 * dpr]); g.strokeStyle = 'rgba(141,152,184,.6)'; g.beginPath(); g.moveTo(w / 2, 0); g.lineTo(w / 2, h); g.stroke();
    g.strokeStyle = '#a78bfa'; g.lineWidth = 2 * dpr; g.beginPath(); c.t.forEach((v, i) => (i ? g.lineTo(X(i), Y(v)) : g.moveTo(X(i), Y(v)))); g.stroke(); g.setLineDash([]);
    g.strokeStyle = c.e[c.e.length - 1] >= c.e[0] ? '#22c55e' : '#ef4444'; g.lineWidth = 3 * dpr; g.beginPath(); c.e.forEach((v, i) => (i ? g.lineTo(X(i), Y(v)) : g.moveTo(X(i), Y(v)))); g.stroke();
  }
  function options() {
    const s = L.step; const body = [o1, o2, o3, o4, lab, o6, o7, o8, quiz][s]();
    return `<div style="height:6px;background:#1a2340;border-radius:4px;margin:8px 0"><div style="height:6px;width:${((s + 1) / TQ_OPT_STEPS.length) * 100}%;background:#6366f1;border-radius:4px"></div></div><div class="muted small">Lesson ${s + 1} of ${TQ_OPT_STEPS.length}</div>` + H(TQ_OPT_STEPS[s]) + body +
      `<div class="row" style="margin-top:16px"><button class="btn auto" data-l="prev" ${s === 0 ? 'disabled' : ''}>Back</button><span></span><button class="btn pri auto" data-l="next" ${s === TQ_OPT_STEPS.length - 1 ? 'disabled' : ''}>Next</button></div>`;
  }

  function hub() { const c = (h, t, d) => `<a href="${h}" class="card" style="display:block;margin-bottom:10px;color:inherit"><b>${t}</b><div class="muted small">${d}</div></a>`;
    return H('Learn trading') + P('Short, practical lessons that use live prices from the app. Nothing here is investment advice.') + c('#/learn/patterns', 'Chart patterns for beginners', 'Candlesticks, triangles, double tops and more, with pictures') + c('#/learn/options', 'Options trading tutorial', 'Calls, puts, Greeks and a payoff lab, step by step') + c('#/learn/predict', 'How the predictions work', 'What the volatility and breakout signals can and cannot tell you'); }

  const TQL = { lessonBody, sketchAll(el) { el.querySelectorAll('canvas.sk').forEach((cv) => { const l = TQ_LESSONS.find((x) => x.key === cv.dataset.sk); if (l) sketch(cv, l); }); },
    mount(el, sub) {
      const draw = () => { el.innerHTML = (sub === 'patterns' ? '<a href="#/learn" class="muted small">← Learn</a>' : sub ? '<a href="#/learn" class="muted small">← Learn</a>' : '') + (sub === 'patterns' ? patterns() : sub === 'options' ? options() : sub === 'predict' ? predict() : hub()); TQL.sketchAll(el); drawLab(); };
      el.onclick = (e) => { const t = e.target.closest('[data-l]'); if (!t) return; const a = t.dataset.l;
        if (a === 'toggle') { const card = t.closest('.lesson'); card.classList.toggle('open'); TQL.sketchAll(card); return; }
        if (a === 'filter') L.filter = t.dataset.v; else if (a === 'next') L.step = Math.min(L.step + 1, TQ_OPT_STEPS.length - 1); else if (a === 'prev') L.step = Math.max(L.step - 1, 0);
        else if (a === 'labix') { L.lab.ix = +t.dataset.v; L.lab.off = 0; } else if (a === 'labsi') L.lab.si = +t.dataset.v; else if (a === 'ans') { if (L.quiz[+t.dataset.q] == null) L.quiz[+t.dataset.q] = +t.dataset.a; } else return; draw(); };
      el.oninput = (e) => { if (e.target.dataset.l === 'laboff') { L.lab.off = +e.target.value; draw(); const r = el.querySelector('[data-l=laboff]'); if (r) r.focus(); } };
      draw(); } };
  root.TQL = TQL;
})(typeof window !== 'undefined' ? window : globalThis);
