<div align="center">

# imud

**An Android app that shows who doesn't follow you back on Instagram, straight from your phone.**

[![Build](https://img.shields.io/github/actions/workflow/status/GilangPambudi/imud/build.yml?branch=mobile&style=flat-square&label=Build)](https://github.com/GilangPambudi/imud/actions/workflows/build.yml)
![Android 8+](https://img.shields.io/badge/Android-8%2B%20(API%2026)-1B7F5C?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

[Features](#features) · [How it works](#how-it-works) · [Build](#build) · [Privacy](#privacy)

</div>

---

A personal tool: private, sideloaded and used on one phone. Not affiliated with Instagram or Meta.

The earlier web version of imud lives in this repository's history and will move to the `legacy-web` branch.

## Features

- **One-tap snapshot** of your own account that keeps running with the screen off, with progress in a notification.
- **Live feed** of the accounts found while a snapshot runs.
- **Three lists**: not following back, fans and mutuals, with search and a copy button on every account.
- **History** of every snapshot on the phone.

## How it works

You sign in to Instagram inside the app. imud then reads your followers and following lists through that session, on your phone's own connection, saves them as a snapshot on the phone, and compares them: who doesn't follow you back, who you don't follow back, and mutuals. It only reads; it never follows, unfollows or posts.

## Build

Every push builds a signed APK in [GitHub Actions](https://github.com/GilangPambudi/imud/actions/workflows/build.yml); download it from the run's artifacts.

To build locally you need JDK 21 and the Android SDK (compileSdk 37):

```bash
./gradlew assembleDebug
```

## Privacy

There is no server. The Instagram session and every snapshot stay on the phone, and the app is excluded from Android cloud backup and device transfer.

## License

[MIT](LICENSE). Figtree is licensed under the [SIL Open Font License](app/src/main/assets/figtree_OFL.txt).
