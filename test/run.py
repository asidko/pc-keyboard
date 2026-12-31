"""All tests on the tablet, about three minutes. Needs PC-Keyboard-debug.apk and PC-Keyboard-Test.apk. usage: run.py FOLDER-FOR-PICTURES"""
import sys
from drive import *
out = sys.argv[1]; results = []

def check(name, got, want):
    ok = want(got) if callable(want) else got == want
    results.append((ok, name)); print('ok  ' if ok else 'FAIL', name, '' if ok else repr(got), flush=True)
def after(action, wait=.35):
    log(True); action(); time.sleep(wait); return log()
def last(lines, kind='text '):
    found = [l[len(kind):] for l in lines if l.startswith(kind)]
    return found[-1] if found else None
def keys(lines): return [l[4:] for l in lines if l.startswith('key ') and 'SHIFT_LEFT' not in l.split(' meta')[0] and 'CTRL_LEFT' not in l.split(' meta')[0]]
def fresh(kind, turn):
    field(kind, turn); time.sleep(1); p = Page(); p.set(languages='en', controls='block', gap='2'); return p

def typing():
    p = fresh('lines', 1); shot(out + '/portrait-en.png')
    for k in 'abcdefghijklmnopqrstuvwxyz': p.letter(k)
    time.sleep(.4); check('letters', last(log()), 'abcdefghijklmnopqrstuvwxyz')
    def both(): p.key('#skCtrl2'); p.letter('a')
    after(both); check('Backspace deletes the selection', last(after(lambda: p.key('.kb-letters .kb-icon', '⌫'))), '')
    def shifted(): p.key('#skShift'); p.letter('q'); p.letter('w')
    check('Shift for one letter', last(after(shifted)), 'Qw')
    x, y = p.at('.kb-key[data-key="e"]')
    check('swipe down: capital', last(after(lambda: swipe(x, y, x, y + 170))), 'QwE')
    check('swipe up: symbol', last(after(lambda: swipe(x, y, x, y - 170))), 'QwE3')
    check('space', last(after(lambda: p.key('.kb-space'))), 'QwE3 ')
    check('Enter: new line', last(after(lambda: p.key('.kb-letters .kb-enter'))), 'QwE3 \\n')
    check('Tab', last(after(lambda: p.key('Tab'))), 'QwE3 \\n\\t')
    x, y = p.at('.kb-letters .kb-icon', '⌫')
    check('hold Backspace: repeats', last(after(lambda: swipe(x, y, x, y, 1500))), '')
    p.key('123'); time.sleep(.2)
    def digits():
        for k in '1234567890': p.key('.kb-numpad .kb-key', k)
    check('digits', last(after(digits)), '1234567890')
    p.key('.kb-numpad-back'); p.key('Sym'); time.sleep(.2); shot(out + '/portrait-sym.png')
    after(lambda: p.letter('1'))
    def plain():
        for k in "`-=[];',./": p.letter(k)
        tap(*p.at('#pcLayer .pc-symbol', '|\\'))
    check('symbols', last(after(plain, .6)), "12345678901`-=[];',./\\")
    def shifted_symbols():
        for k in '`1234567890': p.key('#pcLayer .kb-shift'); p.letter(k)
    check('symbols with Shift', last(after(shifted_symbols, .6)), "12345678901`-=[];',./\\~!@#$%^&*()")
    def by_swipe():
        for k in '-=[];,./': x, y = p.at(f'#pcLayer [data-key="{k}"]'); swipe(x, y, x, y - 170)
    check('symbols by swiping up', last(after(by_swipe, .6)), lambda t: t and t.endswith('()_+{}:<>?'))
    p.key('ABC')
    check('Home', last(after(lambda: p.key('[data-arg-key=Home]')), 'sel '), '0 0')
    check('→', last(after(lambda: p.key('[data-arg-key=ArrowRight]')), 'sel '), '1 1')
    check('←', last(after(lambda: p.key('[data-arg-key=ArrowLeft]')), 'sel '), '0 0')
    check('← at the start stays in the field', after(lambda: p.key('[data-arg-key=ArrowLeft]')), [])
    check('Del', last(after(lambda: p.key('Del'))), lambda t: t and t.startswith('23'))
    check('End', last(after(lambda: p.key('End')), 'sel '), lambda s: s and s.split()[0] != '0')
    for name, sel in (('↑', 'ArrowUp'), ('↓', 'ArrowDown')):
        check(name, keys(after(lambda: p.key(f'[data-arg-key={sel}]'))), lambda k: len(k) == 1 and 'DPAD' in k[0])
    check('Esc', keys(after(lambda: p.key('Esc'))), ['KEYCODE_ESCAPE meta 0'])
    tap(*p.at('[data-arg-key=ArrowUp]')); time.sleep(.2)
    def chord(k): p.key('#skCtrl2'); p.letter(k)
    text = last(after(lambda: (p.key('End'), p.letter('z'))))
    n = str(len(text))
    check('Ctrl+A', last(after(lambda: chord('a')), 'sel '), '0 ' + n)
    after(lambda: chord('c')); after(lambda: p.key('End'))
    check('Ctrl+C, Ctrl+V', last(after(lambda: chord('v'), .8)), text * 2)
    after(lambda: chord('a')); check('Ctrl+X', last(after(lambda: chord('x'), .6)), '')
    check('Ctrl+Z', last(after(lambda: chord('z'), .6)), text * 2)
    # One line, space, languages
    p.set(controls='line'); shot(out + '/portrait-line.png')
    for i in range(1, 13):
        p.js(f"[...kbLineKeys.children].find(b => b.textContent === 'F{i}').scrollIntoView({{inline: 'center'}})"); time.sleep(.15)
        check(f'F{i}', keys(after(lambda: p.key('#kbLineKeys .kb-key', f'F{i}'))), [f'KEYCODE_F{i} meta 0'])
    p.set(controls='block', gap='8'); shot(out + '/portrait-space.png')
    p.set(gap='2', languages='en,ru,uk')
    after(lambda: chord('a')); after(lambda: p.key('.kb-letters .kb-icon', '⌫'))
    for lang, rows in (('ru', 'йцукенгшщзхъфывапролджэячсмитьбю'), ('uk', 'йцукенгшщзхїфівапролджєячсмитьбю')):
        p.key('[aria-label="Android keyboard"]'); time.sleep(.3); shot(out + f'/portrait-{lang}.png'); log(True)
        for k in rows: p.letter(k)
        time.sleep(.4); check('letters ' + lang, last(log()), rows)
        check('Ctrl+A on its place ' + lang, last(after(lambda: chord('ф')), 'sel '), '0 ' + str(len(rows)))
        after(lambda: p.key('.kb-letters .kb-icon', '⌫'))
    p.key('[aria-label="Android keyboard"]'); time.sleep(.3)
    p.key('⚙'); time.sleep(.4); shot(out + '/panel.png'); p.key('#kbSettingsPanel button', 'Close')
    p.close()

def fields():
    p = fresh('send', 1); p.letter('a')
    check('Enter: the action of the field', last(after(lambda: p.key('.kb-letters .kb-enter')), 'action '), '4'); p.close()
    p = fresh('password', 1); p.letter('a')
    check('password: the page knows', p.js('Phone.secret()'), True); p.close()

def landscape():
    log(True); p = fresh('lines', 0); time.sleep(.5); beside = [int(n) for n in last(log(), 'at ').split()]; p.set(landscape_floating='1'); shot(out + '/landscape-floating.png')
    check('floats', p.js('floating'), True)
    check('touch beside it reaches the app', after(lambda: tap(*beside)), lambda l: 'button' in l)
    p.letter('k'); time.sleep(.3); check('letter while it floats', last(log()), 'k')
    p.set(landscape_floating='0'); time.sleep(.5); shot(out + '/landscape-docked.png'); p.letter('m'); time.sleep(.3)
    check('letter docked in landscape', last(log()), 'km')
    p.close()

if __name__ == '__main__':
    import traceback
    with keyboard():
        field(); time.sleep(1); p = Page(); mine = p.js("['languages','language','controls','gap','landscape.floating'].map(k => [k, store.getItem(k)])"); p.close()
        for part in (typing, fields, landscape):
            try: part()
            except SystemExit: raise
            except Exception: traceback.print_exc(); results.append((False, part.__name__ + ' stopped'))
        try:
            field(); p = Page()
            p.js(f"{json.dumps(mine)}.forEach(([k, v]) => v === null ? store.removeItem(k) : store.setItem(k, v)); reloadSettings()"); p.close()
        finally: leave()
    print(sum(o for o, _ in results), 'of', len(results), 'passed; failed:', [n for o, n in results if not o])
