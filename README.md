# PC Keyboard

A PC's keyboard for Android tablets and phones, as an ordinary input method: Esc, Tab, Ctrl, Alt, Win, arrows, Home/End, F1 to F12 and
shortcuts such as Ctrl+C in every app that understands them. Voice typing in English, Russian and Ukrainian runs on the
device itself with Telegram's [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR).

**Based on the Oh My Term keyboard, from [PocketNT](https://github.com/everettjf/PocketNT)** (revision fab43f1c). This is a changed version and
not made, checked or supported by the authors of PocketNT or Oh My Term.

## Switch it on

1. Open the app *PC Keyboard* and tap **Switch on PC Keyboard**, then turn it on in Android's list.
2. Back in the app tap **Use PC Keyboard** and choose it. The field at the bottom is there to try it.

## Use

- **Ctrl, Alt, Shift, Win** wait for the next key. Shift twice locks capitals. Hold Ctrl, Alt, Tab or Win for a grid of shortcuts.
- **?123** shows two pages of symbols where Gboard has them; `=\<` turns the page. Hold a symbol for its relatives. A space or Enter after a symbol
  brings the letters back, as does **ABC**. Hold ?123, or tap **12/34**, for a number pad.
- **Globe**, left of the space: a tap goes between English and Russian or Ukrainian, whichever was used last; holding it changes between these
  two. With only one of them switched on, holding it opens another keyboard, and with a single language a tap does.
- **Microphone**, at the very right of the PC keys: a tap starts voice typing in the language of the keys and the next tap ends it; or hold it while you
  speak. Slide down to the square to discard. After a tap each sentence is written when it is complete, and 30 silent seconds end it.
- **Letters**: swipe up for the small character, down for a capital, left or right to move the cursor, hold for more. Joined letters, as in Gboard:
  hold і for ї, г for ґ, ь for ' (Ukrainian), е for ё, ь for ъ (Russian).
- With a Cyrillic layout shortcuts go by the place of the key: Ctrl with С is Ctrl+C.
- **⚙**: theme, *number row*, floating or docked, transparency, height, *space between keys* (more of it if you often hit a neighbouring letter), and *PC keys* as a
  block or as one line that scrolls. *All settings* opens the app.

## What does not work

- Android gives an input method's keys only to the app in front. Win+E, Alt+Tab and the like do nothing by themselves; Esc and the F keys do
  only what the app makes of them.
- The keys of the page are pressed and released at once; a key cannot be held down for a game.

## Privacy

Nothing typed or said is stored, logged or sent. Speech is recognised on the device. The permission for the network is there for one download, when the
microphone is first tapped: the speech model, 35 MB, from Telegram's page at Hugging Face, checked against a fixed SHA-256. The web page of the keyboard
cannot reach the network. What was copied (the last 30 texts, except what password managers mark as secret) stays in memory until Android ends the
keyboard; snippets and settings, which you make yourself, are stored in the app.

## Build

In Termux: `./build.sh` makes `PC-Keyboard.apk`, `./install.sh` installs it over adb. `./build.sh debug` and `./build.sh test` with `test/run.py` are for
the tests, which use the screen for some minutes. A debug build lets adb look into the page; do not keep it installed.

- `res/raw/omta.html`: the keyboard, one web page. Its first commit here is PocketNT's unchanged file, so `git log -p` shows every change.
- `KeyboardService.java`: shows the page and gives it the object `Phone`. `Keys.java`: from Windows' key codes to Android's.
- `SettingsActivity.java`, `Slider.java`: the settings.
- `Voice.java`, `native/voice.c`: voice typing. `native/tinyasr` is the library [tinyasr](https://github.com/dkaraush/tinyasr), unchanged, revision 82df8aaa,
  Apache License 2.0; `native/build.sh` builds it with Termux's `rust` and `clang`. It uses Silero VAD (MIT).

## Licence

GNU GPL, version 3: see [LICENSE](LICENSE). No warranty.
