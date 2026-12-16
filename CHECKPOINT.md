# Checkpoints

Newest first. The full plan lives in the project doc "imud mobile: dokumen proyek".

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
