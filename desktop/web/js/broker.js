/* Paper-trading engine. A line-by-line port of Broker.kt that works directly on the account JSON the phone app stores in Firestore (users/{uid}.data),
   so both apps share one account. Parts it does not touch (IPO, SIP, rewards, notes it did not write, flags...) are left exactly as they were. */
(function (root, factory) { if (typeof module === 'object' && module.exports) module.exports = factory(); else root.TQB = factory(); })(this, function () {
  const LEV = 5, START = 1000000;
  const LEGACY = { RLNT: 'RELIANCE', TCSY: 'TCS', INWY: 'INFY', HFBK: 'HDFCBANK', NBKL: 'ICICIBANK', ICFB: 'SBIN', SNPH: 'SUNPHARMA', CRLP: 'DRREDDY', BHST: 'TATASTEEL', ADRP: 'HINDALCO', MRVA: 'MARUTI', VELO: 'EICHERMOT', ZSTF: 'ITC', GRNP: 'NTPC' };
  const canon = (s) => LEGACY[s] || s;
  const money = (d, dp = 2) => Number(d).toLocaleString('en-US', { minimumFractionDigits: dp, maximumFractionDigits: dp });
  const sign = (x) => (x > 0 ? 1 : x < 0 ? -1 : 0);

  function normalize(A) { // make sure every list/map the engine uses exists (old accounts may lack some)
    for (const k of ['h', 'd', 'op2', 'cl', 'f']) if (!A[k] || typeof A[k] !== 'object' || Array.isArray(A[k])) A[k] = {};
    for (const k of ['s', 'nt', 'po', 'ip', 'w', 'l', 'o']) if (!Array.isArray(A[k])) A[k] = [];
    if (typeof A.ld !== 'number') A.ld = 0; return A;
  }
  function charges(v, side, type) {
    const i = type !== 'D', brk = i ? Math.min(v * 0.0003, 20) : Math.max(Math.min(v * 0.001, 20), 0.1), stt = i ? (side === 'S' ? v * 0.00025 : 0) : v * 0.001, ex = v * 0.0000345;
    const gst = 0.18 * (brk + ex), stamp = side === 'B' ? v * (i ? 0.00003 : 0.00015) : 0; return { brk, stt, ex, gst, stamp, total: brk + stt + ex + gst + stamp };
  }
  const led = (A, ctx, d, dr = 0, cr = 0) => A.l.push([ctx.now(), d, dr, cr]);
  function notify(A, ctx, type, title, body) { A.nt.unshift([ctx.now(), type, title, body, false]); while (A.nt.length > 100) A.nt.pop(); }
  function record(A, ctx, s, side, type, qty, p, f, pnl, exch = 'NSE', kind = 'MARKET', validity = 'DAY') { A.o.unshift([ctx.now(), s, side, type, qty, p, f.total, pnl, f.brk, f.stt + f.stamp, f.ex + f.gst, 'EXECUTED', exch, kind, validity]); }
  function logOrder(A, ctx, s, side, type, qty, price, status, exch, kind, validity) { A.o.unshift([ctx.now(), s, side, type, qty, price, 0, 0, 0, 0, 0, status, exch, kind, validity]); }

  function place(A, ctx, s, side, type, qty, px, o = {}) {
    const exch = o.exch || 'NSE', sl = o.sl || 0, kind = o.kind || 'MARKET', validity = o.validity || 'DAY', note = o.note !== false;
    const p = px, v = p * qty, f = charges(v, side, type), c = f.total; if (!(qty > 0) || !Number.isInteger(qty)) return 'Enter a whole quantity'; let pnl = 0;
    if (type === 'D') {
      if (side === 'B') {
        if (A.coins < v + c) return 'Not enough coins. Add coins from Funds & Store';
        A.coins -= v + c; led(A, ctx, `Buy ${s} × ${qty}`, v + c); const x = A.h[s]; A.h[s] = x ? [x[0] + qty, (x[1] * x[0] + v) / (x[0] + qty), 0, 0] : [qty, p, 0, 0];
      } else {
        const x = A.h[s]; if (!x || x[0] < qty) return "You don't hold that many shares";
        A.coins += v - c; led(A, ctx, `Sell ${s} × ${qty}`, 0, v - c); pnl = (p - x[1]) * qty - c; if (x[0] === qty) delete A.h[s]; else A.h[s] = [x[0] - qty, x[1], 0, 0];
      }
    } else {
      const d = A.d[s] || [0, 0, 0, 0], k = side === 'B' ? 1 : -1;
      if (d[0] === 0 || sign(d[0]) === k) {
        const m = v / LEV; if (A.coins < m + c) return 'Not enough coins for margin. Add coins from Funds & Store';
        A.coins -= m + c; led(A, ctx, `Intraday margin ${s}`, m + c); A.d[s] = [d[0] + k * qty, (d[1] * Math.abs(d[0]) + v) / (Math.abs(d[0]) + qty), d[2] + m, sl > 0 ? sl : d[3] || 0];
      } else {
        if (qty > Math.abs(d[0])) return `Close your ${Math.abs(d[0])} open shares first`;
        const rel = (d[2] * qty) / Math.abs(d[0]); pnl = (p - d[1]) * qty * sign(d[0]) - c; A.coins = Math.max(0, A.coins + rel + pnl); led(A, ctx, `Intraday close ${s}`, 0, rel + pnl);
        const left = d[0] + k * qty; if (left === 0) delete A.d[s]; else A.d[s] = [left, d[1], d[2] - rel, d[3] || 0];
      }
    }
    record(A, ctx, s, side, type, qty, p, f, pnl, exch, kind, validity);
    if (note) notify(A, ctx, side === 'B' ? 'buy' : 'sell', (side === 'B' ? 'Bought ' : 'Sold ') + `${qty} × ${s}`, `At ${money(p)} on ${exch} · ${type === 'I' ? 'Intraday' : 'Delivery'} · charges ${money(c)}` + (sl > 0 ? ` · stop-loss ${money(sl)}` : '') + (pnl !== 0 ? ` · P&L ${money(pnl)}` : ''));
    return null;
  }
  /** r = {sym, side:'B'|'S', type:'D'|'I', qty, kind:'MARKET'|'LIMIT', limit, validity:'DAY'|'IOC', sl} */
  function submit(A, ctx, r) {
    const s = r.sym, px = ctx.price(s), sd = r.side === 'B' ? 'Buy' : 'Sell', sl = r.sl || 0, validity = r.validity || 'DAY';
    if (px == null) return 'Waiting for a price for ' + s;
    if (!(r.qty > 0) || !Number.isInteger(r.qty)) return 'Enter a whole quantity';
    if (sl > 0) { if (r.type !== 'I') return 'Stop-loss works with Intraday orders'; if (r.side === 'B' && sl >= px) return `For a buy, the stop-loss must be below the current price (${money(px)})`; if (r.side === 'S' && sl <= px) return `For a short sell, the stop-loss must be above the current price (${money(px)})`; }
    if (r.side === 'S' && r.type === 'D') { const h = A.h[s]; if (!h || h[0] < r.qty) return `You hold ${h ? h[0] : 0} shares of ${s}`; }
    if (r.kind === 'MARKET') return place(A, ctx, s, r.side, r.type, r.qty, px, { sl, kind: 'MARKET', validity });
    if (!(r.limit > 0)) return 'Enter a limit price';
    const marketable = r.side === 'B' ? r.limit >= px : r.limit <= px;
    if (marketable) return place(A, ctx, s, r.side, r.type, r.qty, px, { sl, kind: 'LIMIT', validity });
    if (validity === 'IOC') { logOrder(A, ctx, s, r.side, r.type, r.qty, r.limit, 'CANCELLED', 'NSE', 'LIMIT', 'IOC'); notify(A, ctx, 'limit', 'Order cancelled', `IOC ${sd} ${r.qty} × ${s} at ${money(r.limit)} could not be filled immediately`); return null; }
    const need = r.side === 'B' ? (r.limit * r.qty) / (r.type === 'I' ? LEV : 1) : 0; if (A.coins < need) return 'Not enough coins for this limit order';
    const now = ctx.now(); A.po.push([now, s, r.side, r.type, r.qty, r.limit, now, validity, 'NSE', 0, sl]);
    notify(A, ctx, 'limit', 'Limit order placed', `${sd} ${r.qty} × ${s} on NSE when price ${r.side === 'B' ? 'falls to' : 'rises to'} ${money(r.limit)}`); return null;
  }
  function cancelPending(A, ctx, id) {
    const i = A.po.findIndex((p) => p[0] === id); if (i < 0) return; const p = A.po.splice(i, 1)[0];
    logOrder(A, ctx, p[1], p[2], p[3], p[4], p[5], 'CANCELLED', p[8], 'LIMIT', p[7]); notify(A, ctx, 'limit', 'Limit order cancelled', `${p[2] === 'B' ? 'Buy' : 'Sell'} ${p[4]} × ${p[1]} at ${money(p[5])}`);
  }
  function setStopLoss(A, ctx, sym, v) {
    const pos = A.d[sym]; if (!pos) return 'No open position'; const px = ctx.price(sym); if (px == null) return 'Waiting for a price';
    if (v > 0) { if (pos[0] > 0 && v >= px) return `Stop-loss must be below the current price (${money(px)})`; if (pos[0] < 0 && v <= px) return `Stop-loss must be above the current price (${money(px)})`; }
    A.d[sym] = [pos[0], pos[1], pos[2], v];
    notify(A, ctx, 'limit', v > 0 ? `Stop-loss set: ${sym}` : `Stop-loss removed: ${sym}`, v > 0 ? `Your position will close automatically if the price reaches ${money(v)}` : 'This position no longer has a stop-loss'); return null;
  }
  function squareOffAll(A, ctx) { let all = true; for (const s of Object.keys(A.d)) { const d = A.d[s], px = ctx.price(s); if (px == null) { all = false; continue; } place(A, ctx, s, d[0] > 0 ? 'S' : 'B', 'I', Math.abs(d[0]), px); } return all; }
  const dayCode = (ms) => { const d = new Date(ms), start = new Date(d.getFullYear(), 0, 0); return d.getFullYear() * 1000 + Math.floor((d - start) / 86400000); };

  /** Runs every couple of seconds: limit orders, stop-loss, end-of-day square-off. Returns true when the account changed. (SIP and IPO stay with the phone app.) */
  function process(A, ctx) {
    let changed = false; const now = ctx.now();
    for (const p of A.po.slice()) {
      const px = ctx.price(p[1]); if (px == null) continue; const hit = p[2] === 'B' ? px <= p[5] : px >= p[5]; if (!hit) continue;
      A.po.splice(A.po.indexOf(p), 1); changed = true;
      const e = place(A, ctx, p[1], p[2], p[3], p[4], px, { sl: p[10] || 0, kind: 'LIMIT', validity: p[7], note: false });
      if (e == null) notify(A, ctx, 'limit', 'Limit order executed', `${p[2] === 'B' ? 'Bought' : 'Sold'} ${p[4]} × ${p[1]} at ${money(px)} on NSE (limit ${money(p[5])})`);
      else { logOrder(A, ctx, p[1], p[2], p[3], p[4], p[5], 'REJECTED', p[8], 'LIMIT', p[7]); notify(A, ctx, 'limit', 'Limit order rejected', `${p[1]}: ${e}`); }
    }
    for (const s of Object.keys(A.d)) {
      const pos = A.d[s]; if (!(pos[3] > 0) || pos[0] === 0) continue; const px = ctx.price(s); if (px == null) continue;
      if (!(pos[0] > 0 ? px <= pos[3] : px >= pos[3])) continue; changed = true;
      place(A, ctx, s, pos[0] > 0 ? 'S' : 'B', 'I', Math.abs(pos[0]), px, { kind: 'SL', note: false });
      notify(A, ctx, 'sell', `Stop-loss triggered: ${s}`, `Position closed at ${money(px)} (stop-loss ${money(pos[3])})`);
    }
    const today = dayCode(now); if (!A.ld) { A.ld = today; changed = true; }
    if (today !== A.ld) {
      if (Object.keys(A.d).length) { if (!squareOffAll(A, ctx)) return changed; notify(A, ctx, 'system', 'Intraday positions squared off', 'Open intraday positions were closed at the end of the day.'); }
      const day = A.po.filter((p) => p[7] === 'DAY'); A.po = A.po.filter((p) => p[7] !== 'DAY');
      day.forEach((p) => logOrder(A, ctx, p[1], p[2], p[3], p[4], p[5], 'EXPIRED', p[8], 'LIMIT', p[7])); if (day.length) notify(A, ctx, 'limit', 'Day orders expired', `${day.length} pending order(s) expired at the end of the day.`);
      A.ld = today; changed = true;
    }
    return changed;
  }

  // ---- options (buy and sell-to-close, like the phone app) ----
  function buyOption(A, ctx, i, k, t, n) {
    const name = ctx.iname(i), lot = ctx.lot(i), pr = ctx.prem(i, k, t); if (pr == null) return 'Waiting for the index price';
    const v = pr * lot * n, f = charges(v, 'B', 'O'); if (!(n > 0) || !Number.isInteger(n)) return 'Enter number of lots'; if (A.coins < v + f.total) return 'Not enough coins. Add coins from Funds & Store';
    const key = `${name} ${k} ${t}`; A.coins -= v + f.total; led(A, ctx, `Buy ${key}`, v + f.total); const x = A.op2[key];
    A.op2[key] = x ? [i, k, t, x[3] + n, (x[4] * x[3] + pr * n) / (x[3] + n), lot] : [i, k, t, n, pr, lot];
    record(A, ctx, key, 'B', 'O', n * lot, pr, f, 0); notify(A, ctx, 'buy', `Bought ${key}`, `${n} lot(s) at ${money(pr)} · cost ${money(v)} + charges ${money(f.total)}`); return null;
  }
  function sellOption(A, ctx, key) {
    const x = A.op2[key]; if (!x) return 'Position not found'; const pr = ctx.prem(x[0], x[1], x[2]); if (pr == null) return 'Waiting for the index price';
    const v = pr * x[5] * x[3], f = charges(v, 'S', 'O'), pnl = (pr - x[4]) * x[5] * x[3] - f.total;
    A.coins += v - f.total; led(A, ctx, `Sell ${key}`, 0, v - f.total); delete A.op2[key]; record(A, ctx, key, 'S', 'O', x[3] * x[5], pr, f, pnl); notify(A, ctx, 'sell', `Sold ${key}`, `${x[3]} lot(s) at ${money(pr)} · P&L ${money(pnl)}`); return null;
  }

  function stats(A, ctx) {
    let inv = 0, cur = 0, day = 0;
    for (const [k, x] of Object.entries(A.h)) { const px = ctx.price(k), pv = ctx.prev(k); inv += x[0] * x[1]; cur += x[0] * (px == null ? x[1] : px); day += px == null || pv == null ? 0 : x[0] * (px - pv); }
    for (const [k, x] of Object.entries(A.d)) { const px = ctx.price(k), u = px == null ? 0 : (px - x[1]) * x[0]; inv += x[2]; cur += x[2] + u; day += u; }
    for (const x of Object.values(A.op2)) { const i = x[4] * x[5] * x[3], pr = ctx.prem(x[0], x[1], x[2]), c = (pr == null ? x[4] : pr) * x[5] * x[3]; inv += i; cur += c; day += c - i; }
    return { inv, cur, day, pl: cur - inv };
  }
  /** Coin changes typed by the owner in the Firebase console (adminAdjust / adminSetCoins). */
  function applyAdmin(A, ctx, set, add) {
    if (set != null) { const d = set - A.coins; A.coins = Math.max(0, set); led(A, ctx, 'Coins updated by admin', d < 0 ? -d : 0, d > 0 ? d : 0); }
    if (add) { A.coins = Math.max(0, A.coins + add); led(A, ctx, add > 0 ? 'Coins added by admin' : 'Coins deducted by admin', add < 0 ? -add : 0, add > 0 ? add : 0); }
    notify(A, ctx, 'system', 'Coins updated', `Your coin balance was updated by the admin. New balance ${money(A.coins, 0)}`);
  }
  function serialize(A) { const c = Object.assign({}, A); c.l = A.l.slice(-300); c.o = A.o.slice(0, 300); c.nt = A.nt.slice(0, 100); return JSON.stringify(c); }
  return { LEV, START, LEGACY, canon, money, normalize, charges, place, submit, cancelPending, setStopLoss, squareOffAll, process, buyOption, sellOption, stats, applyAdmin, serialize, dayCode };
});
