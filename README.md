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
  <a href="#install">Install</a> &middot; <a href="#use">Use</a> &middot; <a href="#what-does-not-work">Limits</a> &middot; <a href="#privacy">Privacy</a> &middot; <a href="#build-from-source">Build</a> &middot; <a href="#credits-and-licences">Credits</a>
</p>

An Android keyboard with Esc, Tab, Ctrl, Alt, Win, arrows and F1 to F12, for terminals, remote desktops and code editors. Type in English, Russian or
Ukrainian, or speak: [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), Telegram's speech recognition, turns your words into text on the
device itself.

## What's new in v1.0.0

The first release:

- **PC keys** above the letters: Esc, Tab, Ctrl, Alt, Win, arrows and F1 to F12.
- **Shortcuts** such as Ctrl+C in every app that understands them.
- **Voice typing** with Telegram's [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), which turns speech into text on the device.
- **English, Russian and Ukrainian**, to type and to speak.
- **Clipboard** with the last 30 texts you copied, and your own snippets.

## Why

Android keyboards usually have no Esc, Ctrl or Alt, and you miss them whenever an app expects a real keyboard. PC Keyboard adds them to letters and
symbol pages that are laid out as in Gboard.

## Install

You need Android 11 or newer on an **arm64** device, as most phones and tablets are, and an up-to-date *Android System WebView*: if the keys look
wrong or do not come up, update it in the Play Store.

1. Download `PC-Keyboard.apk` from the [latest release](https://github.com/asidko/pc-keyboard/releases/latest) and open it.
2. If Android asks, allow your browser or file manager to install unknown apps, and let Play Protect scan the app.
3. Open *PC Keyboard*, tap **Switch on PC Keyboard** and turn it on in the list. Android warns, as for every keyboard you add, that it may collect all
   you type, even passwords. This one does not: see [Privacy](#privacy).
4. Back in the app, tap **Use PC Keyboard** and choose it.

To go back to your old keyboard, tap the keyboard icon at the very bottom of the screen.

## Use

<p align="center">
  <img src="docs/screenshots/features.png" alt="Four views: voice typing with an example text, the grid of shortcuts that opens when Ctrl is held, the Ukrainian layout in the light theme, and the Russian layout in the dark theme.">
</p>

- **Ctrl, Alt, Shift, Win**: tap one, then the next key. Hold Ctrl, Alt, Tab or Win and slide to a shortcut. Ctrl+C works in Russian and Ukrainian, too.
- **F1 to F12**: under ⚙ set *PC keys* to *One line*.
- **Swipe a letter** up for its symbol or number, down for the capital, sideways to move the cursor.
- **Hold a letter** for more: е has ё and ь has ъ; in Ukrainian і has ї, г has ґ and ь the apostrophe.
- **Hold ?123** for a number pad.
- **Globe**: tap it to go between English and Cyrillic, hold it to change between Russian and Ukrainian.
- **Microphone**: tap it and speak in the language of the keys, until you tap again or are silent for 30 seconds. Or hold it while you speak. The first
  tap downloads the speech model (35 MB); after that it works offline.
- **Clipboard**: tap it for what you copied, hold it for snippets: text that one tap types, with Esc, Tab and Enter, too.
- **⚙**: theme, height, transparency, number row, languages, a keyboard that floats over the app, and more *Space between keys* if you often hit the
  wrong letter.

## What does not work

- No word suggestions, autocorrect, swipe typing or emoji.
- Only the app in front gets the keys: Win+E or Alt+Tab do nothing by themselves.
- A key cannot be held down for a game.
- No voice typing in password fields.
- Not every key has been tested on a real device yet.

## How it compares

- **[Gboard](https://play.google.com/store/apps/details?id=com.google.android.inputmethod.latin)** has suggestions, autocorrect, emoji and far more
  languages. If you do not miss the PC keys, it is the better choice.
- **[Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard)** has Ctrl, too, and far more layouts. Its Esc, Tab and arrows are swipes on
  other keys, and its voice typing needs another app.

## Privacy

What you type and say is not stored, logged or sent. There are no ads and no analytics.

- **Stored on the device**: only your settings, snippets and the speech model.
- **Copied texts** stay in memory until Android closes the app. What password managers mark as secret is left out.
- **Microphone**: only while you use voice typing.
- **Internet**: only to download the speech model, from Telegram's page on Hugging Face. The keys themselves cannot reach the network.
- **Vibration**: you can switch it off.

## Build from source

In [Termux](https://termux.dev), on the device itself:

```sh
./build.sh      # makes PC-Keyboard.apk
./install.sh    # installs it over adb
```

On Linux: `bash build.sh`. [CONTRIBUTING.md](CONTRIBUTING.md) lists what has to be installed.

## About the code

PC Keyboard is made with plain Java, one web page for the keys and [tinyasr](https://github.com/dkaraush/tinyasr), a small library that runs the
speech model, with no heavy frameworks on top. The whole app is about 1 MB.

## Contributing

[Bug reports](https://github.com/asidko/pc-keyboard/issues/new?template=bug_report.md) and pull requests are welcome, and good changes will gladly be
merged. Reports from other devices help most. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Related

- [TG Saver](https://github.com/asidko/tgsaver): share anything straight to your Telegram Saved Messages.
- [SSH Saver](https://github.com/asidko/sshsaver): share anything straight to your own SSH machine.

## Credits and licences

**Based on the Oh My Term keyboard, from [PocketNT](https://github.com/everettjf/PocketNT)** (revision fab43f1c): GPL v3, with
[additional terms](https://github.com/everettjf/PocketNT/blob/fab43f1c/ADDITIONAL-TERMS.md) for PocketNT's name and icon. The keyboard's author
[contributed it](https://github.com/everettjf/PocketNT/pull/531) under that licence. This is a changed version, not made, checked or supported by the
authors of either.

- [TinyASR](https://huggingface.co/TelegramMessenger/TinyASR), the speech model by Telegram, and [tinyasr](https://github.com/dkaraush/tinyasr), the
  library that runs it: Apache License 2.0
- [Silero VAD](https://github.com/snakers4/silero-vad), which tells speech from silence: MIT

PC Keyboard is not affiliated with Telegram or Google.

## Licence

GNU GPL, version 3: see [LICENSE](LICENSE). No warranty.
