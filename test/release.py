"""The APK that people download, on an emulator: takes the place of the debug build, whose settings are lost. usage: release.py APK FOLDER-FOR-PICTURES"""
import sys
from drive import *
apk, out = sys.argv[1:]
WORD = 'hello'

sh('pm clear org.pckeyboard.ime')
with keyboard():
    field(); p = Page(); spots = [p.at(f'.kb-key[data-key="{k}"]') for k in WORD]; p.close()
adb('uninstall', 'org.pckeyboard.ime')
check('the APK installs', adb('install', apk).split()[-1:], ['Success'])
check('it is no debug build', 'DEBUGGABLE' in sh('dumpsys package org.pckeyboard.ime'), False)
with keyboard():
    check('enabled', IME in sh('ime list -s').split(), True)
    check('chosen', chosen_keyboard(), IME)
    field()
    check('the keys are on the screen', lambda: all(touchable(*spot) for spot in spots), True)
    shot(out + '/release.png')
    def word():
        for spot in spots: tap(*spot)
    check('letters arrive', last(after(word)), WORD)
    shot(out + '/release-typed.png')
    leave(); sh('am start -W -n org.pckeyboard.ime/.SettingsActivity')
    check('the settings open', focus, 'org.pckeyboard.ime/org.pckeyboard.ime.SettingsActivity')
    time.sleep(1); shot(out + '/release-settings.png')
    check('no crash', [l for l in adb('logcat', '-d', '-b', 'crash').splitlines() if 'org.pckeyboard' in l], [])
finish()
