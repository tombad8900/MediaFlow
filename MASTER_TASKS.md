# MediaFlow — Master Tasks

## Current project status
- Status: جاري
- Current phase: Phase 4 — Discovery engine
- Repository: https://github.com/tombad8900/MediaFlow
- Active branch: main

## Completed phase

### Phase 1 — Android foundation
- Status: مكتملة
- Done: Private GitHub repository and project specification created; Kotlin/Jetpack Compose Android scaffold committed; Gradle Wrapper generated successfully in the Termux working copy; debug APK built, installed, and launched successfully on the user's Android/Termux environment.
- Build evidence: Initial scaffold build reported `BUILD SUCCESSFUL in 4m 44s`; updated UI build reported `BUILD SUCCESSFUL in 1m 29s`.
- Environment adjustment: Gradle JVM heap was reduced to 768 MB in the user's global Gradle settings and local working-copy `gradle.properties` to avoid Termux interruptions. The global setting is outside this repository and was not committed.
- Complete: Yes.

## Completed implementation tasks

### Task: First library-first Arabic Compose interface
- Status: مكتملة
- Requirement: Replace the temporary centered welcome screen with the first MediaFlow application shell, using the approved visual identity, Arabic RTL, and bottom navigation.
- Done: Added the MediaFlow wordmark with no tagline; library search field and movie/series filter chips; empty-library state with navigation to Sources; bottom navigation for Library, Sources, and Settings; initial Sources and Settings screens. Commit: `aef094c7a25ca9a26accc218c110a575b5ab3b24`.
- Verification: User pulled the update, reported `BUILD SUCCESSFUL in 1m 29s`, installed/opened the APK, and approved the appearance.
- Failures: None reported.
- Complete: Yes.

### Task: Room-backed website source management
- Status: مكتملة — build and primary device interactions verified
- Requirement: Connect the Sources screen to Room and support adding, editing, enabling/disabling, and deleting multiple website sources. Validate source names and HTTP/HTTPS URLs, prevent duplicate URLs, and preserve titles that are still linked to another source.
- Done: Added DAO lookup by URL; repository methods to observe, save, enable/disable, and delete sources; replaced the placeholder Sources screen with a Room-backed Arabic RTL management screen. Added URL validation, duplicate handling, edit dialog, enable switch, and delete confirmation. Commits: `bec57658df472f4d6773f3e0df243b4016401cca`, `cc703434feb57a3b911392f04fd5ace46a9e22c3`, `8fef5cb29a7bdd4b4045e3f6bb852bce1172a8d0`, `ac83e6463ae2da77ed0e5f9c9b71148ad7bccb15`.
- Verification: User pulled the latest changes and reported `BUILD SUCCESSFUL in 2m 14s`. User tested adding a website and confirmed it appeared in the list, then tested the edit, delete, and enable/disable controls. Restart persistence was not separately confirmed.
- Failures: None reported.
- Lessons: Keep source operations behind the repository; the UI observes Room through Flow. Deletion uses the existing transaction that preserves titles referenced by other sources.
- Complete: Yes for the implemented management interactions. Persistence across process restart remains a later verification item.

## Active task

### Task: Static website discovery engine foundation
- Status: جاري — repository inspection complete; implementation not started
- Requirement: Build a modular first-stage scanner for enabled website sources. It should fetch static HTML safely, discover relevant internal page links, extract available basic title metadata, normalize URLs, and record per-source scan status/history. It must not assume one universal site layout or claim all websites are supported.
- Done: Inspected the current source entity, Room DAOs/database, repository, manifest, build dependencies, project plan, and agent instructions. Confirmed Room already has scan-history fields and DAO operations, while the manifest and app dependencies do not yet include the network permission or HTTP/HTML parsing libraries.
- Test-source matrix supplied by the user: `https://my-ciima.info/`, `https://shahid.mbc.net/ar`, `https://wsflix.com/home/`, `https://akwams.org/one/`, and `https://www.egybest.co.in/`. Treat these as a cross-site compatibility test set, not as hardcoded scanner targets. Initial public-page inspection showed different discovery patterns: Shahid exposes category navigation and featured metadata in returned HTML; SFlix exposes genre/movie/series sections and title links; Akwam exposes Arabic categories plus movie and episode entries; EgyBest's returned page requires JavaScript; my-ciima.info was not accessible to the inspection tool, which does not establish that it is offline. These observations are preliminary and must be rechecked from the Android app during implementation.
- Remaining: Define scanner interfaces and conservative HTML discovery rules; add only required network permission and compatible HTTP/HTML dependencies; implement bounded fetching, same-site URL filtering, metadata extraction hooks, and persistence of scan history/results. Dynamic JavaScript/WebView support is a later stage.
- Verification: Existing source-management build succeeded. User confirmed the main source-management controls work. No scanner code has been implemented or tested yet.
- Failures: None.
- Lessons: Website structures differ; keep transport, link discovery, metadata extraction, and persistence separate. Do not add website-specific selectors without inspecting an authorized test source. Do not bypass login, CAPTCHA, DRM, or access restrictions.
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
- Never mark work complete without build or behavior evidence.
- Do not run Gradle builds after each small backend change; batch related work and verify at a meaningful milestone.

## Event log
- 2026-12-04: Created the private MediaFlow repository and committed initial documentation.
- 2026-12-04: Confirmed that all repository work is restricted to MediaFlow.
- 2026-12-04: Committed the initial Android/Compose scaffold and generated Gradle Wrapper scripts/JAR in the Termux working copy.
- 2026-12-04: Initial debug build succeeded after reducing Gradle heap to 768 MB and using one worker; user installed and opened the APK.
- 2026-12-04: Committed the library-first Arabic Compose UI; user pulled it, built successfully in 1m 29s, installed it, and approved the appearance.
- 2026-12-04: Added the initial Room persistence layer on GitHub; user pulled it and confirmed `BUILD SUCCESSFUL in 10m 35s`. Compilation is verified; runtime database behavior remains subject to functional tests.
- 2026-12-04: Implemented Room-backed website source management on GitHub. User pulled the changes, confirmed `BUILD SUCCESSFUL in 2m 14s`, and tested add/edit/delete/enable/disable interactions successfully.
- 2026-12-04: Began Phase 4 planning for the static website discovery engine; inspected existing data, DAO, manifest, and dependency structure. No scanner implementation committed yet.
