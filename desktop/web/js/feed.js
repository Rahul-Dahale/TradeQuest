/* Market data: real NSE prices and candles through the local server (Yahoo Finance), with an optional backup feed. Same approach as Live.kt in the phone app. */
(function (root) {
  const A = root.TQA;
  const STOCKS = [['RELIANCE', 'Reliance Industries', 'Energy'], ['TCS', 'Tata Consultancy Services', 'IT'], ['INFY', 'Infosys', 'IT'], ['HDFCBANK', 'HDFC Bank', 'Bank'], ['ICICIBANK', 'ICICI Bank', 'Bank'], ['SBIN', 'State Bank of India', 'Bank'],
    ['SUNPHARMA', 'Sun Pharmaceutical', 'Pharma'], ['DRREDDY', "Dr. Reddy's Laboratories", 'Pharma'], ['TATASTEEL', 'Tata Steel', 'Metal'], ['HINDALCO', 'Hindalco Industries', 'Metal'], ['MARUTI', 'Maruti Suzuki', 'Auto'],
    ['EICHERMOT', 'Eicher Motors', 'Auto'], ['ITC', 'ITC', 'FMCG'], ['NTPC', 'NTPC', 'Energy'], ...[["ADANIENT", "Adani Enterprises", "Metal"], ["ADANIPORTS", "Adani Ports", "Infra"], ["APOLLOHOSP", "Apollo Hospitals", "Pharma"], ["ASIANPAINT", "Asian Paints", "Consumer"], ["AXISBANK", "Axis Bank", "Bank"], ["BAJAJ-AUTO", "Bajaj Auto", "Auto"], ["BAJFINANCE", "Bajaj Finance", "Finance"], ["BAJAJFINSV", "Bajaj Finserv", "Finance"], ["BEL", "Bharat Electronics", "Infra"], ["BHARTIARTL", "Bharti Airtel", "Telecom"], ["CIPLA", "Cipla", "Pharma"], ["COALINDIA", "Coal India", "Energy"], ["GRASIM", "Grasim Industries", "Infra"], ["HCLTECH", "HCL Technologies", "IT"], ["HDFCLIFE", "HDFC Life", "Finance"], ["HEROMOTOCO", "Hero MotoCorp", "Auto"], ["HINDUNILVR", "Hindustan Unilever", "FMCG"], ["INDUSINDBK", "IndusInd Bank", "Bank"], ["JIOFIN", "Jio Financial", "Finance"], ["JSWSTEEL", "JSW Steel", "Metal"], ["KOTAKBANK", "Kotak Mahindra Bank", "Bank"], ["LT", "Larsen & Toubro", "Infra"], ["M&M", "Mahindra & Mahindra", "Auto"], ["NESTLEIND", "Nestle India", "FMCG"], ["ONGC", "ONGC", "Energy"], ["POWERGRID", "Power Grid", "Energy"], ["SBILIFE", "SBI Life", "Finance"], ["SHRIRAMFIN", "Shriram Finance", "Finance"], ["TATACONSUM", "Tata Consumer", "FMCG"], ["TECHM", "Tech Mahindra", "IT"], ["TITAN", "Titan", "Consumer"], ["TRENT", "Trent", "Consumer"], ["ULTRACEMCO", "UltraTech Cement", "Infra"], ["WIPRO", "Wipro", "IT"]]].map((s) => ({ sym: s[0], name: s[1], sector: s[2], y: s[0] + '.NS' }));
  const INDICES = [{ name: 'Nifty 50', y: '^NSEI', step: 50, lot: 25 }, { name: 'Sensex', y: '^BSESN', step: 100, lot: 10 }, { name: 'Nifty Bank', y: '^NSEBANK', step: 100, lot: 15 }, { name: 'Nifty IT', y: '^CNXIT', step: 100, lot: 25 }, { name: 'Nifty Auto', y: '^CNXAUTO', step: 100, lot: 25 }, { name: 'Nifty Pharma', y: '^CNXPHARMA', step: 100, lot: 25 }, { name: 'Nifty FMCG', y: '^CNXFMCG', step: 100, lot: 25 }, { name: 'Nifty Metal', y: '^CNXMETAL', step: 100, lot: 25 }, { name: 'Nifty Energy', y: '^CNXENERGY', step: 100, lot: 25 }, { name: 'Nifty Financial Services', y: 'NIFTY_FIN_SERVICE.NS', step: 100, lot: 25 }];
  const mk = (o) => Object.assign({ ltp: 0, prev: 0, open: 0, high: 0, low: 0, vol: 0, c1: [], daily: [], live: false, asOf: 0 }, o);
  const Q = {}; STOCKS.forEach((s) => (Q[s.sym] = mk(s)));
  const IDX = INDICES.map((i) => Object.assign({}, i, { q: mk({ sym: i.name, name: i.name, y: i.y }) }));
  const VIX = mk({ sym: 'INDIAVIX', name: 'India VIX', y: '^INDIAVIX' });
  const F = { Q, IDX, VIX, STOCKS, status: 'Connecting to market…', connected: false, cfg: {}, onUpdate: () => {} };
  const enc = encodeURIComponent;

  async function api(path, body) {
    const r = await fetch(path, { method: body === undefined ? 'GET' : 'POST', headers: { 'X-TQ-Token': root.TQ_TOKEN, 'Content-Type': 'application/json' }, body: body === undefined ? undefined : JSON.stringify(body) });
    return r.json();
  }
  function parse(d) {
    try {
      const r = d.chart.result[0], m = r.meta, ts = r.timestamp || [], q = r.indicators.quote[0], out = [];
      for (let i = 0; i < ts.length; i++) { const o = q.open[i], h = q.high[i], l = q.low[i], c = q.close[i]; if (o == null || h == null || l == null || c == null) continue; out.push({ o, h, l, c, v: (q.volume && q.volume[i]) || 0, t: ts[i] * 1000 }); }
      const price = m.regularMarketPrice != null ? m.regularMarketPrice : out.length ? out[out.length - 1].c : 0; if (!(price > 0)) return null;
      return { candles: out, price, prev: m.chartPreviousClose || m.previousClose || 0, high: m.regularMarketDayHigh || price, low: m.regularMarketDayLow || price, vol: m.regularMarketVolume || 0 };
    } catch (e) { return null; }
  }
  const chart = async (y, range, interval) => { try { const d = await api(`/api/chart?s=${enc(y)}&range=${range}&interval=${interval}`); return d.error ? null : parse(d); } catch (e) { return null; } };
  const older = {}, dailyAt = {};
  async function refresh(q) {
    const y = q.y, first = !older[y]; let hist = null;
    if (first) { hist = await chart(y, '5d', '1m'); if (hist) older[y] = hist.candles; }
    const today = (await chart(y, '1d', '1m')) || hist; if (!today) return false;
    const now = Date.now(); let daily = null;
    if (now - (dailyAt[y] || 0) > 20 * 60000) { const d = await chart(y, '2y', '1d'); if (d && d.candles.length > 30) { daily = d.candles; dailyAt[y] = now; } }
    const cut = today.candles.length ? today.candles[0].t : Infinity, merged = (older[y] || []).filter((c) => c.t < cut).concat(today.candles).slice(-600);
    if (merged.length >= 5) q.c1 = merged; q.ltp = today.price; if (today.prev > 0) q.prev = today.prev; q.open = today.candles.length ? today.candles[0].o : today.price;
    q.high = Math.max(today.high, today.price); q.low = Math.min(today.low, today.price); if (today.vol > 0) q.vol = today.vol; if (daily) q.daily = daily; q.live = true; q.asOf = now; return true;
  }
  let backupNext = 0;
  async function backup(stocks) {
    const batch = []; for (let i = 0; i < Math.min(8, stocks.length); i++) batch.push(stocks[(backupNext + i) % stocks.length]); backupNext = (backupNext + 8) % stocks.length;
    let root_; try { root_ = await api('/api/backup?s=' + enc(batch.map((q) => q.sym).join(','))); } catch (e) { return 0; } if (!root_ || root_.error) return 0; let n = 0;
    for (const q of batch) { const o = batch.length === 1 ? root_ : root_[q.sym]; if (!o || o.status === 'error') continue; const px = parseFloat(o.close); if (!(px > 0)) continue;
      q.ltp = px; const pv = parseFloat(o.previous_close); if (pv > 0) q.prev = pv; const hi = parseFloat(o.high), lo = parseFloat(o.low); if (hi > 0) q.high = Math.max(hi, px); if (lo > 0) q.low = Math.min(lo, px); q.live = true; q.asOf = Date.now(); n++; }
    return n;
  }
  F.start = function (cb) {
    F.onUpdate = cb || (() => {}); const all = STOCKS.map((s) => Q[s.sym]).concat(IDX.map((i) => i.q), [VIX]); let cycle = 0, stopped = false; F.stop = () => (stopped = true);
    async function pool() { let good = 0, idx = 0; const worker = async () => { while (idx < all.length) { const q = all[idx++]; try { if (await refresh(q)) good++; } catch (e) {} } }; await Promise.all([worker(), worker(), worker(), worker()]); return good; }
    (async function loop() {
      while (!stopped) {
        const good = await pool(); let bk = 0; if (good === 0 && F.cfg.backup) bk = await backup(STOCKS.map((s) => Q[s.sym])); const open = A.isOpen(Date.now());
        F.connected = good > 0 || bk > 0;
        F.status = bk > 0 ? (open ? 'LIVE · backup feed (slower refresh)' : 'Market closed · last prices (backup feed)') : good === 0 && !STOCKS.some((s) => Q[s.sym].live) ? 'Offline · no prices yet' : good === 0 ? 'Reconnecting… showing last prices' : open ? 'LIVE · NSE (about 15 min delayed)' : 'Market closed · last session prices';
        F.onUpdate(); cycle++; await new Promise((r) => setTimeout(r, bk > 0 ? 60000 : open || good === 0 ? 15000 : 60000));
      }
    })();
  };
  /** time-bucket aggregation of 1-minute candles into 5m / 15m bars */
  F.bars = function (q, tf) { if (tf < 0) return q.daily.slice(tf * 22); if (tf === 'D') return q.daily; if (tf === 1) return q.c1; const ms = tf * 60000, out = []; let cur = null, key = -1;
    for (const c of q.c1) { const k = Math.floor(c.t / ms); if (k !== key) { if (cur) out.push(cur); cur = { o: c.o, h: c.h, l: c.l, c: c.c, v: c.v, t: k * ms }; key = k; } else { cur.h = Math.max(cur.h, c.h); cur.l = Math.min(cur.l, c.l); cur.c = c.c; cur.v += c.v; } } if (cur) out.push(cur); return out; };
  root.TQF = F;
})(typeof window !== 'undefined' ? window : globalThis);
