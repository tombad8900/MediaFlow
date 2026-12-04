# MediaFlow — Master Tasks

## Current project status
- Status: جاري
- Current focus: Phase 5 — Single-title player extraction proof (Phase 4 crawl-prioritization paused)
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

### Task: Invisible automated player extraction, background batch, and user-accessible title files
- Status: جاري — the first visible WebView prototype produced player candidates on-device, but it violates the no-visible-window requirement and stores files privately; implementation is being redesigned before acceptance testing.
- Requirement: Automatically extract players for saved titles without showing any browser/dialog or requiring page interaction. Try direct HTTP/HTML inspection first; use a hidden WebView only for JavaScript-built players. Block pop-ups, off-site top-level navigation, and generic ad/tracker requests. Run all saved titles as a rate-limited background batch with pause/resume and progress. Export one JSON file per title to Downloads/MediaFlow, provide open/share access, and log the full path.
- Done: Device log from 2026-12-04 proves earlier visible-probe prototype behavior: titleId=12 saved one player; titleId=44 saved four players; titleId=2 found none. The same run created/updated 11 title files, but files were written to app-private `files/title-files`. The previous probe used an AlertDialog-hosted visible WebView, so it does not satisfy the user's automation requirement. Current code inspection confirms the dialog implementation and private file location. The existing exporter already writes title metadata, source references, episodes, and player entries as JSON.
- Done in this change: (1) replaced the visible dialog probe with HTTP-first extraction (HttpPlayerExtractor) and a hidden, never-attached WebView fallback (HiddenWebViewExtractor) that blocks pop-ups, JavaScript dialogs, off-site top-level navigation and generic ad/tracker hosts; (2) moved JSON export to public Downloads/MediaFlow via MediaStore (legacy public-Downloads fallback pre-API 29) and the acceptance log line now records titleId, candidates, savedPlayers, durationSec, method and the full file path; (3) added PlayerBatchController, a rate-limited (3s) background batch over all saved titles with pause/resume/cancel and a live progress counter in Sources; (4) local verification: 11 JVM unit tests pass (HttpPlayerExtractorTest 7/7, TitleJsonBuilderTest 4/4) and `gradle :app:assembleDebug` reports BUILD SUCCESSFUL (12.9 MB debug APK); GitHub Actions CI now runs the same tests and build on every push and uploads the APK artifact.
- Remaining, in order: (1) build and inspect device logs on the user's phone; (2) open at least one exported JSON file outside the app and verify its title, source URL, and player list; (3) complete one successful player association per each of the five supplied test sources. Crawl prioritization remains paused until the acceptance criteria are met.
- Failed / known defects: Visible WebView dialog exposed site ads and occasional blank content; the current 30–45 second WebView wait is too slow. The current title JSON is inaccessible through the user's normal file browser because it is written under app-private storage. No batch worker, pause/resume, progress counter, or per-title duration/full-path diagnostic exists. Earlier player counts are not proof of invisible extraction or public-file access.
- Lessons: Existing player rows and JSON generation do not prove the complete workflow. HTTP-first avoids unnecessary browser execution; WebView should be a hidden fallback only. Never treat a candidate count as playable-stream verification. Keep all extraction generic and site-independent; do not bypass DRM, authentication, CAPTCHA, temporary access restrictions, or click ads.
- Acceptance: For at least one title from each of the five test sources, diagnostic evidence must show at least one player saved and correctly associated, no visible extraction UI, and a per-title JSON file opened outside MediaFlow containing the title, source page URL, and player list. Each title's completion log must include titleId, candidate count, saved count, elapsed seconds, and absolute file path.
- Complete: No.

### Task: Static website discovery engine foundation
- Status: جاري — static crawling, listing-route classification, and Room persistence verified on device; crawl coverage and media relationships remain incomplete
- Requirement: Build a modular first-stage scanner for enabled website sources. It should fetch static HTML safely, discover relevant internal page links, extract available basic title metadata, normalize URLs, and record per-source scan status/history. It must not assume one universal site layout or claim all websites are supported.
- Done: Inspected the current source entity, Room DAOs/database, repository, manifest, build dependencies, project plan, and agent instructions. Added a modular scanner contract, generic metadata extractor, bounded same-site HTML crawler, OkHttp/Jsoup dependencies, INTERNET permission, source scan-state updates, scan-history persistence, title/source linking, and a manual «فحص الآن» action with visible status. Added a generic route-based listing exclusion; device logs now confirm category/genre/latest/popular/upcoming listing pages return `newMedia=0` on My-Ciima and WSFlix. The crawler caps work at 35 pages, depth 2, and 1.5 MB per document; it filters non-HTML resources, tracking parameters, excluded account paths, off-site links, and off-site redirects. Commits include `2cb1b87`, `e05b46f`, `2a6a1a7`, `13e97f6`, `2228959`, `6570b44`, `bb32d99`, `4ad548a`, `5ff686d`, `f061c6a`, and `a63e624`.
- Test-source matrix supplied by the user: `https://my-ciima.info/`, `https://shahid.mbc.net/ar`, `https://wsflix.com/home/`, `https://akwams.org/one/`, and `https://www.egybest.co.in/`. Treat these as a cross-site compatibility test set, not as hardcoded scanner targets. Initial public-page inspection showed different discovery patterns: Shahid exposes category navigation and featured metadata in returned HTML; SFlix exposes genre/movie/series sections and title links; Akwam exposes Arabic categories plus movie and episode entries; EgyBest's returned page requires JavaScript; my-ciima.info was not accessible to the inspection tool, which does not establish that it is offline. These observations are preliminary and must be rechecked from the Android app during implementation.
- Remaining: Paused by user decision until the single-title player extraction proof is completed and reported. After that, improve crawl prioritization/pagination so the 35-page budget reaches more title-detail pages, then verify series/season/episode relationships and continue the five-site compatibility matrix. EgyBest still needs a JavaScript-capable discovery path. Dynamic WebView support, player-page discovery, and scheduled background scans remain later work.
- Verification: The first Termux build initially failed on one nullable String call; the call was fixed and the user then reported `BUILD SUCCESSFUL in 3m 23s`. `installDebug` could not create an ADB bridge because the SDK platform-tools/adb binary is not executable in this ARM64 Termux environment; the user installed the generated 17 MB APK manually. First runtime test on `https://my-ciima.info/`: scan ended after 1 page with 0 discovered works. This confirms the scan action runs, but not useful discovery. The initial UI did not expose link counts or skipped-page counts, so the exact cause is not yet known.
- Failures: The earlier Room persistence failure (`SQLiteConstraintException: FOREIGN KEY constraint failed`, code 787) is now resolved in the latest device test: after the committed fix re-queries each saved title by `pageUrl` and uses its persisted primary key, WSFlix saved 11 titles and My-Ciima saved 18 titles with no foreign-key exception. Both crawls still end as `partial` because they hit the 35-page cap with 245 queued pages remaining. EgyBest remains a separate issue: HTTP 200 but `anchors=0`, so static HTML discovery finds no links. ADB automatic installation remains unavailable in this ARM64 Termux environment; manual APK installation is used only when a UI change requires it.
- Lessons: Website structures differ; keep transport, link discovery, metadata extraction, and persistence separate. The initial extractor uses Open Graph, Twitter metadata, JSON-LD type hints, and conservative URL hints. This is a baseline, not proof of broad compatibility. Do not add website-specific selectors without inspecting an authorized test source. Do not bypass login, CAPTCHA, DRM, or access restrictions.
- Complete: No.


### Task: Central diagnostic logging foundation
- Status: جاري — core local diagnostics UI and scan lifecycle logging built and verified on device; full subsystem coverage remains incremental
- Requirement: Provide one local diagnostic timeline for application events and failures, with timestamps, severity, category, details, per-entry deletion, full clear, copy, and export. Redact sensitive values and keep a bounded history.
- Done: Added a Room diagnostic event entity and DAO; added a version 1 to 2 database migration without destructive reset; added a central privacy-aware DiagnosticLogger; exposed diagnostic operations through MediaFlowRepository; added a diagnostics screen reachable from Settings with expandable event details, copy-one/copy-all, text export through Android's document picker, individual deletion, and clear-all; logged app startup, bottom-navigation changes, website source CRUD, and the main scan lifecycle including scan summary, persistence, completion, and exceptions.
- Current limits: This is the shared logging foundation, not yet complete instrumentation of every subsystem. Future browser, ad-filter, player, backup, and background-worker code must call the same logger. Scanner now records per-page HTTP status, content type, redirect host, size rejection, and exception details; uncaught process-level crashes are not yet captured.
- Privacy/retention: Events are stored only in the local Room database; likely sensitive key/value patterns and sensitive URL query parameters are redacted; details are length-limited; the logger trims history to the latest 5000 entries and the UI displays the latest 1000.
- Verification: Diagnostics implementation and per-page scan events were built and exercised on device. The user cleared the diagnostic log, ran scans, opened Settings, and copied/exported the resulting event timeline. The latest WSFlix and My-Ciima records show database save counts and final partial status. Core clear/copy/export and scan logging are verified; individual event deletion and complete instrumentation of all future subsystems are not separately verified.
- Failures: None reported yet.
- Remaining: Continue adding calls to the same logger as browser, player, ad filtering, backup, and background-worker subsystems are implemented. Separately verify individual event deletion and confirm migration behavior when a pre-existing v1 database is available for a non-destructive upgrade test.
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

- 2026-12-04: User built and ran the persistence fix on device. WSFlix completed the database save with `savedTitles=11`; My-Ciima completed the save with `savedTitles=18`. No foreign-key exception appeared. Both scans ended `partial` after visiting 35 pages, with 245 queued pages remaining. The listing-route filter continued to classify genre/category pages as `newMedia=0`; detail pages remained discoverable. Persistence fix is verified; crawl prioritization/coverage and correct parent-child modeling for series/seasons/episodes remain open.
- 2026-12-04: User verified the central diagnostic timeline during these tests: cleared diagnostics, captured per-page scan events, opened Settings, and copied the 134-event log. Latest evidence includes successful database save counts and scan completion status. Core diagnostics flow is verified; full instrumentation and separate verification of individual-event deletion remain open.

- 2026-12-04: User reprioritized the next milestone: prove player extraction for one title already saved in Room before crawl prioritization. Added an explicit requirement for one automatically maintained independent JSON data file per title. The player proof must use generic extraction and WebView for JavaScript-built players where needed; no site-specific hardcoding or access-control bypass. Initial implementation is committed; build/device verification pending.

- 2026-12-04: Implemented the first single-title player-extraction vertical slice in MediaFlow. Added a saved-title probe action that avoids another crawl, generic WebView DOM/resource inspection with JavaScript enabled, player persistence, and atomic per-title JSON generation; scans also create/update files for all titles they discover. Build and device verification are pending, so no real player discovery is claimed yet.

- 2026-12-04: Finalized the one-title probe refinements: the saved-title query prefers movies/episodes, the «اختبار مشغلات» action avoids another crawl, the WebView waits up to 5 seconds for JavaScript-created resources, and the probe has a 45-second timeout. Build/device verification remains pending.

- 2026-12-04: User reported that the first player probe violates automation requirements because it displays a WebView dialog, exposes site ads, and stores JSON in app-private storage. Reprioritized the active task to invisible HTTP-first extraction, hidden WebView fallback with generic request blocking, rate-limited background batch with pause/resume/progress, and user-accessible Downloads/MediaFlow JSON exports. Explicit per-title diagnostic fields and five-source acceptance criteria added; crawl prioritization remains paused.
- 2026-12-04: Implemented the invisible extraction milestone: deleted PlayerProbeDialog and the app-private TitleFileExporter; added HttpPlayerExtractor (HTTP-first, one player-page hop), HiddenWebViewExtractor (off-screen WebView, JS dialogs swallowed, off-site main-frame navigation and generic ad hosts blocked, fixed timeout), PlayerExtractionEngine (HTTP first, hidden WebView only for JavaScript-built players), PublicTitleExporter (Downloads/MediaFlow via MediaStore), PlayerBatchController (3s rate limit, pause/resume/cancel, progress counter) and a Sources batch card. Verification: 11/11 JVM unit tests pass; `gradle :app:assembleDebug` BUILD SUCCESSFUL locally (JDK 17, SDK 37). Added Android CI workflow that runs the same tests and build and uploads the debug APK. Device verification on the user's phone is the next step.
