# TRUTH & CHAOS — Android starter

A clean Android project for an offline-first party game using Kotlin and Jetpack Compose.

## Included in this starter
- Offline player setup (2–20), category selection, bottle-spin animation, random player selection
- Truth, Dare and Chaos cards, pass/skip and score
- Neon dark UI, home, setup, gameplay, online, friends, messages and settings screens
- Optional separate 18+ mode toggle (content is not yet populated)
- Supabase database schema foundation for profiles, friend requests, messaging, private rooms and room events
- GitHub Actions debug APK workflow

## Build APK (phone-friendly)
1. Upload the contents of this ZIP to your empty GitHub repository, preserving paths.
2. Open repository **Actions** → **Build Truth & Chaos APK** → **Run workflow**.
3. Download artifact `truth-and-chaos-debug-apk`, extract it and install `app-debug.apk`.

No Gradle or npm install is required in Termux.

## Online features status
Online screens are currently UI scaffolding. They are **not live multiplayer yet**. Before activating them, create a Supabase project and run `supabase/migrations/001_initial_schema.sql`, then implement secure authentication, friend/chat operations, room RPCs and realtime game-state validation. Do not place Supabase service-role keys in the Android app. The SQL is a starting schema and must be security-reviewed before deployment.

## Play-safety design
Players may pass without penalty. Avoid dangerous, illegal, humiliating, non-consensual or privacy-invasive dares. The optional mature mode must remain adults-only, separately opted into by all participants, and should never be mixed into standard content.


## 2026.3 build correction
- Removed a duplicate `GameFeedback.tone` property declaration that caused Kotlin compilation to fail.
- Kept the existing application ID (`com.truthandchaos`) and the existing offline/online game source.
- Increased version code to 4 for upgrade ordering.
- Set minimum Android version to API 23 (Android 6.0+) to broaden device compatibility.
- Android compatibility still depends on the device meeting the Android API and hardware requirements; no APK can be guaranteed to install on every Android device.


## Install troubleshooting (2026.4)
- The artifact downloads from GitHub as a .zip: extract it first, then install `app-debug.apk`.
- Builds are now signed with a fixed key (`app/debug.keystore`). Builds made before this change used a different random key each time, so Android refuses to update them ("App not installed"). **Uninstall any older Truth & Chaos once**, then install this build. Future builds will update normally.
- Allow "Install unknown apps" for your browser/files app, and choose "Install anyway" if Play Protect warns about a debug app.
- Sound setup can no longer crash the app on launch if a device's audio fails to initialise.
