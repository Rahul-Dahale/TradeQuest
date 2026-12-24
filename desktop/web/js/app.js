/* TradeQuest for Windows: screens and account sync. Trading rules live in broker.js; prices in feed.js; lessons in learn.js. */
(function (root) {
  const A = root.TQA, B = root.TQB, F = root.TQF, fm = B.money, doc = root.document;
  const $ = (s, el) => (el || doc).querySelector(s), esc = (s) => String(s == null ? '' : s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const sg = (x) => (x >= 0 ? '+' : '') + fm(x), cl = (x) => (x >= 0 ? 'up' : 'dn'), main = () => $('#main');
  const S = { acct: null, ut: '', busy: false, cur: null, tf: 1, tk: { side: 'B', type: 'D', kind: 'MARKET' }, ord: 'orders', optIx: 0, chart: null, sigAt: 0, chartKey: '', mode: 'login', lastRender: 0 };

  const ctx = { now: () => Date.now(),
    price: (s) => { const q = F.Q[B.canon(s)]; return q && q.live && q.ltp > 0 ? q.ltp : null; }, prev: (s) => { const q = F.Q[B.canon(s)]; return q && q.live && q.prev > 0 ? q.prev : null; },
    iname: (i) => F.IDX[i].name, lot: (i) => F.IDX[i].lot,
    prem: (i, k, t) => { const q = F.IDX[i].q; if (!q.live || !(q.ltp > 0)) return null; return A.bs(q.ltp, k, t, (A.expiryMillis(Date.now()) - Date.now()) / 86400000, iv()).price; } };
  const iv = () => Math.min(0.6, Math.max(0.08, F.VIX.live ? F.VIX.ltp / 100 : 0.14));
  const api = F.api = (p, b) => root.fetch(p, { method: b === undefined ? 'GET' : 'POST', headers: { 'X-TQ-Token': root.TQ_TOKEN, 'Content-Type': 'application/json' }, body: b === undefined ? undefined : JSON.stringify(b) }).then((r) => r.json());

  function toast(msg, err) { const t = doc.createElement('div'); t.className = 'toast' + (err ? ' err' : ''); t.textContent = msg; $('#toast').appendChild(t); setTimeout(() => t.remove(), err ? 6000 : 3800); }
  const typing = () => { const e = doc.activeElement; return e && /INPUT|SELECT|TEXTAREA/.test(e.tagName); };
  const parseAcct = (js) => { try { const a = JSON.parse(js); return a && typeof a.coins === 'number' ? B.normalize(a) : null; } catch (e) { return null; } };

  // ---------------------------------------------------------------- account sync
  /** Reads the latest account, applies fn to it, writes it back. If the phone changed it meanwhile, reads again and retries. fn returns an error string or null. */
  async function mutate(fn, o = {}) {
    if (S.busy) { toast('Please wait, saving…', true); return false; } S.busy = true;
    try {
      for (let attempt = 0; attempt < 3; attempt++) {
        const p = await api('/api/pull'); if (p.error) { if (p.error === 'auth') return showLogin('Please log in again.'); toast(p.error, true); return false; }
        const a = parseAcct(p.data); if (!a) { toast('Account data not found.', true); return false; }
        const adm = (p.adminAdjust && p.adminAdjust !== 0) || (p.adminSetCoins != null); if (adm) B.applyAdmin(a, ctx, p.adminSetCoins, p.adminAdjust || 0);
        const err = fn(a, ctx); if (err) { S.acct = parseAcct(p.data); S.ut = p.updateTime; render(true); toast(err, true); return false; }
        const r = await api('/api/push', { data: B.serialize(a), coins: a.coins, name: a.n || p.name || '', username: a.u || p.username || '', email: a.em || p.email || '', updateTime: p.updateTime, clearAdmin: !!adm });
        if (r.conflict) continue; if (r.error) { toast(r.error, true); return false; }
        S.acct = a; S.ut = r.updateTime; if (!o.quiet && a.nt[0] && Date.now() - a.nt[0][0] < 5000) toast(a.nt[0][2] + ': ' + a.nt[0][3]); render(true); return true;
      }
      toast('Your account changed on another device. Please try again.', true); return false;
    } finally { S.busy = false; }
  }
  async function syncFromCloud() { if (!S.acct || S.busy || typing()) return; const p = await api('/api/pull'); if (p.error || p.updateTime === S.ut) return; const a = parseAcct(p.data); if (a) { S.acct = a; S.ut = p.updateTime; render(true); toast('Account updated from another device.'); } }
  async function processTick() { if (!S.acct || S.busy) return; const c = JSON.parse(JSON.stringify(S.acct)); let need = false; try { need = B.process(c, ctx); } catch (e) { return; } if (need) await mutate((a) => { B.process(a, ctx); return null; }, { quiet: false }); }

  // ---------------------------------------------------------------- login
  function showLogin(msg) { S.acct = null; $('#app').classList.add('hidden'); $('#login').classList.remove('hidden'); $('#login-err').textContent = msg || ''; $('#cfg-warn').textContent = S.cfg && S.cfg.configured === false ? 'google-services.json was not found next to the program. See README.txt.' : ''; return false; }
  function setMode(m) { S.mode = m; doc.querySelectorAll('.tab').forEach((t) => t.classList.toggle('on', t.dataset.a === 'tab-' + m)); $('#f-signup').classList.toggle('hidden', m !== 'signup'); $('#f-ref').classList.toggle('hidden', m !== 'signup'); $('#go').textContent = m === 'signup' ? 'Create account' : 'Log in'; $('#login-err').textContent = ''; }
  async function submit() {
    const err = $('#login-err'); err.textContent = ''; const btn = $('#go'); btn.disabled = true;
    try { const em = $('#em').value, pw = $('#pw').value, remember = $('#rem').checked;
      const r = S.mode === 'signup' ? await api('/api/signup', { name: $('#su-name').value, username: $('#su-user').value, email: em, password: pw, ref: $('#su-ref').value, remember }) : await api('/api/login', { email: em, password: pw, remember });
      if (r.error) { err.textContent = r.error; return; } $('#pw').value = ''; await enter(); } catch (e) { err.textContent = 'Could not reach the local program.'; } finally { btn.disabled = false; }
  }
  async function enter() {
    const p = await api('/api/pull'); if (p.error) return showLogin(p.error === 'auth' ? '' : p.error);
    const a = parseAcct(p.data); if (!a) return showLogin('Account data not found.');
    S.acct = a; S.ut = p.updateTime; $('#login').classList.add('hidden'); $('#app').classList.remove('hidden'); $('#who').textContent = (a.n || '') + ' @' + (a.u || '');
    if (!S.started) { S.started = true; F.cfg = S.cfg || {}; F.start(onFeed); setInterval(processTick, 3000); setInterval(syncFromCloud, 30000); }
    if ((p.adminAdjust && p.adminAdjust !== 0) || p.adminSetCoins != null) await mutate(() => null);
    route();
  }
  function onFeed() { $('#feed').textContent = F.status; if (!S.acct) return; if (S.cur) updateDetail(); else if (!typing() && Date.now() - S.lastRender > 2500 && ['home', 'portfolio', 'options'].includes(S.route)) render(true); }

  // ---------------------------------------------------------------- shared pieces
  const sigCache = {};
  function sigFor(q) { const now = Date.now(), c = sigCache[q.sym]; if (c && now - c.t < 30000 && c.n === q.daily.length && c.px === q.ltp) return c.v; const d = q.daily, last = d.length ? d[d.length - 1].t : 0, forming = A.barForming(last, now), done = forming ? d.slice(0, -1) : d, s = A.signals(done);
    const v = { vol: s.vol, brk: forming ? A.breakoutLive(done, q.ltp) : s.brk, forming }; sigCache[q.sym] = { t: now, n: d.length, px: q.ltp, v }; return v; }
  function sigPanel(q) {
    if (!q.live) return '<div class="card muted">Signals need live market data. Connect to the internet and wait a few seconds for prices to load.</div>';
    const s = sigFor(q), v = s.vol, b = s.brk; if (!v.ok) return '<div class="card muted">Loading price history… the signals need about 150 daily candles.</div>';
    const vc = v.probBig >= 0.5 ? 'amber' : v.probBig >= 0.33 ? 'muted' : 'up';
    const brk = b.brokeToday ? `<b class="up">Closed above its 20-day high of ${fm(b.level)}</b><div class="small muted">Past data shows follow-through after such a breakout is close to a coin flip (about 50% higher five days later), even on high volume. Treat it as a level to protect: a stop just under ${fm(b.level)} is the usual plan.</div>`
      : `<b class="${b.probSoon >= 0.4 ? 'amber' : 'muted'}">${fm(b.distAtr, 1)} ATR below its 20-day high of ${fm(b.level)}</b><div class="small muted">In past data, ${Math.round(b.probSoon * 100)}% of setups at this distance closed above that high within 5 trading days (all setups: 21%). ${b.probSoon >= 0.4 ? 'This one is close: watch for a close above it with rising volume.' : 'It is not close enough to call a breakout setup yet.'}</div>`;
    return `<h2>Volatility and breakout watch</h2><div class="card"><div class="small muted">${s.forming ? "Built from completed daily bars up to yesterday's close. Today's candle is still forming, so it is left out. Breakout distance uses the live price." : "Includes today's completed daily bar."}</div>
      <div class="lab" style="margin-top:10px">${s.forming ? "TODAY'S MOVE" : "TOMORROW'S MOVE"}</div><div class="row"><b class="${vc}">${v.level}</b><span class="muted small" style="text-align:right">${Math.round(v.probBig * 100)}% chance of a big day</span></div>
      <div class="small muted">A big day means a high-to-low range more than 1.2x this stock's normal. It happens on about 35% of days. Normal range ${fm(v.normalPct)}% of price, ATR ${fm(v.atrPct)}%. Size your position and stop to match: wider stops on big days, smaller size.</div>
      <div class="lab" style="margin-top:12px">BREAKOUT WATCH</div>${brk}
      <div class="small muted" style="margin-top:12px">Trained offline on 245,000 daily bars. On unseen data, the top fifth of big-day calls were big days 58% of the time versus 35% overall, and setups within 0.5 ATR of the high broke out 56-66% of the time versus 21%. Next-day direction showed no edge (about 50%).</div></div>`;
  }
  function patPanel(bars) {
    const f = A.patterns(bars), col = (b) => (b === 1 ? '#22c55e' : b === -1 ? '#ef4444' : '#8d98b8'), nm = (b) => (b === 1 ? 'Bullish' : b === -1 ? 'Bearish' : 'Neutral');
    return '<h2>Patterns spotted on this chart</h2><div class="card">' + (f.length ? f.map((p) => { const les = TQ_LESSONS.find((l) => l.key === p.key); return `<div class="lesson" data-a="pat" style="padding:8px 0;border-bottom:1px solid #1d2646"><div class="hd"><span class="dot" style="background:${col(p.bias)}"></span><b class="t">${esc(p.name)}</b><span style="color:${col(p.bias)}" class="small">${nm(p.bias)}</span></div><div class="small muted">${esc(p.note)}</div>${les ? `<div class="bd">${TQL.lessonBody(les)}</div><div class="small" style="color:#6366f1">Click to learn how to trade it</div>` : ''}</div>`; }).join('') : '<div class="muted small">No clear pattern right now. That is normal: most of the time there is none. Switch the timeframe to look again.</div>') + '<div class="small muted" style="margin-top:8px">Patterns raise or lower the odds. They do not guarantee anything.</div></div>';
  }
  function readoutPanel(bars) { const r = A.readout(bars); if (!r.length) return ''; return '<h2>Trend and momentum read</h2><div class="card">' + r.map((x) => `<div style="padding:3px 0"><span class="dot" style="background:${x[1] === 1 ? '#22c55e' : x[1] === -1 ? '#ef4444' : '#8d98b8'}"></span>${esc(x[0])}</div>`).join('') + '<div class="small muted" style="margin-top:8px">These describe the chart right now. Next-day direction itself showed no reliable edge in testing.</div></div>'; }

  // ---------------------------------------------------------------- Home
  function home() {
    const a = S.acct, st = B.stats(a, ctx), net = a.coins + st.cur, open = A.isOpen(Date.now());
    const idxCards = F.IDX.map((x, i) => { const q = x.q, chg = q.prev > 0 ? (q.ltp / q.prev - 1) * 100 : 0; return `<a href="#/index/${i}" class="card" style="color:inherit"><div class="muted small">${x.name}</div><div class="bold" style="font-size:18px">${q.live ? fm(q.ltp) : '…'}</div><div class="${cl(chg)}">${q.live ? sg(chg) + '%' : ''}</div></a>`; }).join('') +
      `<div class="card"><div class="muted small">India VIX</div><div class="bold" style="font-size:18px">${F.VIX.live ? fm(F.VIX.ltp) : '…'}</div><div class="muted small">drives option prices</div></div>`;
    const wl = (a.w || []).map(B.canon).filter((s) => F.Q[s]), row = (q) => { const chg = q.prev > 0 ? (q.ltp / q.prev - 1) * 100 : 0, s = q.live ? sigFor(q) : null;
      return `<tr class="click" data-go="#/stock/${q.sym}"><td><b>${q.sym}</b><div class="muted small">${esc(q.name)}</div></td><td>${q.live ? fm(q.ltp) : '…'}</td><td class="${cl(chg)}">${q.live ? sg(chg) + '%' : ''}</td><td>${s && s.vol.ok ? Math.round(s.vol.probBig * 100) + '%' : '-'}</td><td>${s && s.brk.ok ? (s.brk.brokeToday ? 'Broke out' : fm(s.brk.distAtr, 1) + ' ATR · ' + Math.round(s.brk.probSoon * 100) + '%') : '-'}</td></tr>`; };
    const head = '<tr><th>Stock</th><th>Price</th><th>Change</th><th>Big day</th><th>20-day high</th></tr>';
    return `<div class="row" style="margin-bottom:6px"><h2 style="margin:0">Hello ${esc(a.n || '')} 👋</h2><span class="auto">${open ? '<span class="badge live">MARKET OPEN</span>' : '<span class="badge closed">MARKET CLOSED</span>'}</span></div>
      <div class="grid g4"><div class="card stat"><div class="l">Net worth</div><div class="v">${fm(net)}</div></div><div class="card stat"><div class="l">Coins (cash)</div><div class="v">${fm(a.coins)}</div></div><div class="card stat"><div class="l">Invested</div><div class="v">${fm(st.inv)}</div></div><div class="card stat"><div class="l">Today / overall P&amp;L</div><div class="v ${cl(st.pl)}">${sg(st.pl)}</div><div class="small ${cl(st.day)}">today ${sg(st.day)}</div></div></div>
      <h2>Markets</h2><div class="grid g4">${idxCards}</div>
      ${wl.length ? '<h2>Your watchlist</h2><div class="card scroll-x"><table>' + head + wl.map((s) => row(F.Q[s])).join('') + '</table></div>' : ''}
      <h2>All stocks</h2><div class="card scroll-x"><table>${head}${F.STOCKS.map((s) => row(F.Q[s.sym])).join('')}</table></div>
      <div class="small muted" style="margin-top:8px">"Big day" = chance tomorrow's range is above normal. "20-day high" = distance below it and the historical chance of breaking it within 5 days. Click a stock for charts, orders and lessons.</div>`;
  }

  // ---------------------------------------------------------------- stock / index detail
  const TFS = [[1, '1m'], [5, '5m'], [15, '15m'], ['D', '1D']];
  function openDetail(kind, key) {
    const q = kind === 'stock' ? F.Q[B.canon(key)] : F.IDX[+key].q; if (!q) { location.hash = '#/home'; return; } S.cur = { kind, q, key, sigAt: 0, chartKey: '' }; S.chart = null;
    const m = main(); const star = kind === 'stock' ? '<button class="btn auto" data-a="star" id="star"></button>' : `<a class="btn auto" href="#/options">Trade options</a>`;
    m.innerHTML = `<a href="#/${kind === 'stock' ? 'home' : 'home'}" class="muted small">← Back</a><div class="row" style="align-items:flex-start;margin:6px 0 12px"><div><div style="font-size:22px;font-weight:800">${esc(q.name)} <span class="muted small">${kind === 'stock' ? q.sym + ' · ' + q.sector : 'Index'}</span></div><div><span id="px" class="bold" style="font-size:26px"></span> <span id="chg"></span> <span id="live" class="badge"></span></div><div class="muted small" id="ohlc"></div></div>${star}</div>
      <div class="grid ${kind === 'stock' ? 'g2' : ''}"><div><div class="card"><div id="tfs">${TFS.concat([[-1, '1M'], [-3, '3M'], [-5, '5M']]).map((t) => `<button class="chip ${t[0] === S.tf ? 'on' : ''}" data-a="tf" data-v="${t[0]}">${t[1]}</button>`).join('')}<button class="chip" id="zin">Zoom +</button><button class="chip" id="zout">Zoom −</button><div id="odds" class="muted small"></div></div><div id="chartBox"></div></div><div id="read"></div><div id="sig"></div><div id="pat"></div></div>${kind === 'stock' ? '<div><div class="card" id="ticket"></div><div id="pos" style="margin-top:14px"></div></div>' : ''}</div>`;
    if (kind === 'stock') drawTicket(); updateDetail(true);
  }
  function drawTicket() {
    const t = S.tk, q = S.cur.q, buy = t.side === 'B';
    $('#ticket').innerHTML = `<h3>Place an order</h3><div class="seg"><button class="${buy ? 'on b' : ''}" data-a="side" data-v="B">BUY</button><button class="${!buy ? 'on s' : ''}" data-a="side" data-v="S">SELL</button></div>
      <div class="seg"><button class="${t.type === 'D' ? 'on' : ''}" data-a="type" data-v="D">Delivery</button><button class="${t.type === 'I' ? 'on' : ''}" data-a="type" data-v="I">Intraday (5x)</button></div>
      <label>Quantity (whole shares)</label><input id="tk-qty" type="number" min="1" step="1" value="${S.tk.qty || 1}">
      <div class="seg"><button class="${t.kind === 'MARKET' ? 'on' : ''}" data-a="kind" data-v="MARKET">Market</button><button class="${t.kind === 'LIMIT' ? 'on' : ''}" data-a="kind" data-v="LIMIT">Limit</button></div>
      <div class="${t.kind === 'LIMIT' ? '' : 'hidden'}"><label>Limit price</label><input id="tk-limit" type="number" step="0.05" value="${S.tk.limit || (q.ltp ? q.ltp.toFixed(2) : '')}"><label>Validity</label><select id="tk-val"><option value="DAY">Day</option><option value="IOC">IOC (fill now or cancel)</option></select></div>
      <div class="${t.type === 'I' ? '' : 'hidden'}"><label>Stop-loss price (optional)</label><input id="tk-sl" type="number" step="0.05" value="${S.tk.sl || ''}"></div>
      <div id="est" class="small muted" style="margin-top:10px"></div><button class="btn ${buy ? 'buy' : 'sell'} full" data-a="place" id="place">${buy ? 'Buy' : 'Sell'} ${q.sym}</button><div class="small muted" style="margin-top:8px">Practice coins only. ${t.type === 'I' ? 'Intraday positions close automatically at the end of the day.' : ''}</div>`;
    estimate();
  }
  function ticketReq() { const g = (id) => { const e = $(id); return e ? parseFloat(e.value) : 0; }; const t = S.tk; return { sym: S.cur.q.sym, side: t.side, type: t.type, qty: Math.floor(g('#tk-qty')), kind: t.kind, limit: g('#tk-limit') || 0, validity: ($('#tk-val') || {}).value || 'DAY', sl: t.type === 'I' ? g('#tk-sl') || 0 : 0 }; }
  function estimate() {
    const e = $('#est'); if (!e || !S.cur) return; const r = ticketReq(), q = S.cur.q, px = r.kind === 'LIMIT' && r.limit > 0 ? r.limit : q.ltp; if (!(r.qty > 0) || !(px > 0)) { e.textContent = ''; return; }
    const v = px * r.qty, f = B.charges(v, r.side, r.type); e.innerHTML = `Value ${fm(v)} · charges ${fm(f.total)}` + (r.type === 'I' ? `<br>Margin needed about ${fm(v / B.LEV)}` : r.side === 'B' ? `<br>Total ${fm(v + f.total)}` : '') + `<br>Coins available ${fm(S.acct.coins)}`;
  }
  function posPanel() {
    const a = S.acct, s = S.cur.q.sym, h = a.h[s] || a.h[Object.keys(a.h).find((k) => B.canon(k) === s)], d = a.d[s], po = a.po.filter((p) => B.canon(p[1]) === s), q = S.cur.q; let html = '';
    if (h) html += `<div class="card"><h3>Your holding</h3>${kvh('Quantity', h[0])}${kvh('Average price', fm(h[1]))}${kvh('Value', fm(h[0] * q.ltp))}${kvh('P&L', sg((q.ltp - h[1]) * h[0]), cl(q.ltp - h[1]))}</div>`;
    if (d) html += `<div class="card" style="margin-top:14px"><h3>Intraday position</h3>${kvh('Quantity', d[0] + (d[0] < 0 ? ' (short)' : ''))}${kvh('Average price', fm(d[1]))}${kvh('Margin used', fm(d[2]))}${kvh('Stop-loss', d[3] > 0 ? fm(d[3]) : 'none')}${kvh('P&L', sg((q.ltp - d[1]) * d[0]), cl((q.ltp - d[1]) * d[0]))}<div class="row" style="margin-top:8px"><button class="btn sm" data-a="close-int" data-s="${s}">Close position</button><button class="btn sm" data-a="sl-int" data-s="${s}">Set stop-loss</button></div></div>`;
    if (po.length) html += `<div class="card" style="margin-top:14px"><h3>Pending limit orders</h3>${po.map((p) => `<div class="row small" style="margin:4px 0"><span>${p[2] === 'B' ? 'Buy' : 'Sell'} ${p[4]} at ${fm(p[5])} (${p[7]})</span><button class="btn sm auto" data-a="cancel-po" data-id="${p[0]}">Cancel</button></div>`).join('')}</div>`;
    return html;
  }
  const kvh = (k, v, c) => `<div class="kv"><span>${k}</span><span class="${c || ''}">${v}</span></div>`;
  function updateDetail(force) {
    const c = S.cur; if (!c) return; const q = c.q, chg = q.prev > 0 ? (q.ltp / q.prev - 1) * 100 : 0, open = A.isOpen(Date.now());
    $('#px').textContent = q.live ? fm(q.ltp) : '…'; $('#chg').innerHTML = q.live ? `<span class="${cl(chg)}">${sg(q.ltp - q.prev)} (${sg(chg)}%)</span>` : ''; const lv = $('#live'); lv.className = 'badge ' + (!q.live ? 'off' : open ? 'live' : 'closed'); lv.textContent = !q.live ? 'WAITING FOR PRICES' : open ? 'LIVE' : 'MARKET CLOSED · LAST PRICE';
    $('#ohlc').textContent = q.live ? `Open ${fm(q.open)} · High ${fm(q.high)} · Low ${fm(q.low)} · Prev close ${fm(q.prev)}` + (q.vol ? ' · Volume ' + Number(q.vol).toLocaleString('en-US') : '') : '';
    const st = $('#star'); if (st) { const on = (S.acct.w || []).map(B.canon).includes(q.sym); st.textContent = on ? '★ Watching' : '☆ Watch'; }
    const bars = F.bars(q, S.tf); drawChart(bars, force);
    const now = Date.now(); if (force || now - c.sigAt > 20000) { c.sigAt = now; $('#sig').innerHTML = sigPanel(q); const keep = [...doc.querySelectorAll('#pat .lesson.open')].map((x) => x.querySelector('.t') && x.querySelector('.t').textContent); $('#pat').innerHTML = patPanel(bars); $('#read').innerHTML = readoutPanel(bars); doc.querySelectorAll('#pat .lesson').forEach((x) => { if (keep.includes(x.querySelector('.t').textContent)) x.classList.add('open'); }); TQL.sketchAll($('#pat')); }
    if (c.kind === 'stock') { const p = $('#pos'); if (p && !typing()) p.innerHTML = posPanel(); estimate(); }
  }
  doc.addEventListener('click', (e) => { const id = e.target.id; if ((id !== 'zin' && id !== 'zout') || !S.chart) return; const ts = S.chart.ch.timeScale(), r = ts.getVisibleLogicalRange(); if (r) ts.setVisibleLogicalRange({ from: r.to - (r.to - r.from) * (id === 'zin' ? 0.67 : 1.5), to: r.to }); });
  function odds(bars) { // replay idea from day-trader-skill (MIT)
    const el = $('#odds'); if (!el) return; const c = bars.slice(-121).map((b) => b.c); if (c.length < 20) { el.textContent = ''; return; }
    const r = c.slice(1).map((v, i) => v / c[i]), last = c[c.length - 1], ends = [];
    for (let n = 0; n < 2000; n++) { let p = last; for (let j = 0; j < 10; j++) p *= r[Math.floor(Math.random() * r.length)]; ends.push(p); }
    ends.sort((a, b) => a - b); el.textContent = `Next 10 candles, simulated: higher in ${Math.round(ends.filter((v) => v > last).length / 20)}% of replays; 8 in 10 end between ${fm(ends[200])} and ${fm(ends[1800])}. Not a forecast.`;
  }
  function drawChart(bars, force) {
    const c = S.cur, box = $('#chartBox'); if (!box) return; const L = root.LightweightCharts; if (!L) { box.innerHTML = '<div class="muted" style="padding:20px">Chart library not loaded.</div>'; return; }
    if (!S.chart) { const ch = L.createChart(box, { width: box.clientWidth || 700, height: 380, layout: { background: { color: '#131a2e' }, textColor: '#8d98b8' }, grid: { vertLines: { color: '#1d2646' }, horzLines: { color: '#1d2646' } }, timeScale: { timeVisible: true, secondsVisible: false, borderColor: '#27325a' }, rightPriceScale: { borderColor: '#27325a' } });
      const cs = ch.addCandlestickSeries({ upColor: '#22c55e', downColor: '#ef4444', wickUpColor: '#22c55e', wickDownColor: '#ef4444', borderVisible: false }), vs = ch.addHistogramSeries({ priceFormat: { type: 'volume' }, priceScaleId: '' }); vs.priceScale().applyOptions({ scaleMargins: { top: 0.82, bottom: 0 } });
      S.chart = { ch, cs, vs }; if (root.ResizeObserver) new root.ResizeObserver(() => { if (S.chart && box.clientWidth) S.chart.ch.applyOptions({ width: box.clientWidth }); }).observe(box); }
    const last = bars[bars.length - 1], key = S.tf + '|' + bars.length + '|' + (last ? last.t + '|' + last.c : ''); if (!force && key === c.chartKey) return; const first = c.chartKey.split('|')[0] !== String(S.tf) || !c.chartKey; c.chartKey = key; odds(bars);
    const data = [], vol = []; let lt = -1; for (const b of bars) { const t = Math.floor(b.t / 1000) + 19800; if (t <= lt) continue; lt = t; data.push({ time: t, open: b.o, high: b.h, low: b.l, close: b.c }); vol.push({ time: t, value: b.v || 0, color: b.c >= b.o ? 'rgba(34,197,94,.35)' : 'rgba(239,68,68,.35)' }); }
    S.chart.cs.setData(data); S.chart.vs.setData(vol); if (first) S.chart.ch.timeScale().fitContent();
  }

  // ---------------------------------------------------------------- Portfolio / Options / Orders / Account
  const tbl = (head, rows, empty) => rows.length ? `<div class="card scroll-x"><table><tr>${head.map((h) => `<th>${h}</th>`).join('')}</tr>${rows.join('')}</table></div>` : `<div class="card muted small">${empty}</div>`;
  function optRows(a) { return Object.entries(a.op2).map(([k, x]) => { const pr = ctx.prem(x[0], x[1], x[2]), cur = pr == null ? x[4] : pr, pl = (cur - x[4]) * x[5] * x[3]; return `<tr><td><b>${esc(k)}</b></td><td>${x[3]} lot(s)</td><td>${fm(x[4])}</td><td>${fm(cur)}</td><td class="${cl(pl)}">${sg(pl)}</td><td><button class="btn sm" data-a="exit-opt" data-k="${esc(k)}">Exit</button></td></tr>`; }); }
  function portfolio() {
    const a = S.acct, st = B.stats(a, ctx), q = (s) => F.Q[B.canon(s)];
    const hold = Object.entries(a.h).map(([k, x]) => { const qq = q(k), px = qq && qq.live ? qq.ltp : x[1], pl = (px - x[1]) * x[0]; return `<tr class="click" data-go="#/stock/${B.canon(k)}"><td><b>${B.canon(k)}</b></td><td>${x[0]}</td><td>${fm(x[1])}</td><td>${qq && qq.live ? fm(px) : 'n/a'}</td><td>${fm(px * x[0])}</td><td class="${cl(pl)}">${sg(pl)}</td></tr>`; });
    const intr = Object.entries(a.d).map(([k, x]) => { const qq = q(k), px = qq && qq.live ? qq.ltp : x[1], pl = (px - x[1]) * x[0]; return `<tr><td><b>${k}</b></td><td>${x[0]}</td><td>${fm(x[1])}</td><td>${fm(px)}</td><td>${x[3] > 0 ? fm(x[3]) : '-'}</td><td class="${cl(pl)}">${sg(pl)}</td><td><button class="btn sm" data-a="close-int" data-s="${k}">Close</button> <button class="btn sm" data-a="sl-int" data-s="${k}">Stop-loss</button></td></tr>`; });
    const pend = a.po.map((p) => `<tr><td><b>${B.canon(p[1])}</b></td><td>${p[2] === 'B' ? 'Buy' : 'Sell'} ${p[3] === 'I' ? 'intraday' : 'delivery'}</td><td>${p[4]}</td><td>${fm(p[5])}</td><td>${p[7]}</td><td><button class="btn sm" data-a="cancel-po" data-id="${p[0]}">Cancel</button></td></tr>`);
    const sips = a.s.map((x) => `<tr><td>${esc(x[0])}</td><td>${fm(x[1], 0)} / month</td><td>${fm(x[3], 0)}</td><td>${x[4] ? 'Active' : 'Stopped'}</td></tr>`), ipo = a.ip.map((x) => `<tr><td>${esc(x[0])}</td><td>${x[1]} lot(s)</td><td>${fm(x[3], 0)}</td><td>${esc(x[6])}</td></tr>`);
    return `<h2 style="margin-top:0">Portfolio</h2><div class="grid g4"><div class="card stat"><div class="l">Coins (cash)</div><div class="v">${fm(a.coins)}</div></div><div class="card stat"><div class="l">Invested</div><div class="v">${fm(st.inv)}</div></div><div class="card stat"><div class="l">Current value</div><div class="v">${fm(st.cur)}</div></div><div class="card stat"><div class="l">P&amp;L</div><div class="v ${cl(st.pl)}">${sg(st.pl)}</div></div></div>
      <h2>Holdings</h2>${tbl(['Stock', 'Qty', 'Avg', 'Price', 'Value', 'P&L'], hold, 'No holdings yet. Open a stock and place a Delivery order.')}<h2>Intraday positions</h2>${tbl(['Stock', 'Qty', 'Avg', 'Price', 'Stop-loss', 'P&L', ''], intr, 'No open intraday positions.')}
      <h2>Options</h2>${tbl(['Contract', 'Lots', 'Avg', 'Price', 'P&L', ''], optRows(a), 'No open option positions.')}<h2>Pending limit orders</h2>${tbl(['Stock', 'Side', 'Qty', 'Limit', 'Validity', ''], pend, 'No pending orders.')}
      ${sips.length || ipo.length ? '<h2>From your phone (view only here)</h2>' + (sips.length ? tbl(['SIP fund', 'Amount', 'Invested', 'Status'], sips, '') : '') + (ipo.length ? tbl(['IPO', 'Lots', 'Amount', 'Status'], ipo, '') : '') : ''}`;
  }
  function options() {
    const ix = F.IDX[S.optIx], q = ix.q, a = S.acct; const days = (A.expiryMillis(Date.now()) - Date.now()) / 86400000; let rows = '';
    if (q.live) { const atm = Math.round(q.ltp / ix.step) * ix.step; for (let i = -6; i <= 6; i++) { const k = atm + i * ix.step, ce = A.bs(q.ltp, k, 'CE', days, iv()), pe = A.bs(q.ltp, k, 'PE', days, iv());
      rows += `<tr style="${i === 0 ? 'background:#1a2340' : ''}"><td><button class="btn sm buy" data-a="buy-opt" data-k="${k}" data-t="CE">Buy</button></td><td>${fm(ce.price)}</td><td class="muted">${fm(ce.delta)}</td><td><b>${k}</b></td><td class="muted">${fm(pe.delta)}</td><td>${fm(pe.price)}</td><td><button class="btn sm buy" data-a="buy-opt" data-k="${k}" data-t="PE">Buy</button></td></tr>`; } }
    return `<h2 style="margin-top:0">Options</h2><div>${F.IDX.map((x, i) => `<button class="chip ${i === S.optIx ? 'on' : ''}" data-a="optix" data-v="${i}">${x.name}</button>`).join('')}</div>
      <div class="card"><div class="row"><div><div class="muted small">${ix.name}</div><div class="bold" style="font-size:22px">${q.live ? fm(q.ltp) : '…'}</div></div><div><div class="muted small">Weekly expiry</div><b>${A.expiryLabel(Date.now())}</b> <span class="muted small">(${days.toFixed(1)} days)</span></div><div><div class="muted small">Volatility used</div><b>${fm(iv() * 100, 1)}%</b> <span class="muted small">${F.VIX.live ? 'India VIX' : 'default'}</span></div><div><div class="muted small">Lot size</div><b>${ix.lot}</b></div><div><label style="margin:0">Lots to buy</label><input id="lots" type="number" min="1" step="1" value="1"></div></div></div>
      ${q.live ? `<div class="card scroll-x" style="margin-top:12px"><table><tr><th></th><th>Call price</th><th>Delta</th><th style="text-align:center">Strike</th><th>Delta</th><th>Put price</th><th></th></tr>${rows}</table></div>` : '<div class="card muted" style="margin-top:12px">Waiting for the live index price…</div>'}
      <div class="small muted" style="margin:8px 0">Prices come from the Black-Scholes model using the live index level and India VIX. You can buy calls and puts and exit them; selling (writing) options is not allowed. <a href="#/learn/options">Learn how options work →</a></div>
      <h2>Your option positions</h2>${tbl(['Contract', 'Lots', 'Avg', 'Price', 'P&L', ''], optRows(a), 'No open option positions.')}`;
  }
  const when = (t) => new Date(t).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
  function orders() {
    const a = S.acct, tabs = [['orders', 'Orders'], ['ledger', 'Ledger'], ['notes', 'Notifications']]; let body = '';
    if (S.ord === 'orders') body = tbl(['Time', 'Symbol', 'Side', 'Type', 'Qty', 'Price', 'Charges', 'P&L', 'Status'], a.o.map((o) => `<tr><td>${when(o[0])}</td><td><b>${esc(o[1])}</b></td><td class="${o[2] === 'B' ? 'up' : 'dn'}">${o[2] === 'B' ? 'Buy' : 'Sell'}</td><td>${{ D: 'Delivery', I: 'Intraday', O: 'Option', M: 'SIP' }[o[3]] || o[3]} ${o[13] === 'LIMIT' ? '· limit' : ''}</td><td>${o[4]}</td><td>${fm(o[5])}</td><td>${fm(o[6])}</td><td class="${cl(o[7])}">${o[7] ? sg(o[7]) : ''}</td><td>${esc(o[11] || 'EXECUTED')}</td></tr>`), 'No orders yet.');
    else if (S.ord === 'ledger') body = tbl(['Time', 'Description', 'Debit', 'Credit', ''], a.l.slice().reverse().map((l) => `<tr><td>${when(l[0])}</td><td>${esc(l[1])}</td><td class="dn">${l[2] ? fm(l[2]) : ''}</td><td class="up">${l[3] ? fm(l[3]) : ''}</td><td></td>`), 'No entries.');
    else body = tbl(['Time', 'Notification', ''], a.nt.map((n) => `<tr><td>${when(n[0])}</td><td style="text-align:left"><b>${esc(n[2])}</b><div class="muted small">${esc(n[3])}</div></td><td></td></tr>`), 'No notifications.');
    return `<h2 style="margin-top:0">Orders and history</h2><div>${tabs.map((t) => `<button class="chip ${S.ord === t[0] ? 'on' : ''}" data-a="ordtab" data-v="${t[0]}">${t[1]}</button>`).join('')}</div>${body}`;
  }
  function account() {
    const a = S.acct; return `<h2 style="margin-top:0">Account</h2><div class="card">${kvh('Name', esc(a.n))}${kvh('Username', '@' + esc(a.u))}${kvh('Email', esc(a.em))}${kvh('Client ID', esc(a.cid || '-'))}${kvh('Coins', fm(a.coins))}${a.op ? kvh('Member since', new Date(a.op).toLocaleDateString('en-IN')) : ''}</div>
      <h2>Same account as the phone</h2><div class="card small"><p>This program uses the same login and the same saved data as the phone app. Trades made here show up on the phone and the other way round.</p><p><b>Use one device at a time.</b> The phone app only picks up changes made here when it is opened again or you log in again. If you leave the phone app open on an old screen, its next save can overwrite changes made here.</p><p><b>Only on the phone:</b> IPO applications, SIP set-up and auto-debit, free coin rewards, QR coin transfers, referral claims, BSE orders, changing your password, and deleting your account. They stay safe in your account and are shown here when they exist.</p></div>
      <div style="margin-top:14px" class="row"><button class="btn auto" data-a="logout">Log out</button><button class="btn auto" data-a="quit">Quit TradeQuest</button><span></span></div>`;
  }

  // ---------------------------------------------------------------- router & events
  function render(soft) { if (soft && S.cur) { updateDetail(true); return; } if (soft && typing()) return; S.lastRender = Date.now(); const r = S.route, m = main(); if (!m || !S.acct) return;
    if (r === 'home') m.innerHTML = home(); else if (r === 'portfolio') m.innerHTML = portfolio(); else if (r === 'options') m.innerHTML = options(); else if (r === 'orders') m.innerHTML = orders(); else if (r === 'account') m.innerHTML = account(); }
  function route() {
    if (!S.acct) return; const h = (root.location.hash || '#/home').replace(/^#\/?/, '') || 'home', parts = h.split('/'), r = parts[0]; S.route = r; S.cur = null; S.chart = null;
    doc.querySelectorAll('.nav').forEach((n) => n.classList.toggle('on', n.dataset.r === (r === 'stock' || r === 'index' ? 'home' : r))); const m = main(); m.onclick = null; m.oninput = null;
    if (r === 'stock') return openDetail('stock', parts[1]); if (r === 'index') return openDetail('index', parts[1]); if (r === 'learn') return TQL.mount(m, parts[1] || ''); render();
  }
  const ask = (msg, def) => (root.prompt ? root.prompt(msg, def) : null);
  doc.addEventListener('click', async (e) => {
    const go = e.target.closest('[data-go]'); if (go) { root.location.hash = go.dataset.go; return; }
    const t = e.target.closest('[data-a]'); if (!t) return; const a = t.dataset.a, v = t.dataset.v;
    if (a === 'tab-login' || a === 'tab-signup') return setMode(a.slice(4)); if (a === 'submit') return submit();
    if (a === 'forgot') { e.preventDefault(); const em = $('#em').value; if (!em) { $('#login-err').textContent = 'Type your email first.'; return; } const r = await api('/api/reset', { email: em }); $('#login-err').textContent = r.error || 'Password reset email sent.'; return; }
    if (a === 'logout') { await api('/api/logout', {}); S.acct = null; showLogin(''); return; }
    if (a === 'quit') { try { await api('/api/quit', {}); } catch (e) {} doc.body.innerHTML = '<div style="padding:40px">TradeQuest has stopped. You can close this window.</div>'; return; }
    if (a === 'pat') { if (e.target.closest('.bd')) return; t.classList.toggle('open'); TQL.sketchAll(t); return; }
    if (a === 'tf') { S.tf = v === 'D' ? 'D' : +v; doc.querySelectorAll('#tfs .chip').forEach((c) => c.classList.toggle('on', c.dataset.v === v)); S.cur.chartKey = ''; S.cur.sigAt = 0; updateDetail(true); return; }
    if (a === 'side' || a === 'type' || a === 'kind') { S.tk.qty = $('#tk-qty') && $('#tk-qty').value; S.tk.limit = $('#tk-limit') && $('#tk-limit').value; S.tk.sl = $('#tk-sl') && $('#tk-sl').value; S.tk[a] = v; if (S.tk.type === 'D') S.tk.sl = ''; drawTicket(); return; }
    if (a === 'place') { const r = ticketReq(); const ok = await mutate((acc, c) => B.submit(acc, c, r)); if (ok) { S.tk.qty = ''; } return; }
    if (a === 'star') { const q = S.cur.q.sym; await mutate((acc) => { const had = acc.w.map(B.canon).includes(q); acc.w = had ? acc.w.filter((s) => B.canon(s) !== q) : acc.w.concat([q]); return null; }, { quiet: true }); return; }
    if (a === 'close-int') { const s = t.dataset.s; await mutate((acc, c) => { const d = acc.d[s]; if (!d) return 'No open position'; const px = c.price(s); if (px == null) return 'Waiting for a price'; return B.place(acc, c, s, d[0] > 0 ? 'S' : 'B', 'I', Math.abs(d[0]), px); }); return; }
    if (a === 'sl-int') { const s = t.dataset.s, cur = S.acct.d[s], val = ask('Stop-loss price for ' + s + ' (leave empty or 0 to remove):', cur && cur[3] > 0 ? cur[3] : ''); if (val == null) return; await mutate((acc, c) => B.setStopLoss(acc, c, s, parseFloat(val) || 0)); return; }
    if (a === 'cancel-po') { const id = +t.dataset.id; await mutate((acc, c) => { B.cancelPending(acc, c, id); return null; }); return; }
    if (a === 'optix') { S.optIx = +v; render(); return; } if (a === 'ordtab') { S.ord = v; render(); return; }
    if (a === 'buy-opt') { const lots = parseInt(($('#lots') || {}).value, 10) || 0, k = +t.dataset.k, ty = t.dataset.t, i = S.optIx; await mutate((acc, c) => B.buyOption(acc, c, i, k, ty, lots)); return; }
    if (a === 'exit-opt') { const k = t.dataset.k; await mutate((acc, c) => B.sellOption(acc, c, k)); return; }
  });
  doc.addEventListener('input', (e) => { if (e.target.id && e.target.id.startsWith('tk-')) estimate(); });
  doc.addEventListener('keydown', (e) => { if (e.key === 'Enter' && !$('#login').classList.contains('hidden')) submit(); });
  root.addEventListener('hashchange', route);
  setInterval(() => { try { api('/api/ping'); } catch (e) {} }, 5000);
  root.TQApp = { S, mutate, route, boot: async function () { try { S.cfg = await api('/api/session'); } catch (e) { S.cfg = {}; } if (S.cfg.signedIn) await enter(); else showLogin(''); } };
  if (!root.__TQ_TEST__) root.TQApp.boot();
})(typeof window !== 'undefined' ? window : globalThis);
