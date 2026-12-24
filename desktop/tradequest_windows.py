#!/usr/bin/env python3
"""
TradeQuest for Windows: a small local program (Python standard library only).
It opens the TradeQuest desktop window, signs in to the SAME Firebase project as the phone app and keeps the same account data.
Nothing is sent anywhere except to Google (login and your account data) and Yahoo Finance (prices).
"""
import http.server, json, os, random, secrets, socketserver, subprocess, sys, threading, time, urllib.error, urllib.parse, urllib.request, webbrowser

if sys.stdout is None: sys.stdout = open(os.devnull, 'w')      # windowed .exe has no console
if sys.stderr is None: sys.stderr = open(os.devnull, 'w')
FROZEN = getattr(sys, 'frozen', False)
BASE_DIR = getattr(sys, '_MEIPASS', os.path.dirname(os.path.abspath(__file__)))
EXE_DIR = os.path.dirname(sys.executable) if FROZEN else os.path.dirname(os.path.abspath(__file__))
DATA_DIR = os.path.join(os.environ.get('APPDATA') or os.path.expanduser('~'), 'TradeQuest')
WEB = os.path.join(BASE_DIR, 'web')
AUTH = os.environ.get('TQ_AUTH_BASE', 'https://identitytoolkit.googleapis.com')
STS = os.environ.get('TQ_STS_BASE', 'https://securetoken.googleapis.com')
FS = os.environ.get('TQ_FS_BASE', 'https://firestore.googleapis.com')
YAHOO = os.environ.get('TQ_YAHOO_BASE', 'https://query1.finance.yahoo.com')
UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36'
START_COINS = 1_000_000.0; REFERRAL_BONUS = 5000
TOKEN = secrets.token_hex(16)
LAST_PING = [0.0]
os.makedirs(DATA_DIR, exist_ok=True)

# ----------------------------------------------------------------------------- config
def load_config():
    cfg = {'api_key': os.environ.get('TQ_API_KEY', ''), 'project': os.environ.get('TQ_PROJECT', ''), 'backup': os.environ.get('BACKUP_FEED_KEY', '')}
    if not (cfg['api_key'] and cfg['project']):
        for p in (os.path.join(EXE_DIR, 'google-services.json'), os.path.join(DATA_DIR, 'google-services.json'), os.path.join(EXE_DIR, '..', 'app', 'google-services.json')):
            if os.path.exists(p):
                try:
                    j = json.load(open(p, encoding='utf-8')); cfg['project'] = j['project_info']['project_id']; cfg['api_key'] = j['client'][0]['api_key'][0]['current_key']; break
                except Exception: pass
    for p in (os.path.join(EXE_DIR, 'settings.json'), os.path.join(DATA_DIR, 'settings.json')):
        if os.path.exists(p):
            try: cfg['backup'] = cfg['backup'] or json.load(open(p, encoding='utf-8')).get('backup_feed_key', '')
            except Exception: pass
    return cfg
CFG = load_config()

# ----------------------------------------------------------------------------- http helpers
def call(method, url, body=None, headers=None, timeout=25):
    data = None if body is None else json.dumps(body).encode()
    h = {'User-Agent': UA, 'Accept': 'application/json'}; h.update(headers or {})
    if data is not None: h['Content-Type'] = 'application/json'
    try:
        with urllib.request.urlopen(urllib.request.Request(url, data=data, method=method, headers=h), timeout=timeout) as r:
            txt = r.read().decode() or '{}'; return r.status, json.loads(txt)
    except urllib.error.HTTPError as e:
        try: return e.code, json.loads(e.read().decode() or '{}')
        except Exception: return e.code, {}
    except Exception as e:
        return 0, {'error': {'message': str(e)}}

AUTH_MSG = {'EMAIL_EXISTS': 'An account with this email already exists.', 'WEAK_PASSWORD': 'Password must be at least 6 characters.',
            'EMAIL_NOT_FOUND': 'Wrong email or password.', 'INVALID_PASSWORD': 'Wrong email or password.', 'INVALID_LOGIN_CREDENTIALS': 'Wrong email or password.',
            'INVALID_EMAIL': 'Enter a valid email address.', 'USER_DISABLED': 'This account has been disabled.', 'TOO_MANY_ATTEMPTS_TRY_LATER': 'Too many attempts. Try again later.',
            'MISSING_PASSWORD': 'Enter your password.'}
def auth_error(st, d):
    if st == 0: return 'No internet. Please try again.'
    m = str(((d or {}).get('error') or {}).get('message', ''))
    for k, v in AUTH_MSG.items():
        if m.startswith(k): return v
    return m or 'Something went wrong.'

# ----------------------------------------------------------------------------- Firebase session
class Session:
    def __init__(self): self.lock = threading.Lock(); self.clear()
    def clear(self): self.id_token = ''; self.refresh = ''; self.uid = ''; self.email = ''; self.exp = 0
    def set(self, d):
        self.id_token = d.get('idToken') or d.get('id_token', ''); self.refresh = d.get('refreshToken') or d.get('refresh_token', self.refresh)
        self.uid = d.get('localId') or d.get('user_id', self.uid); self.email = d.get('email', self.email) or self.email
        self.exp = time.time() + int(d.get('expiresIn') or d.get('expires_in') or 3600)
    def token(self):
        with self.lock:
            if self.refresh and time.time() > self.exp - 90:
                st, d = self._refresh()
                if st == 200: self.set(d)
                else: self.clear(); return ''
            return self.id_token
    def _refresh(self):
        data = urllib.parse.urlencode({'grant_type': 'refresh_token', 'refresh_token': self.refresh}).encode()
        try:
            with urllib.request.urlopen(urllib.request.Request(f"{STS}/v1/token?key={CFG['api_key']}", data=data, headers={'Content-Type': 'application/x-www-form-urlencoded', 'User-Agent': UA}), timeout=25) as r:
                return r.status, json.loads(r.read().decode())
        except urllib.error.HTTPError as e: return e.code, {}
        except Exception as e: return 0, {'error': {'message': str(e)}}
S = Session()
SESSION_FILE = os.path.join(DATA_DIR, 'session.json')

def doc_url(path): return f"{FS}/v1/projects/{CFG['project']}/databases/(default)/documents/{path}"
def fval(v):
    if isinstance(v, bool): return {'booleanValue': v}
    if isinstance(v, int): return {'integerValue': str(v)}
    if isinstance(v, float): return {'doubleValue': v}
    return {'stringValue': str(v)}
def fget(f, k, default=None):
    v = (f or {}).get(k)
    if not v: return default
    if 'stringValue' in v: return v['stringValue']
    if 'doubleValue' in v: return float(v['doubleValue'])
    if 'integerValue' in v: return int(v['integerValue'])
    if 'booleanValue' in v: return v['booleanValue']
    return default
def fs(method, path, fields=None, mask=None, precond=None, exists=None):
    q = []
    for m in (mask or []): q.append(('updateMask.fieldPaths', m))
    if precond: q.append(('currentDocument.updateTime', precond))
    if exists is not None: q.append(('currentDocument.exists', 'true' if exists else 'false'))
    url = doc_url(path) + ('?' + urllib.parse.urlencode(q) if q else '')
    return call(method, url, None if fields is None else {'fields': {k: fval(v) for k, v in fields.items()}}, {'Authorization': 'Bearer ' + S.token()})
def conflict(st, d):
    s = str(((d or {}).get('error') or {}).get('status', ''))
    return st in (409, 400, 412) and s in ('FAILED_PRECONDITION', 'ABORTED', 'ALREADY_EXISTS')

def save_session(remember):
    try:
        if remember and S.refresh: json.dump({'refresh': S.refresh, 'email': S.email}, open(SESSION_FILE, 'w'))
        elif os.path.exists(SESSION_FILE): os.remove(SESSION_FILE)
    except Exception: pass

def new_account_json(username, name, email, ref):
    now = int(time.time() * 1000); coins = START_COINS + (REFERRAL_BONUS if ref else 0)
    led = [[now, 'Welcome bonus', 0.0, START_COINS]] + ([[now, f'Referral bonus ({ref})', 0.0, float(REFERRAL_BONUS)]] if ref else [])
    return json.dumps({'coins': coins, 'u': username, 'n': name, 'r': ref, 'em': email, 'bank': '', 'acc': '', 'cid': 'TQ%d' % random.randint(100000, 999999), 'dp': 'IN30%d' % random.randint(10000000, 99999999), 'op': now,
                       'h': {}, 'd': {}, 'op2': {}, 's': [], 'nt': [], 'po': [], 'ip': [], 'cl': {}, 'w': ['RELIANCE', 'TCS', 'HDFCBANK'], 'l': led, 'f': {}, 'o': [], 'ld': 0}, separators=(',', ':')), coins

# ----------------------------------------------------------------------------- API actions
def api_login(b):
    if not CFG['api_key']: return {'error': 'google-services.json not found. See README.'}
    st, d = call('POST', f"{AUTH}/v1/accounts:signInWithPassword?key={CFG['api_key']}", {'email': (b.get('email') or '').strip(), 'password': b.get('password') or '', 'returnSecureToken': True})
    if st != 200: return {'error': auth_error(st, d)}
    S.set(d); S.email = d.get('email', b.get('email', '')); save_session(bool(b.get('remember')))
    return {'ok': True, 'uid': S.uid, 'email': S.email}

def api_signup(b):
    name = (b.get('name') or '').strip(); u = (b.get('username') or '').strip().lower(); email = (b.get('email') or '').strip(); pw = b.get('password') or ''; ref = (b.get('ref') or '').strip().lower()
    if len(name) < 2: return {'error': 'Enter your name'}
    if not (3 <= len(u) <= 15) or not all(c.isalnum() or c == '_' for c in u): return {'error': 'Username must be 3-15 letters, numbers or _'}
    if len(pw) < 6: return {'error': 'Password must be at least 6 characters'}
    st, d = call('POST', f"{AUTH}/v1/accounts:signUp?key={CFG['api_key']}", {'email': email, 'password': pw, 'returnSecureToken': True})
    if st != 200: return {'error': auth_error(st, d)}
    S.set(d); S.email = email; uid = S.uid
    ref_uid = None
    if ref and ref != u:
        st, d = fs('GET', 'usernames/' + urllib.parse.quote(ref))
        if st == 200: ref_uid = fget(d.get('fields'), 'uid')
    bonus = bool(ref_uid) and ref_uid != uid
    st, d = fs('PATCH', 'usernames/' + urllib.parse.quote(u), {'uid': uid, 'name': name}, ['uid', 'name'], exists=False)
    if st != 200:
        call('POST', f"{AUTH}/v1/accounts:delete?key={CFG['api_key']}", {'idToken': S.id_token}); S.clear()
        return {'error': 'That username is taken. Try another.'}
    js, coins = new_account_json(u, name, email, ref if bonus else '')
    st, d = fs('PATCH', 'users/' + uid, {'coins': float(coins), 'name': name, 'username': u, 'email': email, 'data': js, 'updated': int(time.time() * 1000)}, ['coins', 'name', 'username', 'email', 'data', 'updated'])
    if st != 200: return {'error': 'Could not save your new account. Please try again.'}
    if bonus: fs('PATCH', 'referrals/' + uid, {'referrer': ref_uid, 'newUid': uid, 'name': name, 'claimed': False, 'ts': int(time.time() * 1000)}, ['referrer', 'newUid', 'name', 'claimed', 'ts'])
    save_session(bool(b.get('remember')))
    return {'ok': True, 'uid': uid, 'email': email}

def api_reset(b):
    st, d = call('POST', f"{AUTH}/v1/accounts:sendOobCode?key={CFG['api_key']}", {'requestType': 'PASSWORD_RESET', 'email': (b.get('email') or '').strip()})
    return {'ok': True} if st == 200 else {'error': auth_error(st, d)}

def _api_session(_):
    if S.uid and S.token(): return {'signedIn': True, 'email': S.email, 'configured': bool(CFG['api_key'])}
    if os.path.exists(SESSION_FILE) and CFG['api_key']:
        try: j = json.load(open(SESSION_FILE)); S.refresh = j['refresh']; S.email = j.get('email', ''); S.exp = 0
        except Exception: return {'signedIn': False, 'configured': bool(CFG['api_key'])}
        st, d = S._refresh()
        if st == 200: S.set(d); return {'signedIn': True, 'email': S.email, 'configured': True}
    return {'signedIn': False, 'configured': bool(CFG['api_key']), 'project': CFG['project']}

def api_session(q):
    r = _api_session(q); r['backup'] = bool(CFG['backup']); return r

def api_logout(_):
    S.clear(); save_session(False); return {'ok': True}

def api_pull(_):
    if not S.token(): return {'error': 'auth'}
    st, d = fs('GET', 'users/' + S.uid)
    if st == 404: return {'error': 'Account data not found.'}
    if st != 200: return {'error': 'No internet. Please try again.' if st == 0 else 'Could not load your account (%s).' % st}
    f = d.get('fields', {})
    return {'ok': True, 'data': fget(f, 'data', ''), 'coins': fget(f, 'coins', 0.0), 'name': fget(f, 'name', ''), 'username': fget(f, 'username', ''), 'email': fget(f, 'email', ''),
            'updateTime': d.get('updateTime', ''), 'adminAdjust': fget(f, 'adminAdjust', 0.0), 'adminSetCoins': fget(f, 'adminSetCoins', None)}

def api_push(b):
    if not S.token(): return {'error': 'auth'}
    js = b.get('data', ''); fields = {'coins': float(b.get('coins', 0)), 'name': b.get('name', ''), 'username': b.get('username', ''), 'email': b.get('email', ''), 'data': js, 'updated': int(time.time() * 1000)}
    mask = ['coins', 'name', 'username', 'email', 'data', 'updated']
    if len(js) > 880_000: return {'error': 'Account data is too large to save.'}
    if b.get('clearAdmin'): fields['adminAdjust'] = 0.0; mask += ['adminAdjust', 'adminSetCoins']
    st, d = fs('PATCH', 'users/' + S.uid, fields, mask, precond=b.get('updateTime') or None)
    if st == 200: return {'ok': True, 'updateTime': d.get('updateTime', '')}
    if conflict(st, d): return {'conflict': True}
    return {'error': 'No internet. Your change was not saved.' if st == 0 else 'Could not save (%s). Check that the latest Firestore rules are published.' % st}

_cache = {}
def api_chart(q):
    sym = q.get('s', [''])[0]; rng = q.get('range', ['1d'])[0]; itv = q.get('interval', ['1m'])[0]
    key = (sym, rng, itv); hit = _cache.get(key)
    if hit and time.time() - hit[0] < 6: return hit[1]
    for host in (YAHOO, YAHOO.replace('query1', 'query2')):
        st, d = call('GET', f"{host}/v8/finance/chart/{urllib.parse.quote(sym)}?range={rng}&interval={itv}&includePrePost=false")
        if st == 200 and d.get('chart', {}).get('result'): _cache[key] = (time.time(), d); return d
    return {'error': 'feed'}

def api_backup(q):
    if not CFG['backup']: return {'error': 'no backup key'}
    syms = q.get('s', [''])[0]
    st, d = call('GET', f"https://api.twelvedata.com/quote?symbol={urllib.parse.quote(syms)}&exchange=NSE&apikey={CFG['backup']}")
    return d if st == 200 else {'error': 'backup feed failed'}

def api_ping(_):
    LAST_PING[0] = time.time(); return {'ok': True}
def api_quit(_):
    threading.Timer(.3, lambda: os._exit(0)).start(); return {'ok': True}
POST = {'/api/quit': api_quit, '/api/login': api_login, '/api/signup': api_signup, '/api/reset': api_reset, '/api/logout': api_logout, '/api/push': api_push}
GET = {'/api/session': api_session, '/api/pull': api_pull, '/api/ping': api_ping}

class Handler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, '.js': 'application/javascript', '.css': 'text/css', '.json': 'application/json', '.html': 'text/html'}   # Windows registry types can be wrong
    def __init__(self, *a, **k): super().__init__(*a, directory=WEB, **k)
    def log_message(self, *a): pass
    def _ok_host(self):
        h = (self.headers.get('Host') or '').split(':')[0]
        return h in ('127.0.0.1', 'localhost')
    def _send(self, obj, code=200):
        b = json.dumps(obj).encode(); self.send_response(code); self.send_header('Content-Type', 'application/json'); self.send_header('Cache-Control', 'no-store'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        if not self._ok_host(): return self._send({'error': 'bad host'}, 403)
        u = urllib.parse.urlparse(self.path)
        if u.path.startswith('/api/'):
            if self.headers.get('X-TQ-Token') != TOKEN: return self._send({'error': 'forbidden'}, 403)
            q = urllib.parse.parse_qs(u.query)
            if u.path == '/api/chart': return self._send(api_chart(q))
            if u.path == '/api/backup': return self._send(api_backup(q))
            fn = GET.get(u.path)
            return self._send(fn(q) if fn else {'error': 'not found'}, 200 if fn else 404)
        if u.path in ('/', '/index.html'):
            html = open(os.path.join(WEB, 'index.html'), encoding='utf-8').read().replace('__TQ_TOKEN__', TOKEN)
            b = html.encode(); self.send_response(200); self.send_header('Content-Type', 'text/html; charset=utf-8'); self.send_header('Cache-Control', 'no-store'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b); return
        return super().do_GET()
    def do_POST(self):
        if not self._ok_host() or self.headers.get('X-TQ-Token') != TOKEN: return self._send({'error': 'forbidden'}, 403)
        fn = POST.get(urllib.parse.urlparse(self.path).path)
        if not fn: return self._send({'error': 'not found'}, 404)
        n = int(self.headers.get('Content-Length') or 0)
        if n > 2_000_000: return self._send({'error': 'too large'}, 413)
        try: body = json.loads(self.rfile.read(n) or b'{}')
        except Exception: return self._send({'error': 'bad json'}, 400)
        try: self._send(fn(body))
        except Exception as e: self._send({'error': 'Something went wrong: %s' % e}, 500)

class Server(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True; allow_reuse_address = True

def open_window(url):
    for exe in (os.path.expandvars(r'%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe'), os.path.expandvars(r'%ProgramFiles%\Microsoft\Edge\Application\msedge.exe'),
                os.path.expandvars(r'%ProgramFiles%\Google\Chrome\Application\chrome.exe'), os.path.expandvars(r'%LocalAppData%\Google\Chrome\Application\chrome.exe')):
        if os.path.exists(exe):
            try: subprocess.Popen([exe, '--app=' + url, '--window-size=1280,860', '--user-data-dir=' + os.path.join(DATA_DIR, 'browser')]); return True
            except Exception: pass
    return webbrowser.open(url)

def main():
    port = int(os.environ.get('TQ_PORT', '0'))
    srv = Server(('127.0.0.1', port), Handler); port = srv.server_address[1]
    url = f'http://127.0.0.1:{port}/'
    print('TradeQuest is running at', url, '\nKeep this window open. Press Ctrl+C to quit.')
    if not CFG['api_key']: print('NOTE: google-services.json was not found. Put it next to this program (see README).')
    if os.environ.get('TQ_NO_WINDOW') != '1':
        threading.Timer(.5, lambda: open_window(url)).start()
        def watchdog():          # stop when the window has been closed (the page pings every 5 s; hidden windows are throttled to about 1/min)
            while True:
                time.sleep(15)
                if LAST_PING[0] and time.time() - LAST_PING[0] > 150: os._exit(0)
        threading.Thread(target=watchdog, daemon=True).start()
    try: srv.serve_forever()
    except KeyboardInterrupt: pass

if __name__ == '__main__': main()
