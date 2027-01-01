# Contributing

Bug reports and pull requests are welcome. For a bug, the [form](.github/ISSUE_TEMPLATE/bug_report.md) asks for what is needed. Reports from other
devices help most. For a larger change, please open an issue first.

## Build

In Termux, `./build.sh` makes `PC-Keyboard.apk` and `./install.sh` installs it over adb. You need `aapt2`, `d8`, `apksigner`, `zipalign`, `zip`, `adb`,
a JDK (17 or newer), `rust`, `clang` and `lld`, and an `android.jar` of platform 37.2, which the variable `ANDROID_JAR` names.

On Linux (x86-64) start it with `bash build.sh`. You need the Android SDK (platform 37.2, and build-tools 37 on the `PATH`) at `ANDROID_HOME`, the NDK at
`ANDROID_NDK_HOME`, a JDK, `zip` and `rustup`. In `native`, `rustup toolchain install` fetches the right Rust.

Without a key of your own the APK gets a throwaway one. Android does not install it over a released copy: uninstall that first.

## Tests

Every push and every release runs `test/emulator.sh` on emulators with Android 12 and 15: it types in a test app, turns the screen, then installs
`PC-Keyboard.apk` itself and types with that. A release is published only if all of it passes.

The whole suite, with every key, runs on a real device: `./build.sh debug`, `./build.sh test`, install both APKs, then
`python3 test/run.py FOLDER-FOR-PICTURES`. It needs a tablet on adb, its serial number in `$TMPDIR/serial`, and its screen for some minutes. A debug build lets
adb look into the page; do not keep it installed.

## Where things are

- `res/raw/omta.html`: the keyboard, one web page. Its first commit here is PocketNT's unchanged file (revision fab43f1c), so `git log -p` shows every
  change.
- `KeyboardService.java`: shows the page and gives it the object `Phone`. `Keys.java`: from Windows' key codes to Android's.
- `SettingsActivity.java`, `Slider.java`: the settings.
- `Voice.java`, `MicrophoneActivity.java`, `native/voice.c`: voice typing. `native/tinyasr` is the library
  [tinyasr](https://github.com/dkaraush/tinyasr), unchanged, revision 82df8aaa; please send changes to it there.

## Release

Raise `versionCode` and `versionName` in `AndroidManifest.xml`, write the section `## What's new in vX.Y.Z` in the README, which also goes into the
release notes, then push a tag `vX.Y.Z` that matches `versionName`. The workflow signs the APK with the secrets `KEYSTORE_BASE64` and
`KEYSTORE_PASSWORD` and publishes it.
