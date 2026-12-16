# Checkpoints

Newest first. The full plan lives in the project doc "imud mobile: dokumen proyek".

## 2026-12-16 · Iteration 0, checkpoint 2: Instagram sign-in

- **Built:** sign-in through a full-screen WebView on instagram.com (StreakTok's WebView setup: MATCH_PARENT layout, `resumeTimers()`, app links blocked). The session is the WebView's own `sessionid` cookie, kept on the phone; Home shows the signed-in user ID and a Sign out button.
- **CI:** first run on this commit.
- **Test on the phone:** sign in as gilang.wib, close and reopen the app (still signed in), sign out.
- **Next:** checkpoint 3, pull the followers and following lists with `ig_fetch.js` on a debug screen.

## 2026-12-16 · Iteration 0, checkpoint 1: project skeleton

- **Built:** empty Compose app `dev.pambudi.imud` (min Android 8.0, target 36) with the StreakTok theme (dynamic colour, violet fallback, Figtree), the original imud logo redrawn as a vector (adaptive launcher icon with monochrome layer, in-app logo), a placeholder home screen, and a GitHub Actions workflow that builds a signed release APK on every push to `mobile`.
- **CI:** run 49756527620 green, APK 0.1.0 installed on Master's phone: logo, Figtree and dark mode render correctly.
- **Decisions with Master:** orphan `mobile` branch treated as a new repo; one commit per checkpoint; tags `v1.0.0` with no prefix; at v1.0.0 the web app moves to `legacy-web` and `mobile` becomes `main`.
- **Open doubts:** the launcher vector is traced from `public/logo.png` of the web app and may need tidying in iteration 1.
- **Next:** checkpoint 2, Instagram login in a WebView with the session kept on the phone.
