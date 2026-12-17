# imud: notes for agents

- **`main` is the Android app** (Kotlin, Jetpack Compose, package `dev.pambudi.imud`). This is the project; work here.
- **`legacy-web` is the old Next.js web app** (reads an Instagram export ZIP in the browser). It is retired: do not work on it unless Master asks for the web version by name.
- `mobile` is a stale copy of `main` left from before the swap; never work on it.
- `CHECKPOINT.md` is the hand-off log, newest first. Read its top entry before starting.

## Layout

- `app/src/main/java/dev/pambudi/imud/engine/`: the snapshot engine. `IgEngine.kt` (fetch logic, retries, cursors), `Transport.kt` (WebView and native requests), `SnapshotService.kt` (foreground service, watchdog, recovery), `FetchConfig.kt` (settings to knobs). Scroll mode: `WebScroller.kt` (method A, web), `AppScrollService.kt` (method B, Accessibility on the IG app), `ScrollCapture.kt` (state and saving); the App API engine is `NativeTransport(asApp = true)` (method C).
- `data/`: SQLite (`Db.kt`), settings (`Prefs.kt`), lists and accounts.
- `log/AppLog.kt`: on-phone log shown in Settings, Activity log.
- `ui/`: Compose screens. Strings live in `res/values` (English) and `res/values-in` (Indonesian); add both.
- `app/src/test/`: JVM unit tests for the engine against a fake Instagram.

## Build and release

- No Android SDK in cloud sessions: CI is the compiler. Push to `main` runs `testDebugUnitTest` and `assembleRelease`, and publishes a `build-N` release.
- Named release: dispatch `.github/workflows/build.yml` on `main` with input `version=vX.Y.Z`. Never push tags.
- Commits follow Conventional Commits (`feat(fetch): …`, `fix(snapshot): …`).
