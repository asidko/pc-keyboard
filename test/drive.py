"""Helps the tests: starts our own test app with our keyboard, taps keys of the page by name, and leaves our keyboard chosen.
Taps only while our own window has the focus, so that nothing lands in another app."""
import base64, contextlib, json, os, re, socket, struct, subprocess, sys, time, urllib.request

SERIAL = open(os.environ['TMPDIR'] + '/serial').read().strip()
IME = 'org.pckeyboard.ime/.KeyboardService'
OWN = ['org.pckeyboard.test/', 'org.pckeyboard.ime/']
results = []; mark = ''

def adb(*a, raw=False):
    r = subprocess.run(['adb', '-s', SERIAL, *a], capture_output=True, timeout=60)
    return r.stdout if raw else r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace')
def sh(c): return adb('shell', c)
def wait(got, fits=bool, limit=20):
    end = time.time() + limit
    while True:
        value = got()
        if fits(value) or time.time() > end: return value
        time.sleep(.1)
def focus():
    m = re.search(r'mCurrentFocus=Window\{\S+ \S+ ([^}]+)\}', sh('dumpsys window | grep mCurrentFocus'))
    return m.group(1) if m else ''
def guard():
    f = wait(focus, lambda f: f.startswith(tuple(OWN)))  # none while a window opens
    if not f.startswith(tuple(OWN)): raise SystemExit('stopped: the screen shows ' + f)

@contextlib.contextmanager
def keyboard():
    """Our keyboard, which also stays afterwards: the user types with it."""
    sh('timeout 30 am wait-for-broadcast-idle'); choose()
    try: yield
    finally:
        leave()
        print('default is', chosen_keyboard())
def choose():
    wait(lambda: IME in sh('ime list -a -s').split())
    sh(f'ime enable {IME}'); print(sh(f'ime set {IME}').strip(), flush=True)
    chosen = wait(chosen_keyboard, lambda ime: ime == IME)
    if chosen != IME: raise SystemExit('stopped: the keyboard is ' + chosen)
def chosen_keyboard(): return sh('settings get secure default_input_method').strip()

def window():
    text = sh('dumpsys window InputMethod')
    frame = re.search(r'(?: frame|mFrame)=\[(\d+),(\d+)\]', text)
    region = re.search(r'touchable region=(.*)', text)
    if not frame or not region or 'isVisible=true' not in text or 'package=org.pckeyboard.ime ' not in text: return (0, 0), []
    return tuple(map(int, frame.groups())), [tuple(map(int, r)) for r in re.findall(r'\((\d+),(\d+),(\d+),(\d+)\)', region.group(1))]
def touchable(x, y): return any(l <= x < r and t <= y < b for l, t, r, b in window()[1])
def field(kind='lines', turn=1):
    leave(); wait(lambda: not window()[1], limit=5); log(True)
    sh(f'am start -W -n org.pckeyboard.test/.TestActivity --es field {kind} --ei turn {turn}')
    wait(lambda: focus().startswith('org.pckeyboard.test/'))
    for _ in range(6):
        if wait(lambda: window()[1], limit=5):
            time.sleep(1)
            if window()[1]: return
        if chosen_keyboard() != IME: choose()
        else: tap(*map(int, wait(last(log, 'field ')).split()))
    raise AssertionError('the keyboard did not come')
def leave(): sh('am force-stop org.pckeyboard.test')
def shot(path):
    guard(); open(path, 'wb').write(adb('exec-out', 'screencap', '-p', raw=True))
def tap(x, y): guard(); sh(f'input tap {round(x)} {round(y)}')
def swipe(x, y, x2, y2, ms=150): guard(); sh(f'input swipe {round(x)} {round(y)} {round(x2)} {round(y2)} {ms}')
def log(clear=False):
    global mark
    if clear: mark = f'mark {time.time()}'; sh(f"log -p i -t PckTest '{mark}'"); return []
    lines = re.findall(r'PckTest *: (.*)', adb('logcat', '-d', '-b', 'main', '-s', 'PckTest:I').replace('\r', ''))
    return lines[lines.index(mark) + 1:] if mark in lines else lines

def check(name, got, want):
    fits = want if callable(want) else lambda value: value == want
    if callable(got): wait(got, fits, 10); time.sleep(.35); got = got()
    ok = bool(fits(got))
    results.append((ok, name)); print('ok  ' if ok else 'FAIL', name, '' if ok else repr(got), flush=True)
def after(action): log(True); action(); return log
def last(lines, kind='text '):
    def pick():
        found = [l[len(kind):] for l in lines() if l.startswith(kind)]
        return found[-1] if found else None
    return pick
def settled(got):
    value = wait(got, lambda value: value is not None)
    while True:
        time.sleep(.5); now = got()
        if now == value: return value
        value = now
def finish():
    print(sum(ok for ok, _ in results), 'of', len(results), 'passed; failed:', [name for ok, name in results if not ok])
    sys.exit(0 if results and all(ok for ok, _ in results) else 1)

READY = '''typeof reloadSettings === 'function' && !!document.querySelector('.kb-key[data-key]')?.getClientRects().length'''
PLACE = '''(() => { const e = [...document.querySelectorAll(%s)].find(e => e.getClientRects().length && (%s === null || e.textContent.trim() === %s));
    if (!e) return null; const r = e.getBoundingClientRect(), d = devicePixelRatio; return [(r.left + r.width / 2) * d, (r.top + r.height / 2) * d]; })()'''

class Page:
    """The page in the debug build, over the socket WebView opens for adb."""
    def __init__(self):
        path = wait(self._find)
        assert path, 'no page to look into'
        self.s = socket.create_connection(('127.0.0.1', self.port), 30)
        self.s.sendall((f'GET /{path} HTTP/1.1\r\nHost: 127.0.0.1\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\n'
                        f'Sec-WebSocket-Key: {base64.b64encode(os.urandom(16)).decode()}\r\n\r\n').encode())
        head = b''
        while b'\r\n\r\n' not in head: head += self.s.recv(1)
        self.n = 0
        assert wait(lambda: self.js(READY)), 'the page is not ready'
    def _find(self):
        pid = sh('pidof org.pckeyboard.ime').strip()
        self.port = int(adb('forward', 'tcp:0', f'localabstract:webview_devtools_remote_{pid}'))
        try: return json.load(urllib.request.urlopen(f'http://127.0.0.1:{self.port}/json', timeout=5))[0]['webSocketDebuggerUrl'].split('/', 3)[3]
        except (OSError, ValueError, LookupError): adb('forward', '--remove', f'tcp:{self.port}')
    def calm(self):
        quick, end = 0, time.time() + 15
        while quick < 10 and time.time() < end:
            start = time.time(); self.js('1'); quick = quick + 1 if time.time() - start < .05 else 0; time.sleep(.05)
    def close(self): self.s.close(); adb('forward', '--remove', f'tcp:{self.port}')
    def _read(self, n):
        b = b''
        while len(b) < n:
            c = self.s.recv(n - len(b)); assert c; b += c
        return b
    def js(self, code):
        self.n += 1
        d = json.dumps({'id': self.n, 'method': 'Runtime.evaluate', 'params': {'expression': code, 'returnByValue': True, 'awaitPromise': True}}).encode()
        m = os.urandom(4); l = len(d)
        self.s.sendall(b'\x81' + (bytes([0x80 | l]) if l < 126 else b'\xfe' + struct.pack('>H', l)) + m + bytes(c ^ m[i % 4] for i, c in enumerate(d)))
        while True:
            h = self._read(2); l = h[1] & 127
            if l == 126: l = struct.unpack('>H', self._read(2))[0]
            elif l == 127: l = struct.unpack('>Q', self._read(8))[0]
            r = json.loads(self._read(l))
            if r.get('id') == self.n:
                r = r['result']
                assert 'exceptionDetails' not in r, r
                return r['result'].get('value')
    def at(self, selector, text=None):
        """The middle of an element, in pixels of the screen, as soon as touches there go to the keyboard."""
        find = PLACE % (json.dumps(selector), json.dumps(text), json.dumps(text))
        def place():
            r = self.js(find)
            # The page does not know where Android puts it: below the status bar.
            (x, y), region = window()
            still = r and r == self.js(find)
            return still and next(((r[0] + x, r[1] + y) for l, t, right, b in region if l <= r[0] + x < right and t <= r[1] + y < b), None)
        spot = wait(place, limit=10)
        assert spot, (selector, text)
        return spot
    def key(self, name, text=None): tap(*self.at(name if text is None and name[0] in '.#[' else '.kb-key', text or (None if name[0] in '.#[' else name)))
    def letter(self, k): tap(*self.at(f'.kb-key[data-key="{k}"]'))
    def set(self, **settings):
        self.js(f"Object.entries({json.dumps(settings)}).forEach(([k, v]) => store.setItem(k.replace('_', '.'), v)); reloadSettings()")
        time.sleep(.4)
