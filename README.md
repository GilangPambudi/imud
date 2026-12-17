<div align="center">

# imud

**An Android app that shows who doesn't follow you back on Instagram, straight from your phone.**

[![Build](https://img.shields.io/github/actions/workflow/status/GilangPambudi/imud/build.yml?branch=main&style=flat-square&label=Build)](https://github.com/GilangPambudi/imud/actions/workflows/build.yml)
![Android 8+](https://img.shields.io/badge/Android-8%2B%20(API%2026)-1B7F5C?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

[Features](#features) · [Install](#install) · [How it works](#how-it-works) · [Build](#build) · [Privacy](#privacy)

</div>

---

A personal tool: private, sideloaded and used on one phone. Not affiliated with Instagram or Meta.

The earlier web version of imud lives on the [`legacy-web`](https://github.com/GilangPambudi/imud/tree/legacy-web) branch.

## Install

Download the APK from the [latest release](https://github.com/GilangPambudi/imud/releases/latest) and open it on the phone. Later versions install from Settings, Check for updates.

## Features

- **One-tap snapshot** of your own account that keeps running with the screen off, with progress in a notification and a live feed of the accounts found.
- **Survives a bad connection**: every request has a timeout and is retried with backoff, the run pauses while the phone is offline and goes on when it is back, a stuck run is detected and recovered, and the position in each list is saved after every page, so Fill in continues where it stopped.
- **Scroll mode (experiment)**: take a snapshot by scrolling the lists like a person, either instagram.com inside imud or the Instagram app itself through Accessibility.
- **Fetch settings** for every knob (request engine, profile source, pace, page size, timeouts, retries, rests) and an **activity log** that shows what each snapshot did and why it failed.
- **Three lists**: not following back, fans and mutuals, with search, A to Z sort, copy, and open in the Instagram app.
- **Changes** since the last complete snapshot: who unfollowed you, new followers, and who you followed or unfollowed.
- **Other accounts**: check any public account, or a private one you follow, by username or profile link.
- **History** per account with filters, swipe to archive (with undo) and delete. Fill in an incomplete snapshot without starting over.
- **Exceptions** to hide celebrities or brands from your results, and **CSV export** of any list.
- **Scheduled snapshots**, daily or weekly. They wait for the network and survive reboots and app updates, with a notification when someone unfollows you.
- **Several Instagram accounts** on one phone, sign out with or without deleting their snapshots, and data size per account.
- Light, dark or system theme with wallpaper colours, English or Bahasa Indonesia, a choice of navigation bar style and tab order, and **in-app updates** from GitHub Releases with a SHA-256 check.

## How it works

You sign in to Instagram inside the app. imud then reads your followers and following lists through that session, on your phone's own connection, saves them as a snapshot on the phone, and compares them: who doesn't follow you back, who you don't follow back, and mutuals. It only reads; it never follows, unfollows or posts.

Under the hood, a foreground service runs `IgEngine` (`engine/IgEngine.kt`): it reads the profile, pages through `friendships/<id>/followers` and `following`, and fills a list that ends short of 98% with a search by username prefix. Requests go through a `Transport` (`engine/Transport.kt`): a hidden Instagram WebView (default), the app's own HTTP client with the same cookies, or (experiment) the Instagram Android app's API on i.instagram.com. Scroll mode does not call the API itself: `engine/WebScroller.kt` scrolls instagram.com in a visible WebView and copies the answers the site loads, and `engine/AppScrollService.kt` (an Accessibility service) scrolls the Instagram app and reads the usernames on screen; both save through `engine/ScrollCapture.kt`. Logs are written to the phone (`log/AppLog.kt`) and shown in Settings, Activity log.

## Build

Every push to `main` runs the unit tests and builds a signed APK in [GitHub Actions](https://github.com/GilangPambudi/imud/actions/workflows/build.yml). A release is made by dispatching that workflow on `main` with a `version` input such as `v1.0.1`; the workflow creates the tag, so tags are never pushed by hand.

To build locally you need JDK 21 and the Android SDK (compileSdk 37):

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Privacy

There is no server. The Instagram session and every snapshot stay on the phone, and the app is excluded from Android cloud backup and device transfer.

## License

[MIT](LICENSE). Figtree is licensed under the [SIL Open Font License](app/src/main/assets/figtree_OFL.txt).
