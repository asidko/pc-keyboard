<p align="center">
  <img src="docs/screenshots/banner.png" alt="PC Keyboard: the keyboard with Esc, Ctrl, Alt, Win, Tab, arrows, Home, End, a number row, English letters and a microphone key.">
</p>

# PC Keyboard ⌨️ — PC keys and on-device voice typing with TinyASR, for Android

[![Android](https://img.shields.io/badge/Android-11+-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com)
[![TinyASR](https://img.shields.io/badge/TinyASR-on--device-26A5E4?style=for-the-badge&logo=telegram&logoColor=white)](https://huggingface.co/TelegramMessenger/TinyASR)
[![Release](https://img.shields.io/github/v/release/asidko/pc-keyboard?style=for-the-badge&logo=github)](https://github.com/asidko/pc-keyboard/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/asidko/pc-keyboard/ci.yml?branch=main&style=for-the-badge&label=CI)](https://github.com/asidko/pc-keyboard/actions/workflows/ci.yml)
[![Licence: GPL v3](https://img.shields.io/badge/Licence-GPL_v3-blue?style=for-the-badge)](LICENSE)

<p align="center">
  <a href="#install">Install</a> · <a href="#use">Use</a> · <a href="#what-does-not-work">Limits</a> · <a href="#privacy">Privacy</a> · <a href="#build-from-source">Build</a> · <a href="#credits-and-licences">Credits</a>
</p>

A PC's keyboard for Android tablets and phones: Esc, Tab, Ctrl, Alt, Win, arrows, Home/End, F1 to F12, and shortcuts such as Ctrl+C in every app
that understands them. It types English, Russian and Ukrainian, and writes what you say in these languages: the speech is recognised on the device
itself with Telegram's [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR).

## What's new in v0.1.0

The first version:

- **PC keys** above the letters, as a block or as one line that scrolls.
- **Three languages** laid out as in Gboard: English, Russian and Ukrainian.
- **Voice typing** on the device with TinyASR.
- **Clipboard** with the last 30 texts you copied, and your own snippets.

## Why

Most Android keyboards have no Esc, Ctrl or arrows. In a terminal, a remote desktop or a code editor you miss them all the time. PC Keyboard
adds them and keeps the letters and symbols where Gboard has them, so you do not have to learn a new layout.

## Install

You need Android 11 or newer on an **arm64** device.

1. Download `PC-Keyboard.apk` from the [latest release](https://github.com/asidko/pc-keyboard/releases/latest).
2. Open it, and allow your browser or file manager to install unknown apps if Android asks.
3. Open the app *PC Keyboard* and tap **Switch on PC Keyboard**, then turn it on in Android's list.
4. Back in the app tap **Use PC Keyboard** and choose it. The field at the bottom is there to try it.

Voice typing downloads its speech model (35 MB) when you first tap the microphone. After that it works without the internet.

## Use

<p align="center">
  <img src="docs/screenshots/features.png" alt="Four views: voice typing with an example text, the grid of shortcuts that opens when Ctrl is held, the Ukrainian layout in the light theme, and the Russian layout in the dark theme.">
</p>

**PC keys**
- **Ctrl, Alt, Shift, Win** wait for the next key. Shift twice locks capitals. Hold Ctrl, Alt, Tab or Win for a grid of shortcuts.
- **F1 to F12** are in the line that scrolls: choose it under ⚙, *PC keys*.
- With a Cyrillic layout shortcuts go by the place of the key: Ctrl with С is Ctrl+C.

**Letters and symbols**
- Swipe up on a letter for the small character, down for a capital, left or right to move the cursor. Hold for more.
- Joined letters, as in Gboard: hold і for ї, г for ґ, ь for ' (Ukrainian), е for ё, ь for ъ (Russian).
- **?123** shows two pages of symbols; `=\<` turns the page. Hold a symbol for its relatives. A space or Enter after a symbol brings the letters
  back, as does **ABC**. Hold ?123, or tap **12/34**, for a number pad.

**Languages**
- Tap the **globe** to go between English and Russian or Ukrainian, whichever was used last. Hold it to change between these two.
- With only one of the two switched on, holding it opens another keyboard. With a single language a tap does.

**Voice**
- Tap the **microphone** to speak in the language of the keys, and tap again to end. Or hold it while you speak. Slide down to the square to discard.
- After a tap each sentence is written when it is complete, and 30 silent seconds end it.

**Settings**
- **⚙** has the theme, number row, floating or docked, transparency, height, *space between keys* (more of it if you often hit a neighbouring letter)
  and the PC keys as a block or one line. *All settings* opens the app.

## What does not work

- Android gives a keyboard app's keys only to the app in front. Win+E, Alt+Tab and the like do nothing by themselves; Esc and the F keys do only
  what the app makes of them.
- Keys are pressed and released at once; a key cannot be held down for a game.
- There is no voice typing in password fields.
- This is an early version. Not every key has been tested on a real device yet.

## How it compares

- **[Gboard](https://play.google.com/store/apps/details?id=com.google.android.inputmethod.latin)** has far more languages, and suggests and corrects
  words. PC Keyboard does not. If you do not miss the PC keys, Gboard is the better choice.
- **[Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard)** has Esc, Ctrl and arrows, too, mostly behind swipes to the corners of the
  keys, and more layouts. PC Keyboard gives them keys of their own and has voice typing built in.

## Privacy

Nothing typed or said is stored, logged or sent. Speech is recognised on the device.

| Permission | Why |
| --- | --- |
| Microphone | Voice typing, only while you use it |
| Internet | One download, when you first tap the microphone: the speech model, 35 MB, from Telegram's page at Hugging Face. The app checks that it is the right file. The keys themselves cannot reach the network |
| Vibration | Long presses and swipes, if you want it |

What was copied (the last 30 texts, except what password managers mark as secret) stays in memory until Android ends the keyboard. Snippets and
settings, which you make yourself, are stored in the app.

## Build from source

In [Termux](https://termux.dev), on the device itself:

```sh
./build.sh      # makes PC-Keyboard.apk
./install.sh    # installs it over adb
```

On Linux: `bash build.sh`. [CONTRIBUTING.md](CONTRIBUTING.md) lists what has to be installed.

## About the code

PC Keyboard is made with plain Java, one web page for the keys and Android's own tools, with no heavy frameworks on top. The only big part inside is
the TinyASR library, which turns speech into text. The whole app is about 1 MB.

## Contributing

[Bug reports](https://github.com/asidko/pc-keyboard/issues/new?template=bug_report.md) and pull requests are welcome, and good changes will gladly be
merged. Reports from other devices are especially useful. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Related

- TG Saver 🔖 — share anything straight to your Telegram Saved Messages. <https://github.com/asidko/tgsaver>
- SSH Saver — share anything on Android straight to your own SSH machine. <https://github.com/asidko/sshsaver>

## Credits and licences

**Based on the Oh My Term keyboard, from [PocketNT](https://github.com/everettjf/PocketNT)** (revision fab43f1c, GPL v3). This is a changed version and
not made, checked or supported by the authors of PocketNT or Oh My Term.

- [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), the speech model by Telegram, and [tinyasr](https://github.com/dkaraush/tinyasr), the
  library that runs it: Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad), which tells speech from silence: MIT

PC Keyboard is not affiliated with Telegram or Google.

## Licence

GNU GPL, version 3: see [LICENSE](LICENSE). No warranty.
