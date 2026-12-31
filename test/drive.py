"""Helps the tests: starts our own test app with our keyboard, taps keys of the page by name, and leaves our keyboard chosen.
Taps only while our own window has the focus, so that nothing lands in another app."""
import base64, contextlib, json, os, re, socket, struct, subprocess, time, urllib.request

SERIAL = open(os.environ['TMPDIR'] + '/serial').read().strip()
IME = 'org.pckeyboard.ime/.KeyboardService'
OWN = ['org.pckeyboard.test/', 'org.pckeyboard.ime/']

def adb(*a, raw=False):
    r = subprocess.run(['adb', '-s', SERIAL, *a], capture_output=True, timeout=60)
    return r.stdout if raw else r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace')
def sh(c): return adb('shell', c)
def focus():
    m = re.search(r'mCurrentFocus=Window\{\S+ \S+ ([^}]+)\}', sh('dumpsys window | grep mCurrentFocus'))
    return m.group(1) if m else ''
def guard():
    f = focus()
    for _ in range(10):  # none while a window opens
        if f: break
        time.sleep(.2); f = focus()
    if not f.startswith(tuple(OWN)): raise SystemExit('stopped: the screen shows ' + f)

@contextlib.contextmanager
def keyboard():
    """Our keyboard, which also stays afterwards: the user types with it."""
    sh(f'ime enable {IME}'); print(sh(f'ime set {IME}').strip())
    try: yield
    finally:
        sh('am force-stop org.pckeyboard.test')
        print('default is', sh('settings get secure default_input_method').strip())

def field(kind='lines', turn=1):
    sh('am force-stop org.pckeyboard.test')
    sh(f'am start -W -n org.pckeyboard.test/.TestActivity --es field {kind} --ei turn {turn}')
    time.sleep(2)
def leave(): sh('am force-stop org.pckeyboard.test')
def shot(path):
    guard(); open(path, 'wb').write(adb('exec-out', 'screencap', '-p', raw=True))
def tap(x, y): guard(); sh(f'input tap {round(x)} {round(y)}')
def swipe(x, y, x2, y2, ms=150): guard(); sh(f'input swipe {round(x)} {round(y)} {round(x2)} {round(y2)} {ms}')
def log(clear=False):
    if clear: return adb('logcat', '-c', '-b', 'main') and []
    return re.findall(r'PckTest *: (.*)', adb('logcat', '-d', '-b', 'main', '-s', 'PckTest:I'))

class Page:
    """The page in the debug build, over the socket WebView opens for adb."""
    def __init__(self):
        pid = sh('pidof org.pckeyboard.ime').strip()
        port = int(adb('forward', 'tcp:0', f'localabstract:webview_devtools_remote_{pid}'))
        self.port = port
        page = json.load(urllib.request.urlopen(f'http://127.0.0.1:{port}/json'))[0]
        path = page['webSocketDebuggerUrl'].split('/', 3)[3]
        self.s = socket.create_connection(('127.0.0.1', port), 15)
        self.s.sendall((f'GET /{path} HTTP/1.1\r\nHost: 127.0.0.1\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\n'
                        f'Sec-WebSocket-Key: {base64.b64encode(os.urandom(16)).decode()}\r\n\r\n').encode())
        head = b''
        while b'\r\n\r\n' not in head: head += self.s.recv(1)
        self.n = 0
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
        """The middle of an element, in pixels of the screen."""
        r = self.js('''(() => { const all = [...document.querySelectorAll(%s)].filter(e => e.getClientRects().length && (%s === null
            || e.textContent.trim() === %s)); if (!all[0]) return null; const r = all[0].getBoundingClientRect(), d = devicePixelRatio;
            return [(r.left + r.width / 2) * d, (r.top + r.height / 2) * d]; })()''' % (json.dumps(selector), json.dumps(text), json.dumps(text)))
        assert r, (selector, text)
        x, y = self.origin()
        return r[0] + x, r[1] + y
    def origin(self):
        # The page does not know where Android puts it: below the status bar.
        m = re.search(r' frame=\[(\d+),(\d+)\]', sh('dumpsys window InputMethod'))
        return int(m.group(1)), int(m.group(2))
    def key(self, name, text=None): tap(*self.at(name if text is None and name[0] in '.#[' else '.kb-key', text or (None if name[0] in '.#[' else name)))
    def letter(self, k): tap(*self.at(f'.kb-key[data-key="{k}"]'))
    def set(self, **settings):
        self.js(f"Object.entries({json.dumps(settings)}).forEach(([k, v]) => store.setItem(k.replace('_', '.'), v)); reloadSettings()")
        time.sleep(.4)
