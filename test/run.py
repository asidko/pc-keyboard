"""All tests on the tablet, about three minutes. Needs PC-Keyboard-debug.apk and PC-Keyboard-Test.apk. usage: run.py FOLDER-FOR-PICTURES [typing] [fields] [landscape]"""
import sys
from drive import *
out = sys.argv[1]

def keys(lines): return lambda: [l[4:] for l in lines() if l.startswith('key ') and 'SHIFT_LEFT' not in l.split(' meta')[0] and 'CTRL_LEFT' not in l.split(' meta')[0]]
def fresh(kind, turn):
    field(kind, turn); p = Page()
    assert wait(lambda: p.js('innerWidth > innerHeight') == (turn == 0)), 'the screen did not turn'
    p.calm(); p.set(languages='en', controls='block', gap='2'); return p

def typing():
    p = fresh('lines', 1); shot(out + '/portrait-en.png')
    for k in 'abcdefghijklmnopqrstuvwxyz': p.letter(k)
    check('letters', last(log), 'abcdefghijklmnopqrstuvwxyz')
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
    check('hold Backspace: repeats', last(after(lambda: swipe(x, y, x, y, 2500))), '')
    p.key('?123'); p.key('.kb-pad'); time.sleep(.2)
    def digits():
        for k in '1234567890': p.key('.kb-numpad .kb-key', k)
    check('digits', last(after(digits)), '1234567890')
    p.key('.kb-numpad-back'); p.key('?123'); time.sleep(.2); shot(out + '/portrait-sym.png')
    def page(keys):
        for k in keys: p.key('#signLayer .kb-sign', k)
    first, second = '1234567890@#$_&-+()/*"\':;!?,.', '~`|•√π÷×§∆£¢€¥^°={}\\%©®™✓[]<>'
    check('symbols', last(after(lambda: page(first))), '1234567890' + first)
    p.key('=\\<'); time.sleep(.2); shot(out + '/portrait-sym2.png')
    check('symbols, page 2', last(after(lambda: page(second))), '1234567890' + first + second)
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
    text = settled(last(after(lambda: (p.key('End'), p.letter('z')))))
    n = str(len(text))
    check('Ctrl+A', last(after(lambda: chord('a')), 'sel '), '0 ' + n)
    after(lambda: chord('c')); after(lambda: p.key('End'))
    check('Ctrl+C, Ctrl+V', last(after(lambda: chord('v'))), text * 2)
    after(lambda: chord('a')); check('Ctrl+X', last(after(lambda: chord('x'))), '')
    check('Ctrl+Z', last(after(lambda: chord('z'))), text * 2)
    # One line, space, languages
    p.set(controls='line'); shot(out + '/portrait-line.png')
    for i in range(1, 13):
        p.js(f"[...kbLineKeys.children].find(b => b.textContent === 'F{i}').scrollIntoView({{inline: 'center'}})"); time.sleep(.15)
        check(f'F{i}', keys(after(lambda: p.key('#kbLineKeys .kb-key', f'F{i}'))), [f'KEYCODE_F{i} meta 0'])
    p.set(controls='block', gap='8'); shot(out + '/portrait-space.png')
    p.set(gap='2', languages='en,ru,uk')
    after(lambda: chord('a')); after(lambda: p.key('.kb-letters .kb-icon', '⌫'))
    for lang, rows in (('ru', 'йцукенгшщзхфывапролджэячсмитьбю'), ('uk', 'йцукенгшщзхфівапролджєячсмитьбю')):
        x, y = p.at('.kb-language'); swipe(x, y, x, y, 40 if lang == 'ru' else 1200); time.sleep(.3); shot(out + f'/portrait-{lang}.png'); log(True)
        for k in rows: p.letter(k)
        check('letters ' + lang, last(log), rows)
        check('Ctrl+A on its place ' + lang, last(after(lambda: chord('ф')), 'sel '), '0 ' + str(len(rows)))
        after(lambda: p.key('.kb-letters .kb-icon', '⌫'))
    p.key('.kb-language'); time.sleep(.3)
    p.key('⚙'); time.sleep(.4); shot(out + '/panel.png'); p.key('#kbSettingsPanel button', 'Close')
    p.close()

def fields():
    p = fresh('send', 1); p.letter('a')
    check('Enter: the action of the field', last(after(lambda: p.key('.kb-letters .kb-enter')), 'action '), '4'); p.close()
    p = fresh('password', 1); p.letter('a')
    check('password: the page knows', lambda: p.js('Phone.secret()'), True); p.close()

def landscape():
    p = fresh('lines', 0); beside = [int(n) for n in settled(last(log, 'at ')).split()]; p.set(landscape_floating='1'); shot(out + '/landscape-floating.png')
    check('floats', p.js('floating'), True)
    check('touch beside it reaches the app', after(lambda: tap(*beside)), lambda l: 'button' in l)
    check('letter while it floats', last(after(lambda: p.letter('k'))), 'k')
    p.set(landscape_floating='0'); time.sleep(.5); shot(out + '/landscape-docked.png')
    check('letter docked in landscape', last(after(lambda: p.letter('m'))), 'km')
    p.close()

if __name__ == '__main__':
    import traceback
    parts = [{'typing': typing, 'fields': fields, 'landscape': landscape}[name] for name in sys.argv[2:]] or [typing, fields, landscape]
    with keyboard():
        field(); p = Page(); mine = p.js("['languages','language','controls','gap','landscape.floating'].map(k => [k, store.getItem(k)])"); p.close()
        for part in parts:
            try: part()
            except SystemExit: raise
            except Exception: traceback.print_exc(); results.append((False, part.__name__ + ' stopped'))
        try:
            field(); p = Page()
            p.js(f"{json.dumps(mine)}.forEach(([k, v]) => v === null ? store.removeItem(k) : store.setItem(k, v)); reloadSettings()"); p.close()
        finally: leave()
    finish()
