# Checkpoints

Newest first. The full plan lives in the project doc "imud mobile: dokumen proyek".

## 2026-12-17 · v1.0.3: Scroll mode (web and Instagram app) and the App API engine

- **Master's ask:** a method that works "as if I scroll" but fast, for hundreds or thousands of followers; try every way. Master tests on the spare account @bakekok.cukurukuk first and uses @gilang.wib only once a method proves right. Master also noticed the old log only shows URLs: right, the engine never scrolled, it asked the API page by page.
- **Built, Settings, Data fetching, Scroll mode (experiment)** (`ui/ScrollScreen.kt`, results in `engine/ScrollCapture.kt`, saved as ordinary snapshots with source `scroll_web` / `scroll_app`, also when stopped early):
  - **A. Scroll the web** (`engine/WebScroller.kt`): a visible WebView opens instagram.com/<user>/, taps Followers (then Following) and scrolls the biggest scrollable box to the bottom every 1.3–2.6 s. A fetch/XHR hook (document-start script via androidx.webkit, plus after each page load) copies Instagram's own answers for `friendships/<id>/(followers|following)` and graphql `edge_followed_by`/`edge_follow`. The log lists every page the site asked for with its `max_id` and says when the site asked for the same cursor twice (proof the repeat is on Instagram's side). Names in the DOM are a backup only while no answer was copied. Stops at the profile count, at the end of the list, or after 12 scrolls with nothing new. Counts toward the hourly cap.
  - **B. Scroll the Instagram app** (`engine/AppScrollService.kt`, `res/xml/app_scroll_service.xml`): an Accessibility service limited to `com.instagram.android`. imud opens the profile in the IG app, the service taps the count (view ids `row_profile_header_followers_container` etc., else the smallest clickable with a number and the word followers/pengikut, following/mengikuti), reads usernames (`follow_list_username`, else first username-looking text per row), scrolls the list (ACTION_SCROLL_FORWARD, else a finger swipe) every 0.9–1.7 s, stops at "Suggested for you", the profile count or 8 swipes with nothing new, then switches to the Following tab and finally returns to imud. When it cannot find something, it logs the view ids and texts on screen, so the next fix can use the real ids. Usernames are mapped to ids from earlier snapshots (`Db.knownByUsername`), unknown ones get `u:<username>`. Android 13+ may block turning it on for a sideloaded app: App info, ⋮, Allow restricted settings (the screen says so).
  - **C. App API engine** (Fetch settings, Request engine, App API): `NativeTransport(asApp = true)` sends every `/api/v1/` call to i.instagram.com with an Instagram Android user agent, app id 567067343352427 (web_profile_info keeps the web id), a rank_token, and pages of 200; profile source forced to the JSON API. Most likely to be noticed; labelled as an experiment.
- **Tests:** 22 engine tests + 4 new (`ScrollParseTest`: request kind and cursor, friendships page, graphql edges, app engine config).
- **Not tested on a real phone:** all three. The IG app view ids are a guess from public knowledge and change between IG versions; the log dump is the fallback.
- **What would prove a server-side limit:** web scroll log showing "asked for the same followers page more than once" and the count stalling near the same number as the API engine.
- **Release:** v1.0.3 dispatched on `main`.

## 2026-12-17 · v1.0.2: smarter gap search and an auto brake

- **Master's log (v1.0.1, 08:10 to 09:04):** the repeat detection worked (paging stopped at 225 in 1.5 min, search brought it to 428). But the search always did exactly 38 single letters: a search answers at most ~25 accounts and never says has_more, so full letters were never split. Following search found 0 new in 38 searches every time (the 23 missing are likely hidden or deactivated). Fill in repeated the same 38 letters for nothing. 454 requests in one hour from a brand-new spare account; Master was logged out soon after (the logout itself is not in the log).
- **Built:** gap search splits a full answer (20+ accounts) one letter deeper, breadth first, with a budget per list per run (Search depth: Light 40, Normal 80, Deep 160 and 3 letters; default Light). Tried prefixes are kept per snapshot and list (`Prefs.searched`), so Fill in goes on instead of repeating. Search stops after 8 searches with nobody new. Auto brake: at most N requests in any 60 minutes, counted across runs (`RequestBudget`, `Prefs.requestTimes`; 100/200/400/off, default 200), a run over it waits (phase cooldown) instead of failing; and an optional minimum time between new snapshots (off/1/6/24 h, default off) that disables the buttons on Home and shows when the next one can start.
- **Tests:** 22 engine tests (new: split full answers, stop useless search, continue from tried prefixes, hourly cap waits, budget window).
- **Release:** v1.0.2 dispatched on `main`.

## 2026-12-17 · v1.0.1: Instagram repeating other accounts' followers

- **Master's log (v1.0.0, signed in as @bakekok.cukurukuk, checking @gilang.wib):** every request 200, no 429 with WebView, but the followers cursor of another account went back and around (25, 43 … 100, 48, 57 … 278, 221 … 246, 52 …), so paging read the same users again for ~130 pages and ended near 448/682. Following was fine (652/675). Signed in as @gilang.wib itself, the list came complete before (683/684).
- **Also seen:** `web_profile_info` answers 404 (HTML) from the WebView every time; the native engine got 429 on its very first request.
- **Fixed:** paging stops when the last 4 pages bring under 15% new users (log line "Instagram is repeating this list"), then the gap search runs; the snapshot gets `error_code = repeating` (status stays done) and Result explains it and tells to sign in as that account for a full list. Profile source Auto now reads the profile page first and the API only as fallback. The Native engine hint says Instagram tends to answer it with 429.
- **Tests:** 17 engine tests (new: repeating list, profile page first, API fallback).
- **Release:** v1.0.1 dispatched on `main`.

## 2026-12-17 · Resilient fetch engine, main swap, v1.0.0

- **Problem from Master:** snapshots got stuck (often at the start) and failed on any short drop in the connection.
- **Causes found:** fetch() had no timeout, so a dropped connection could hang forever; nothing watched a run after the page loaded; a WebView renderer killed in the background was not handled; any network error failed the run at once (no retry); 5xx and a web page instead of JSON counted as signed out; Fill in skipped paging and only did prefix search; `cursor_followers` and `cursor_following` were never written.
- **Built:** the fetch logic moved from `assets/ig_fetch.js` (deleted) to Kotlin, `engine/IgEngine.kt`: 30 s timeout per request, retries with backoff (5 s doubling to 60 s, ±20%), pause while offline (NetworkCallback) for up to 15 min, 429 rests with adaptive pace, cursor saved after every page and used by recovery and Fill in, a rejected cursor reads from the top. `engine/Transport.kt`: WebView engine (default, fetch with AbortController plus a Kotlin timeout, renderer death rebuilds the WebView) and a native engine (HttpURLConnection with the WebView cookies, experimental). `SnapshotService` runs it in coroutines with a watchdog (no sign of life for 3 min = stuck) and up to 3 automatic recoveries from the saved cursor. Profile from `web_profile_info` with the profile page as fallback. An account that follows nobody now counts as complete.
- **Settings and log:** Settings, Data fetching: Fetch settings (engine, profile source, gap search, pace, page size 12/25/50, adaptive pace, rest and rests, timeout, retries, offline wait, auto recover, verbose log, reset) and Activity log (`log/AppLog.kt`, rotating 2 × 512 KB file; copy, share, clear, filter to one snapshot from Result, menu, View log). Uncaught crashes are logged. The Fetch test screen now runs the same engine with the current settings.
- **Tests:** `app/src/test/.../IgEngineTest.kt`, 15 JVM tests on a fake Instagram (paging, retries, 5xx, retry limit, 429 rest and limit, cursor resume, rejected cursor, login page, HTML instead of JSON, profile fallback, offline wait and limit, gap search, helpers). CI runs `testDebugUnitTest` before the build (AGP 9 has no release unit test task).
- **CI:** run 49944625020 green on the `mobile` branch.
- **Branches:** the web app (old `main`, 13fff9f) is on `legacy-web`; `main` now holds the Android app. `mobile` is a stale copy of `main` (this session could not delete branches): Master can delete it on GitHub. `CLAUDE.md` says so for other agents. Push to `main` only builds `main` now.
- **Release:** v1.0.0 dispatched on `main`.
- **Not tested on a real phone or real Instagram:** the native engine, the `web_profile_info` profile source and the X-ASBD-ID header. If the native engine or the API profile fail, the log will say so; switch back to WebView or Page in Fetch settings.
- **Test on the phone:** start a snapshot, switch WiFi off for a minute mid-run (Home shows "Waiting for the internet"), switch it back on: the run goes on. Then Settings, Activity log shows every request and the retry lines.

## 2026-12-16 · Before the v1.0.0 release (handoff)

- **First real run:** followers 683 / 684 with Master's own session on the phone, well past the ~500 cap of the web version. Following stayed at 0 / 675 because the gap search kept hunting for 1 missing follower (fixed in 579ff60).
- **Fixed today:** dark mode text (no Surface, so text fell back to black), JS pauses moved to a Kotlin timer (hidden WebView throttles setTimeout), own-account snapshot no longer loops on the users/info 429 (it uses the saved username), gap search only below 98% and capped at 80 searches, 98% rounds up (2 of 3 was counted complete).
- **CI:** build 10 (c3ddde1) green; run 49777387831 on 1c2157a was still running at handoff.
- **Decisions with Master:** release v1.0.0 now, together with the branch swap: copy the current web `main` (13fff9f) to a new `legacy-web` branch, make `main` point at `mobile`, then dispatch build.yml on `main` with `version=v1.0.0` (CI creates the tag; never push tags). The README already says `legacy-web` and the badge points at `main`.
- **Open bug from Master:** Settings, profile row shows `@<user id>` instead of the username. The username is only known after a snapshot of the own profile (Prefs.username); before c3ddde1 it was never saved. Check after build 10+ whether it fills in; if not, save the username at login or fetch it once from the profile page.
- **Still to do:** release + branch swap; Master tests the in-app update from v1.0.0 to the next release; doc section 9 and the storage note (SQLite instead of Room); page size 12 stays until Master decides.

## 2026-12-16 · Iterations 2 to 5: lists, history, schedule, settings

- **Built (iterations 2 and 3, subagent A):** check another account (sheet with username or link), Fill in from saved ids, Changes tab, History with filters, swipe to archive and delete, open in Instagram, CSV export through the share sheet, exceptions, A to Z sort, Coil 3.6.3 avatars.
- **Built (iterations 4 and 5, subagent B):** onboarding, daily or weekly schedule with exact alarms, network retry and reboot re-arm, change and failure notifications, account switching and sign out, theme, language (Android 13+), navbar style and tab order, data per account, in-app updater from GitHub Releases.
- **CI:** first run on the merge.
- **Test on the phone:** see the short test list Claudia gave Master.
- **Open doubts:** Fill in uses prefix search, not saved cursors; "not found" and "private" show as a failed snapshot, not inline in the sheet; data size per account is an estimate; skeleton rows and count-up animations are not done.
- **Next:** Master tests, then the v1.0.0 release and the branch swap.

## 2026-12-16 · Iteration 1: core snapshot

- **Built:** SQLite database (same tables as the doc's Room plan, built on Android's own SQLite so CI needs no extra compiler plugin), a `dataSync` foreground service that runs `ig_fetch.js` in a hidden WebView and writes every page to the database, a progress notification with Cancel, the four-tab pager with the Sheesh pill navbar, Home (latest snapshot card, progress card, live feed of accounts just found), Result (not following back, fans, mutuals, search, copy) and a first History list. `ig_fetch.js` now finds the signed-in username from the user ID.
- **Decisions with Master:** finish everything up to v1.0.0 without stopping, commit and push each checkpoint without asking, split iterations 2 to 5 over two subagents, stop before the release. Live feed of found accounts added at Master's request.
- **CI:** first run on this commit.
- **Test on the phone:** tap New snapshot, lock the phone for 10 minutes, unlock: the snapshot finished, and Result shows three lists that match Instagram.
- **Open doubts:** avatars are initials until Coil is added; the username lookup from the user ID is untested against real Instagram.
- **Next:** iterations 2 to 5.

## 2026-12-16 · Icon size fix

- **Built:** the launcher and themed icon were too large on the phone (edges almost touching the circle). Scaled down to size B, picked by Master from a preview cropped like the launcher.
- **CI:** first run on this commit.

## 2026-12-16 · Iteration 0, checkpoint 3: list fetch test

- **Built:** `assets/ig_fetch.js`, the web app's fetch logic ported to run inside an Instagram WebView (profile page, 12-per-page followers and following, 2.5 to 4 s pauses, 72 s rest on 429 up to 3 times, prefix search to fill gaps, complete at 98%), checked with a node test on mocked responses. A Fetch test screen runs it for a typed username with a log, live counts and the final result. New icon: the magnifier is gone, only the three people remain.
- **CI:** run 49760890728 green.
- **Test on the phone:** run Fetch test for gilang.wib with the screen open; compare fetched counts with the profile. Pass = at least 98% of both lists, no 429.
- **Open doubts:** real Instagram responses were never tested (only mocks); an account that follows nobody never counts as complete.
- **Next:** depends on the result. Complete: iteration 1 (Room, snapshot service, Home, Result). Stuck near 500: decide with Master before building UI.

## 2026-12-16 · Iteration 0, checkpoint 2: Instagram sign-in

- **Built:** sign-in through a full-screen WebView on instagram.com (StreakTok's WebView setup: MATCH_PARENT layout, `resumeTimers()`, app links blocked). The session is the WebView's own `sessionid` cookie, kept on the phone; Home shows the signed-in user ID and a Sign out button.
- **CI:** run 49760294012 green.
- **Test on the phone:** sign in as gilang.wib, close and reopen the app (still signed in), sign out.
- **Next:** checkpoint 3, pull the followers and following lists with `ig_fetch.js` on a debug screen.

## 2026-12-16 · Iteration 0, checkpoint 1: project skeleton

- **Built:** empty Compose app `dev.pambudi.imud` (min Android 8.0, target 36) with the StreakTok theme (dynamic colour, violet fallback, Figtree), the original imud logo redrawn as a vector (adaptive launcher icon with monochrome layer, in-app logo), a placeholder home screen, and a GitHub Actions workflow that builds a signed release APK on every push to `mobile`.
- **CI:** run 49756527620 green, APK 0.1.0 installed on Master's phone: logo, Figtree and dark mode render correctly.
- **Decisions with Master:** orphan `mobile` branch treated as a new repo; one commit per checkpoint; tags `v1.0.0` with no prefix; at v1.0.0 the web app moves to `legacy-web` and `mobile` becomes `main`.
- **Open doubts:** the launcher vector is traced from `public/logo.png` of the web app and may need tidying in iteration 1.
- **Next:** checkpoint 2, Instagram login in a WebView with the session kept on the phone.
