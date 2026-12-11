# Tsibec-kacha

A tiny Android scratchpad with a jelly button. Type anything, tap the jelly, and the whole text is copied to the clipboard and the box is cleared — if your phone shares its clipboard with your computer, the text is already there. Written in pure Java with the Android SDK command-line tools (`aapt2` → `javac` → `d8` → `zipalign` → `apksigner`): no Gradle, no AndroidX, no network permission.

![Kacha at night with text typed, after a cut (a new star), by day, the notebook, and the settings sheet](docs/screenshot.png)

**Download:** [Kacha APK](https://github.com/czynk5tcn2-afk/Tsibec-kacha/releases/latest) for Android 8.0+. The app is called 打哈 on your home screen; its interface is in Chinese.

中文：安卓剪贴板小本子。打完字点一下果冻「咔嚓」，全文复制并清空；手机开了跨设备剪贴板的话，电脑上直接就能粘贴。还能把随笔存进「本子」。从上面下载 APK，安卓 8 以上能装。

## Features

- **One-tap cut**: the jelly button copies everything and clears the box, with a 5-second undo. Long-press copies without clearing.
- **A jelly with moods**: it sleeps when the box is empty, opens its eyes when you type, squints while pressed and smiles after a cut. Each cut adds a star to the night sky (or a candy to the hill by day); the count resets at 5 a.m.
- **Four flavors**: mint, strawberry, lemon and grape, each with its own day and night scenery.
- **Notebook**: save drafts as notes, sort them into colored folders, pin, search, a 30-day trash, and export everything as a zip.
- **Recent cuts**: the last 20 cuts, tap one to copy it again, optionally cleared after 24 hours.
- **Small comforts**: auto-saved draft, character count, font size, Enter-to-cut (off by default), dimmed screen while open, keep screen on, haptic tick, and a Quick Settings tile.

## Privacy

The app asks only for the vibration permission. It has no network access, keeps notes in its own private storage (`files/notes/`), and its logs record only tap positions and text lengths, never what you type. `tools/check.sh` enforces the logging rule.

## Build

Requirements: JDK 17 and the Android SDK with `platforms/android-34` and a recent `build-tools` (`ANDROID_HOME`, or `~/Library/Android/sdk` on macOS).

```bash
bash tools/check.sh                              # log-privacy check, compile check, unit tests
pip install fonttools && python3 tools/subset_font.py   # optional: bundle the button font
bash build.sh                                    # build/kacha-<VERSION>.apk
```

Without signing variables `build.sh` signs with a throwaway debug key. To sign with your own PKCS12 keystore (alias `kacha`):

```bash
KS_B64="$(base64 < your.p12)" KS_PASS=yourpass bash build.sh
```

Releases are built by the **Release APK** workflow in GitHub Actions.

## License

[MIT](LICENSE). The button font is ZCOOL KuaiLe, licensed under the SIL Open Font License 1.1; `tools/subset_font.py` downloads it and keeps only the characters the app uses.
