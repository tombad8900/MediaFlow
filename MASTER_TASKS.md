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
- Status: جاري — static crawling and listing-route classification verified on device; persistence currently blocked by a foreign-key failure
- Requirement: Build a modular first-stage scanner for enabled website sources. It should fetch static HTML safely, discover relevant internal page links, extract available basic title metadata, normalize URLs, and record per-source scan status/history. It must not assume one universal site layout or claim all websites are supported.
- Done: Inspected the current source entity, Room DAOs/database, repository, manifest, build dependencies, project plan, and agent instructions. Added a modular scanner contract, generic metadata extractor, bounded same-site HTML crawler, OkHttp/Jsoup dependencies, INTERNET permission, source scan-state updates, scan-history persistence, title/source linking, and a manual «فحص الآن» action with visible status. Added a generic route-based listing exclusion; device logs now confirm category/genre/latest/popular/upcoming listing pages return `newMedia=0` on My-Ciima and WSFlix. The crawler caps work at 35 pages, depth 2, and 1.5 MB per document; it filters non-HTML resources, tracking parameters, excluded account paths, off-site links, and off-site redirects. Commits include `2cb1b87`, `e05b46f`, `2a6a1a7`, `13e97f6`, `2228959`, `6570b44`, `bb32d99`, `4ad548a`, `5ff686d`, `f061c6a`, and `a63e624`.
- Test-source matrix supplied by the user: `https://my-ciima.info/`, `https://shahid.mbc.net/ar`, `https://wsflix.com/home/`, `https://akwams.org/one/`, and `https://www.egybest.co.in/`. Treat these as a cross-site compatibility test set, not as hardcoded scanner targets. Initial public-page inspection showed different discovery patterns: Shahid exposes category navigation and featured metadata in returned HTML; SFlix exposes genre/movie/series sections and title links; Akwam exposes Arabic categories plus movie and episode entries; EgyBest's returned page requires JavaScript; my-ciima.info was not accessible to the inspection tool, which does not establish that it is offline. These observations are preliminary and must be rechecked from the Android app during implementation.
- Remaining: Fix the Room foreign-key failure during `source_titles` persistence, then run one consolidated debug build and rescan one source to verify that discovered titles and source links commit successfully. After persistence is stable, continue the five-site compatibility matrix. Dynamic JavaScript/WebView support, normalized series/season/episode modeling, player-page discovery, and scheduled background scans remain later work.
- Verification: The first Termux build initially failed on one nullable String call; the call was fixed and the user then reported `BUILD SUCCESSFUL in 3m 23s`. `installDebug` could not create an ADB bridge because the SDK platform-tools/adb binary is not executable in this ARM64 Termux environment; the user installed the generated 17 MB APK manually. First runtime test on `https://my-ciima.info/`: scan ended after 1 page with 0 discovered works. This confirms the scan action runs, but not useful discovery. The initial UI did not expose link counts or skipped-page counts, so the exact cause is not yet known.
- Failures: Latest device logs show My-Ciima and WSFlix crawls successfully collected pages and candidate records, and the route-based exclusion prevented category/listing pages from being counted as media (`newMedia=0`). However, all three tested sources with collected candidates (WSFlix, My-Ciima page URL, and My-Ciima root) then failed inside the Room persistence transaction with `SQLiteConstraintException: FOREIGN KEY constraint failed (code 787)`. EgyBest still returns HTTP 200 with `anchors=0`; this is a separate static-HTML/JavaScript-rendering limitation. The suspected persistence defect is use of the `@Upsert` return value directly as `mediaTitleId` in `SourceTitleCrossRef`; the code has been changed to re-query the saved title by `pageUrl` and use its persisted primary key. This fix is committed but not yet built or device-verified. ADB automatic installation failed because the SDK adb executable is incompatible with Termux ARM64, so manual APK installation was used.
- Lessons: Website structures differ; keep transport, link discovery, metadata extraction, and persistence separate. The initial extractor uses Open Graph, Twitter metadata, JSON-LD type hints, and conservative URL hints. This is a baseline, not proof of broad compatibility. Do not add website-specific selectors without inspecting an authorized test source. Do not bypass login, CAPTCHA, DRM, or access restrictions.
- Complete: No.


### Task: Central diagnostic logging foundation
- Status: جاري — initial local storage, settings access, export/copy/delete, and scan lifecycle hooks implemented; build and device verification pending
- Requirement: Provide one local diagnostic timeline for application events and failures, with timestamps, severity, category, details, per-entry deletion, full clear, copy, and export. Redact sensitive values and keep a bounded history.
- Done: Added a Room diagnostic event entity and DAO; added a version 1 to 2 database migration without destructive reset; added a central privacy-aware DiagnosticLogger; exposed diagnostic operations through MediaFlowRepository; added a diagnostics screen reachable from Settings with expandable event details, copy-one/copy-all, text export through Android's document picker, individual deletion, and clear-all; logged app startup, bottom-navigation changes, website source CRUD, and the main scan lifecycle including scan summary, persistence, completion, and exceptions.
- Current limits: This is the shared logging foundation, not yet complete instrumentation of every subsystem. Future browser, ad-filter, player, backup, and background-worker code must call the same logger. Scanner now records per-page HTTP status, content type, redirect host, size rejection, and exception details; uncaught process-level crashes are not yet captured.
- Privacy/retention: Events are stored only in the local Room database; likely sensitive key/value patterns and sensitive URL query parameters are redacted; details are length-limited; the logger trims history to the latest 5000 entries and the UI displays the latest 1000.
- Verification: The central diagnostics implementation was pulled and `assembleDebug` succeeded on 2026-12-04. The user installed the APK manually and reported that scans still visited one page, skipped one page, and discovered zero titles. Exported logs showed no page-level cause, so per-page diagnostics were added. The updated diagnostics build and device behavior are pending.
- Failures: None reported yet.
- Remaining: Pull the per-page diagnostic update, build once, install manually because the Termux SDK adb binary is incompatible, verify existing database migration preserves saved websites, rescan one test source, inspect HTTP/status/skip-reason events, and then adjust the scanner based on evidence. Verify copy/export/delete/clear and incrementally instrument each future subsystem.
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
- 2026-12-04: Implemented the first modular static website scanner foundation on GitHub, including bounded HTTP crawling, generic HTML metadata extraction, Room persistence and scan history, and a manual scan control. The first build succeeded after a Kotlin nullability fix. ADB installation failed due to an incompatible SDK adb binary; the user installed the APK manually. First my-ciima test visited 1 page and discovered 0 works. Added generic link-count diagnostics and www-alias handling for the next test.
- 2026-12-04: Began the approved central diagnostics feature: Room v2 migration, local diagnostic event storage, privacy-aware redaction, Settings entry, event viewer, copy/export/delete/clear, and initial app/navigation/source/scan logging. User pulled the changes and confirmed `BUILD SUCCESSFUL in 2m 13s`; manual APK installation and runtime migration/UI verification remain pending.
- 2026-12-04: Reviewed the user's exported scan log and inspected the current scanner implementation in MediaFlow. The log proved that page skip reasons were not recorded. Added per-page HTTP status, response content type, final host/path, anchor count, metadata count, size rejection, and exception details to the central diagnostic log. The updated code has not yet been built or tested on device.

- 2026-12-04: Inspected the repeated EOFException and found a scanner read bug: Okio readByteArray(byteCount) requires exactly the requested number of bytes. Replaced it with a bounded streaming read that stops at EOF or maxDocumentBytes + 1, then checks the limit before parsing. Commit: 560f467677462725b0c2f3fbb37bba3386a8f1fa. Build/device verification pending.


- 2026-12-04: User tested the bounded-read fix on three sources. WSFlix scanned 35 pages and saved 12 records; My-Ciima scanned 35 pages and saved 32 records; EgyBest returned HTTP 200 but exposed zero anchors and zero records in static HTML. Neither WSFlix nor My-Ciima reproduced EOFException. Both successful crawls reached the configured 35-page cap with 245 queued pages remaining, so these results are partial. Review of the generic extractor found that category/listing URL slugs containing words such as Arabic "افلام" could be misclassified as individual movies. Added a generic listing-route exclusion in DefaultHtmlMetadataExtractor; commit: 669b9d504ee649afb6679a179041000b5bb8607d. This correction is not yet built or device-tested.


- 2026-12-04: User verified the listing-route exclusion on device. WSFlix listing paths (/latest-movies/, /popular-movies/, /upcoming-movies/, /tv-series/, and /genre/...) and My-Ciima /category/... pages all reported newMedia=0. My-Ciima detail/episode routes and WSFlix movie detail routes remained discoverable. However, each scan that reached persistence failed with SQLiteConstraintException: FOREIGN KEY constraint failed (code 787), so no successful save is confirmed. EgyBest remained HTTP 200 with zero anchors.
- 2026-12-04: Inspected MediaFlowRepository, MediaDaos, MediaEntities, and Room schema. Updated scan persistence to read the persisted MediaTitleEntity by pageUrl after @Upsert and use its actual primary key for SourceTitleCrossRef, instead of relying on the @Upsert return value. Commit: f32ea23b54e033929043fc391b9388369b1003c3. Build and device verification pending.
