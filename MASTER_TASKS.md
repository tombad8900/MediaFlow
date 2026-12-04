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

### Task: Room-backed website source management
- Status: جاري — implementation committed; build and device behavior pending
- Requirement: Connect the Sources screen to Room and support adding, editing, enabling/disabling, and deleting multiple website sources. Validate source names and HTTP/HTTPS URLs, prevent duplicate URLs, and preserve titles that are still linked to another source.
- Done: Added DAO lookup by URL; added repository methods to observe, save, enable/disable, and delete sources; replaced the placeholder Sources screen with a Room-backed Arabic RTL management screen. Added URL validation, duplicate handling, edit dialog, enable switch, and delete confirmation. Commits: `bec57658df472f4d6773f3e0df243b4016401cca`, `cc703434feb57a3b911392f04fd5ace46a9e22c3`, `8fef5cb29a7bdd4b4045e3f6bb852bce1172a8d0`, `ac83e6463ae2da77ed0e5f9c9b71148ad7bccb15`.
- Remaining: Pull the latest changes, run one consolidated debug build, then install and verify add/edit/enable-disable/delete and persistence on the phone. Do not build between individual backend edits.
- Verification: GitHub commits completed. No new build or runtime test has been run for this source-management implementation yet.
- Failures: None reported.
- Lessons: Keep source operations behind the repository; the UI observes Room through Flow. Deletion uses the existing transaction that preserves titles referenced by other sources.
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
- 2026-12-04: Added the initial Room persistence layer on GitHub; user pulled it and confirmed `BUILD SUCCESSFUL in 10m 35s`. Compilation is verified; runtime database behavior remains pending.
- 2026-12-04: Implemented Room-backed website source management on GitHub: source lookup/save/update/enable/disable/delete, URL validation, duplicate prevention, and Arabic source list/editor/delete confirmation. Build and phone behavior verification are pending.
