# MediaFlow — Master Tasks

## Current project status
- Status: جاري
- Current phase: Phase 2 — Local library
- Repository: https://github.com/tombad8900/MediaFlow
- Active branch: main

## Completed phase

### Phase 1 — Android foundation
- Status: مكتملة
- Done: Private GitHub repository and project specification created; Kotlin/Jetpack Compose Android scaffold committed; Gradle Wrapper generated successfully in the Termux working copy; debug APK built, installed, and launched successfully on the user's Android/Termux environment.
- Build evidence: Initial scaffold build reported `BUILD SUCCESSFUL in 4m 44s`; updated UI build reported `BUILD SUCCESSFUL in 1m 29s`.
- Environment adjustment: Gradle JVM heap was reduced to 768 MB in the user's global Gradle settings and local working-copy `gradle.properties` to avoid Termux interruptions. The global setting is outside this repository and was not committed.
- Complete: Yes.

## Completed implementation task

### Task: First library-first Arabic Compose interface
- Status: مكتملة
- Requirement: Replace the temporary centered welcome screen with the first MediaFlow application shell, using the approved visual identity, Arabic RTL, and bottom navigation.
- Done: Added the MediaFlow wordmark with no tagline; library search field and movie/series filter chips; empty-library state with navigation to Sources; bottom navigation for Library, Sources, and Settings; initial Sources and Settings screens. Commit: `aef094c7a25ca9a26accc218c110a575b5ab3b24`.
- Verification: User pulled the update, reported `BUILD SUCCESSFUL in 1m 29s`, installed/opened the APK, and approved the appearance.
- Remaining: Connect the interface to persistent Room data; implement real website management and library content flows.
- Failures: None in the latest UI build.
- Complete: Yes.

## Active task

### Task: Establish the Room local data layer
- Status: جاري
- Requirement: Create a local Room database foundation for website sources, media titles, episodes, source-title relationships, player entries, and scan history. Keep source deletion from removing titles still referenced by another source.
- Done: Added KSP plugin 2.3.12; Room 2.8.5 runtime/compiler dependencies; six Room entities with foreign keys and indices; DAOs with Flow queries and CRUD operations; source deletion transaction that removes orphaned titles only; Room database singleton; repository boundary. Commits: `fae5809570b1e6d42050f963a031917a0e5041e5`, `3812c45e82c01efb426096a615bb698a35bc59aa`, `4cec29daf42bf493c36004e85c2ff760fc157292`, `cc9846fd844fdd07abff01ea111b181e864745f7`, `e0690230fb59bc52f5b5f75228d0a67d9bed24ce`, `8198318b9646c2ecfadae958c50147b5c448f2dd`.
- Remaining: Connect the Sources screen to the Room repository and implement real source CRUD (add, edit, enable/disable, delete). Then perform one consolidated build and test the actual source-management behavior on the phone.
- Verification: User pulled the Room changes and reported `BUILD SUCCESSFUL in 10m 35s` using `./gradlew assembleDebug --no-daemon --max-workers=1`. This confirms compilation only; Room persistence and DAO behavior have not yet been exercised on-device. No APK installation was requested or needed for this backend-only verification.
- Failures: None in the Room compilation.
- New information: Official Android documentation lists Room 2.8.5 as stable and recommends KSP for Kotlin projects. The KSP plugin was added without changing the existing Android, Kotlin, Compose, SDK, or Gradle wrapper versions.
- Lessons: The updated Compose interface and initial Room layer compile on the user's device. A build took 10m 35s, so avoid building after each backend edit. Batch related backend/UI integration work and build only at a meaningful on-device verification milestone. Use `./gradlew assembleDebug --no-daemon --max-workers=1`.
- Complete: No.

## Project rules and scope
- Avoid repeated Gradle builds for every backend edit. Batch related work and build only when a meaningful phone-side verification or functional test is ready; install the APK only when a visible UI change needs testing.
- Work only in `tombad8900/MediaFlow`. Do not inspect, fetch, clone, or modify other repositories unless the user explicitly authorizes it.
- Preserve the approved product scope in `PROJECT_MASTER_PLAN.md`.
- Do not add unrelated features, cloud accounts, paid services, AI recommendations, or social features.
- Keep the UI Arabic/RTL-ready and support English/LTR appropriately.
- Keep scanning, extraction, filtering, storage, browser, and playback logic modular.
- Do not bypass DRM, authentication, CAPTCHA, or access restrictions.
- Never commit secrets, tokens, cookies, credentials, or private backups.
- Never mark implementation complete without build or behavior evidence.

## Event log
- 2026-12-04: Created the private MediaFlow repository and committed initial documentation.
- 2026-12-04: Confirmed that all repository work is restricted to MediaFlow.
- 2026-12-04: Committed the initial Android/Compose scaffold and generated Gradle Wrapper scripts/JAR in the Termux working copy.
- 2026-12-04: Initial debug build succeeded after reducing Gradle heap to 768 MB and using one worker; user installed and opened the APK.
- 2026-12-04: Committed the library-first Arabic Compose UI; user pulled it, built successfully in 1m 29s, installed it, and approved the appearance.
- 2026-12-04: Added the initial Room persistence layer on GitHub; user pulled it and confirmed `BUILD SUCCESSFUL in 10m 35s`. Compilation is verified; runtime database behavior and Sources-screen integration remain pending.
