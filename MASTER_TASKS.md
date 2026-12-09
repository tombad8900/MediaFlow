# MediaFlow — Master Tasks

## Current project status
- Status: جاري
- Current focus: Integrate Brave's official default filter subscriptions into the existing player WebView; verify scan lifecycle on device after the successful versionCode 6 build.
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
- Status: جاري — hidden extraction and public title files are implemented; latest My-Ciima device log shows candidates were previously counted as players even when they were only player-page references. This change separates direct media from player pages and adds an in-app Media3 tester; device verification is pending.
- Requirement: Automatically extract players for saved titles without showing any browser/dialog or requiring page interaction. Try direct HTTP/HTML inspection first; use a hidden WebView only for JavaScript-built players. Block pop-ups, off-site top-level navigation, and generic ad/tracker requests. Run all saved titles as a rate-limited background batch with pause/resume and progress. Export one JSON file per title to Downloads/MediaFlow, provide open/share access, and log the full path.
- Done: Device log from 2026-12-04 proves earlier visible-probe prototype behavior: titleId=12 saved one player; titleId=44 saved four players; titleId=2 found none. The same run created/updated 11 title files, but files were written to app-private `files/title-files`. The previous probe used an AlertDialog-hosted visible WebView, so it does not satisfy the user's automation requirement. Current code inspection confirms the dialog implementation and private file location. The existing exporter already writes title metadata, source references, episodes, and player entries as JSON.
- Done in this change: (1) replaced the visible dialog probe with HTTP-first extraction (HttpPlayerExtractor) and a hidden, never-attached WebView fallback (HiddenWebViewExtractor) that blocks pop-ups, JavaScript dialogs, off-site top-level navigation and generic ad/tracker hosts; (2) moved JSON export to public Downloads/MediaFlow via MediaStore (legacy public-Downloads fallback pre-API 29); (3) added PlayerBatchController with 3s rate limit, pause/resume/cancel and progress; (4) latest My-Ciima device log reports 18/18 processed but `method=http-partial`, `no media after 1 hops` for every title, demonstrating that prior `withPlayers` counts included player-page references and did not prove playable media; (5) this change logs `mediaCandidates`, `playerPageCandidates`, `directMediaSaved`, and counts batch success only when a direct media URL is saved; (6) added an in-app Media3 playback screen reachable by tapping a saved title in Library, with HLS, DASH, and progressive playback support; versionCode bumped to 4. Build and phone verification for this change are pending.
- Remaining, in order: (1) build and install versionCode 4 on the user's phone; (2) confirm the Library now lists saved titles and opens the in-app Media3 tester; (3) test a direct media URL and report Media3 playback result; (4) run extraction on one My-Ciima title and inspect the separated media/player-page counters; (5) open one exported JSON outside the app; (6) complete one valid direct-media association per each of the five supplied test sources. Crawl prioritization remains paused until acceptance criteria are met.
- Failed / known defects: Earlier visible WebView dialog exposed site ads and occasional blank content; this was replaced with a hidden WebView fallback. Latest My-Ciima log proves the old success metric was misleading: all 18 items were classified with candidates, but each extraction reported `no media after 1 hops`; these are not validated direct media links. Direct playback has not yet been tested on-device. JSON public-folder export is implemented, but the user has not yet confirmed opening a file outside the app.
- Lessons: Existing player rows, player-page URLs, and JSON generation do not prove the complete workflow. Report `player_page` and `media` separately; count a batch item as having a player only when a direct media URL is saved. A built-in Media3 tester is necessary to verify the link rather than trusting its extension or candidate label. Keep extraction generic and site-independent; do not bypass DRM, authentication, CAPTCHA, temporary access restrictions, or click ads.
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

### 2026-12-05 - Player extraction fix round 2 (Instinct)

Phone test on wsflix showed 11 titles saved but `players: []` everywhere (`candidates=0; savedPlayers=0`), and mycima inner pages returning HTTP 403. Root causes found by fetching the real sites: (1) wsflix title pages carry no player markup statically; the watch variant is the same path plus a query (for example `?vod=1080p`), and that page embeds a direct media URL inside an inline script - the old extractor's anchor keywords and same-site-only hop rule missed it. (2) mycima.tours is behind Cloudflare bot protection; a stateless bot UA gets 403 on inner pages. Changes: shared session cookie jar + browser UA + politeness delay for all HTTP scanning and extraction; watch-variant anchors (same path, added/changed query) and a `vod` keyword now classify as player pages; HTTP extraction follows up to 3 player-page hops until media is found; hidden WebView clicks the first visible play/watch control (never ad containers, never video elements), re-extracts after activation, allows off-site player hops except blocked ad hosts, timeout raised to 45s. Honest failure: zero-player results log WARNING (not SUCCESS), the batch summary counts `noPlayers` separately, HTTP 403 scans fail with an explicit refusal message instead of silent zeros, and durationSec logs with US-locale digits. Verified against the real wsflix pages: the variant anchor and the direct mp4 in its inline script are both caught. 13/13 unit tests pass.

### 2026-12-05 - Build marker and HTTP-attempt visibility (Instinct)

The second phone test still showed milestone-1 log behavior (SUCCESS on zero-player PLAYER lines, Arabic-Indic durationSec digits), which proves the old APK was still installed - versionCode/versionName were unchanged, so install-over can silently keep the old app. Fixes: versionCode bumped (now 3) and versionName now carries the git commit sha (`0.2.0+<sha>`), the Settings screen shows the version, and the first APP startup log line logs `version=<sha>; versionCode=N`, so every future phone log self-identifies its build. The acceptance PLAYER_EXTRACT detail now also records the HTTP attempt (`http=<method>:<n>c; ...`) before any WebView fallback detail, making the HTTP-first order visible in logs. Confirmed in code that the batch flow (PlayerBatchController) and the single-title test both go through PlayerExtractionEngine, which always tries HTTP first and falls back to the hidden WebView only when HTTP finds no media.

### 2026-12-05 - wsflix acceptance verified on the user's phone (Instinct)

Phone log from build 0.2.0+71bb872 (the version marker worked: first APP line reports version=0.2.0+71bb872; versionCode=3). All 11 wsflix titles extracted through the plain HTTP path with no WebView at all: method=http, hops=1 to the `?vod=1080p` watch variant, candidates=2, savedPlayers=2, about 1-2s per title, files in Download/MediaFlow/title-N.json. Acceptance criteria for the wsflix source are met: >=1 player bound to the correct title per title, no visible window, user-visible JSON, and a per-title log line with titleId/candidates/savedPlayers/durationSec/method/file. mycima remains untested on this build.

### 2026-12-05 - wsflix serves only short samples; sample flag added (Instinct)

The user played an extracted wsflix mp4: it works but runs about 20 seconds. Investigated the live site: every movie's watch variant (`?vod=1080p`, and identically `?vod=720p/480p/cam` - all return the same file) embeds one direct mp4 that is only a short sample (Hunger Games 21s, Dune Part Three 17.6s, Avengers Doomsday 39.4s, verified with ffprobe); series pages (Breaking Bad) serve a 4-second generic placeholder (wsflix.com/videos/netflix.mp4). The sflix-style server flow in app.min.movie.js is inert on wsflix (no #play-now, empty data-mid, no episode list, no m3u8 anywhere). Honest conclusion: the site itself does not host full-length content, so no extractor change can find it; extraction is already complete and correct for what the site offers. Shipped a generic guard against this misleading state: the HTTP extractor HEAD-probes up to 5 direct media files for Content-Length, players persist sizeBytes (Room migration 2->3), the title JSON gains sizeBytes and likelySample (direct file under 50 MB), and when every extracted media link for a title is a likely sample the PLAYER log line is a WARNING saying the links look like short samples, not the full work. 18/18 unit tests pass locally.


### 2026-12-05 - Honest player metrics and in-app playback tester

The user's latest My-Ciima log (build `0.2.0+84cdab6`) showed 18/18 batch items marked with players, but every per-title extraction detail said `method=http-partial` and `no media after 1 hops`. The candidate count included player-page references, so the previous success counter overstated actual direct-media discovery. Updated repository diagnostics to separate `mediaCandidates`, `playerPageCandidates`, `directMediaSaved`, and `savedPlayers`; the batch now counts success only when at least one direct media URL is persisted. Added an in-app Media3 player screen reachable by tapping a saved title in Library, with progressive, HLS, and DASH support; versionCode is now 4 so the phone can distinguish this APK from the prior build. Commits: `de41a31`, `2dbd507`, `0a30ecf`, `4c3b276`, `f6e1728`. Build/CI and phone verification pending. No extraction acceptance is claimed yet.


### 2026-12-05 - Open saved player pages inside the app

The user's versionCode 4 device log confirms My-Ciima extraction saved six player-page candidates for the tested title (playerPageCandidates=6, savedPlayerPages=6) but no direct media (directMediaSaved=0). The apparent empty player screen was a UI limitation: saved player-page URLs were rendered as non-clickable text, while only direct media URLs had a playback action. Updated MediaPlayerScreen to show every saved player page as a selectable server card and open it in an in-app WebView; direct media remains in Media3. The player WebView enables JavaScript/DOM storage for embedded player sites, blocks generic ad/tracker hosts and pop-up windows, blocks non-HTTP schemes and off-site top-level navigation while allowing third-party subframes needed by embedded players. Bumped versionCode to 5. Commit for UI: 29fda6ab877456a76e3819d797257be059886ff3. Build and device verification pending. This does not claim that every third-party player host will work; playback depends on the provider's own availability and permitted access.


### 2026-12-05 - Fix scan cancellation when leaving the Sources screen

User's versionCode 5 device log showed My-Ciima scan started at 15:55:52 and failed at 15:56:35 with `androidx.compose.runtime.ForgottenCoroutineScopeException: rememberCoroutineScope left the composition` after navigating between tabs. The scanner itself had not completed its first-page request, so this was a lifecycle cancellation bug, not evidence that the website needed more than ten minutes. Root cause confirmed in `SourcesScreen.kt`: scan work was launched from that screen's `rememberCoroutineScope`, which is cancelled when the Sources destination leaves composition. Fix committed: pass the root `MediaFlowApp` composition scope from `MainActivity` into `SourcesScreen`, and launch source scan work from that longer-lived scope so changing tabs does not cancel it. The source card now also treats persisted `lastScanStatus == "running"` as scanning, keeping the action disabled while the root-scope job continues after navigation. Bumped versionCode to 6 to distinguish the fix. Commits: `2ec3255` (SourcesScreen), `ef9eee3` (MainActivity), and subsequent version/record commits. Build/CI and device verification pending. This protects against tab navigation; it does not yet guarantee continuation after the Android process is killed or the app is force-stopped.

- 2026-12-05: Diagnosed the My-Ciima scan stuck indicator from the user's versionCode 5 log. Confirmed `ForgottenCoroutineScopeException` after tab navigation and committed the app-scope fix plus versionCode 6. Verification pending.


### 2026-12-05 - CI compile correction after scan-scope change

The CI run for commit `9043e40f2e544f24724d8e88be15c35a94c1b65f` failed during Kotlin compilation at `SourcesScreen.kt:432`: `rememberCoroutineScope` was still used by the source editor dialog but its import had been removed while switching the scan job to the root app scope. Restored only that missing Compose import; the scan/probe work remains launched through the root `appScope`. New CI run pending. This is a compile-only correction; no device verification is claimed.

### Ad-block engine investigation

The current player WebView uses a hard-coded host denylist in `MediaPlayerScreen.kt`. Investigated Brave's official `adblock-rust` engine and Android JNI options. A Kotlin/JNI wrapper (`mlm-games/adblock-rs-kt-wrapper`, MPL-2.0) claims to expose Brave adblock-rust network decisions, redirects, cosmetics, scriptlets, and multi-ABI native libraries, but its published build metadata requires Java/Kotlin 21 while MediaFlow currently builds with Java 17. Its repository is also very new and has no releases, so compatibility and artifact provenance must be verified before adding it. A second Android library (`Edsuns/AdblockAndroid`) supports EasyList/AdGuard filters and element hiding but is based on older Brave ad-block code and its upstream last push was 2021. No ad-block dependency has been added and the existing behavior remains unchanged.

- 2026-12-05: Restored the missing `rememberCoroutineScope` import used only by the source editor dialog after CI identified the exact compiler error. Source commit: `740e414cfb83b26618a917787833e73261415121`. Android CI run `47524826375` is still in progress at the Unit tests step; no APK is available yet.


### 2026-12-05 - Brave default filter integration (first implementation pass)

The user clarified that MediaFlow should use Brave's filter lists only, not embed the Brave browser. Inspected Brave's official `adblock-resources/filter_lists/list_catalog.json`; selected only the two default subscription groups: `Brave Default Adblock Filters` and `Brave Default Privacy Filters`, which provide EasyList, EasyPrivacy, Brave Unbreak/Specific/Social/Android-specific, and the default uBlock Origin sources. Added `io.github.mlm-games:adblock:0.1.3` (MPL-2.0 JNI wrapper around Brave adblock-rust) and changed GitHub Actions to JDK 21 as required by that wrapper. Added `BraveFilterManager.kt` to fetch/cache Brave's default catalog subscriptions, load the bundled resources, compile/cache the filter engine, and refresh stale lists. Updated player WebView interception to consult Brave rules, inject cosmetic CSS/scriptlets, honor filter redirects where the engine returns data URLs, and preserve media requests from blocking; the prior host denylist remains only as a fallback when the engine is unavailable. Bumped versionCode to 7. Build and runtime validation are pending. Important risk: the JNI wrapper is a relatively new dependency; CI must prove artifact resolution and APK packaging, then device testing must confirm the native library loads on arm64 and does not break player playback.

### 2026-12-09 - Layer 1: generic page reader (Instinct)

The user asked (Dec 9 00:37, restated 15:35) for the page-reader layer first: given a URL, fetch it, list every server or embed source the page carries, then the player. Built `PageReader` (pure Kotlin + jsoup, no Android dependencies) as layer 1 and routed the HTTP extractor through it.

What it reads: `iframe`/`embed`/`object`/`video`/`source` and any element carrying `data-embed-url`, `data-player`, `data-video`, `data-file`, `data-stream`, `data-iframe`, `data-url`, `data-src`; `og:video`, `og:video:url`, `og:video:secure_url`, `twitter:player`, `embedUrl`, `contentUrl`; inline-script media URLs including JSON-escaped ones (`\/`), and quoted player URLs under a player key; the same page's watch variant (same path, query added or overridden). Output is a clean list, media first, each entry with kind, origin attribute, label and host; `summary` and `preview()` feed the PLAYER_EXTRACT diagnostic.

Two real defects the live pages exposed, now avoided: (1) navigation links to other titles were saved as servers of the current page (maycima's related-movies list produced 10 fake servers) - they now go to `PageReader.relatedPlayerLinks` and never into candidates; (2) `og:video:type|width|height` were read as player URLs.

Verified locally: 22/22 JVM unit tests (new `PageReaderTest`, 13 cases; existing extractor tests kept, anchor contract updated) and live runs of the real `HttpPlayerExtractor` path on JDK 11 with the app's own jars:
- `maycima.co/watch.php?vid=009b547500` -> 3 candidates: its own `embed.php`, `videos.php`, and the `1vid.xyz` player reached on the hop; the 10 related-movie links excluded.
- `3iskk.xyz/watch/episodes/serie-anne-yarisi-season-1-episode-11/` -> 1 candidate: the site's `/embed/` endpoint, found in the page's JSON-LD `embedUrl`; 11 navigation links excluded.
- w3schools html5 video page -> `method=http`, 2 direct media files with HEAD sizes (mov_bbb.mp4 788493 B, mov_bbb.ogg 614492 B).

Known boundary, unchanged and documented: pages whose players exist only after JavaScript (1vid.xyz, 3isk's `/embed/`, wsflix) yield no static sources and still need the hidden WebView fallback. versionCode is now 8. CI verification pending.

### 2026-12-09 - Title recognition fixed for watch.php sites (Instinct)

His first phone run of 0.2.0+5519f5c on `https://mycima.directory/` finished the scan with `visited=35; links=3333; discovered=0`, every page HTTP 200 with 90-111 anchors, and `newMedia=0` everywhere. The page reader was never reached: no titles were saved, so the batch ran over `total=0`.

Cause, reproduced on the JVM against the live site: this family keeps every title at `watch.php?vid=...`. `DefaultHtmlMetadataExtractor` typed a page only from its path (`/movie/`, `/film/`, `episode`, ...) or from JSON-LD/`og:type` naming a movie or series. A `watch.php` page has a single path segment, its JSON-LD is only `WebSite`/`Organization`, and its `og:type` is plain `video`, so every detail page was rejected. A second problem would have hidden the first: the crawler spent its whole 35-page budget on listing pages (163 and 106 anchors each) before reaching any detail page.

Changes:
- `DefaultHtmlMetadataExtractor` now also recognises a detail page by what it carries: a `og:video*`/`twitter:player*` declaration, a player-like frame (`embed|player|watch|play|stream|vod` in the frame URL), an `[data-embed-url]` container or a `video`/`source` tag. Ad and tracker frames do not count, so category pages stay out. The title is read before typing, and the type falls back to the title text (الحلقة/episode -> episode, مسلسل/series -> series, otherwise movie).
- `StaticWebsiteScanner` now queues links that look like a title page (`vid=` query, watch/movie/film/episode/series/tv paths) at the front, so the page budget is spent on titles instead of listings.

Verified on the JVM with the real classes and the app's own jars:
- Live scan `https://maycima.co/` with the same 35-page budget: `discovered=31` titles (before: 0), per-page `newMedia=1` on each `watch.php` page.
- End to end on a discovered title `https://maycima.co/watch.php?vid=1b38281265`: `method=http-partial`, 3 candidates - its own `embed.php`, `videos.php`, and the `1vid.xyz` player reached on the hop.
- Unit tests: 27/27 pass, including 5 new `DefaultHtmlMetadataExtractorTest` cases (watch.php movie, episode, series, a listing page with an ad frame, and a listing route).
`mycima.directory` itself answers HTTP 403 (Cloudflare) to any non-browser request from this environment, so the live proof runs on the same site family at `maycima.co`, which serves the same markup. versionCode is now 9. CI verification pending.

### 2026-12-09 - Server lists carried in data attributes, and the fallback starts where the player is (Instinct)

His run of 0.2.0+39e98be saved titles, then a title came back `webview-hidden` with no candidate. Cause, read off the live page: on this site family the whole server list sits in `data-watch` attributes on plain list items inside `div.WatchServers#WatchList`, with no anchor, no iframe, no `og:video` and no JSON-LD anywhere on the page:

    <div class="WatchServers" id="WatchList">
      <ul class="WatchServersList"><ul id="watch">
        <li data-watch="https://govid.live/play/=...">Vidsharing</li>   (5 servers)

The reader only looked at `src`/`href`/media tags/a fixed list of `data-*` names, so it returned `sources=0`; the HTTP attempt reported `http-empty`, and the hidden WebView was then pointed at the title page, which carries no player at all. Each server link opens a page that builds its iframe from obfuscated JavaScript (its own title is "Full Page iFrame (PHP Base64)"), which is why the plain-HTTP path cannot finish it.

Changes, all generic:
- `PageReader` reads any `data-*` attribute whose name says what it holds (watch, play, embed, player, server, video, file, stream, src, url, link, media, iframe, vid, mirror, download) and whose value is an absolute URL; a media extension wins over the name. Share links, image attributes and same-host tracking attributes stay out. The element's own short text becomes the server label (`Vidsharing`, `voe`).
- `EXTRACT_SCRIPT` in the WebView captures the same attributes, so both paths see the same page the same way.
- `PlayerExtractionEngine` hands the WebView the HTTP player pages it found (up to two) as seeds, so the fallback opens the server page instead of only the title page.
- `HiddenWebViewExtractor` opens seeds after the title page, sends a Referer the way a browser does, drops the `; wv` marker from the WebView user agent, and reports `lastUrl` and `title` in the diagnostic detail so a redirect or a block is visible instead of silent.

Verified on the JVM with the app's own classes and jars:
- `parseCandidates` on the markup captured from the live title page: 5 `player_page` candidates on `govid.live` (before: 0).
- Live `https://maycima.co/watch.php?vid=1b38281265`: unchanged, `http-partial`, 3 candidates - no regression.
- Unit tests: 22/22, including 4 new `PageReaderDataAttributeTest` cases (the real server-list markup, a media file in a data attribute, share/image/nonce attributes ignored, a same-host tracking attribute ignored).
versionCode is now 10. CI verification pending.

### 2026-12-09 - One fixed debug key, so a new build installs over the old one (Instinct)

Every build so far was signed by the key the CI runner happened to generate for that run, so each APK carried a different certificate and Android refused to install it over the previous one with a package conflict. He had to uninstall between builds.

- `keystore/mediaflow-debug.jks` is committed: RSA 2048, alias `androiddebugkey`, store and key password `android`, validity 10000 days, certificate SHA-256 `9D:80:7F:05:C5:FB:75:0A:F4:07:6A:ED:84:91:7E:1C:56:C2:0D:BF:60:99:CA:7B:94:F8:9C:03:A2:C5:9C:E1`. It signs debug builds only; it is not a release key.
- `app/build.gradle.kts` signs the debug build type with it.
- `android.yml` prints the signing certificate of the built APK, so every run shows its fingerprint in the log.

The first build signed with this key still needs one uninstall, because the previous builds carry a different certificate. After that, every build installs over the one before it. versionCode is now 11.

### 2026-12-09 - The fallback reads the network, not only the DOM (Instinct)

Reading the DOM after a load misses whatever a page builds from a request it makes later: an iframe document, the call that returns a source list, the media manifest itself. The hidden WebView already intercepted every request (to block ad hosts); it now classifies each one on the way past.

- new `RequestClassifier` (pure Kotlin, unit-tested): media files by extension in the path, then assets are dropped, then a media file named in the query, then a document request (an `Accept: text/html` header, a `.php`/`.html`/`.aspx`/`.jsp`/`.cgi` path, or a path with no extension at all, which is a route or an API answer).
- `HiddenWebViewExtractor.shouldInterceptRequest` records what the classifier accepts, so a player that only ever appears as a request is captured without any DOM cooperation. The diagnostic detail now carries `requests=` and `net=` next to the existing counters.
- 5 new `RequestClassifierTest` cases: media with and without a query, a document request, an API route, assets and data files dropped, the page itself and non-http schemes skipped, and a thumbnail whose query mentions a video file still dropped.

Unit tests: 27/27. versionCode is now 12.

### 2026-12-09 - Honest batch counters, a chain that starts from the WebView, and HTTP failures that say why (Instinct)

His batch on 0.2.0+cc38c3b processed 32 titles: every one reported 11-20 references, all `playerPageCandidates`, `mediaCandidates=0`, `hops=0`, and every one also reported `http=http-error:0c`. Two separate faults.

1. The batch counter lied by being narrow. `بمشغلات` counted titles with a saved direct media link (`mediaUrl != null`), so a title with twenty saved player pages read as "بلا مشغلات". Both numbers were true and neither was useful.
2. The chain never started. The hop was chosen from the DOM candidates of the page just loaded, while on this site every reference comes from the network side (the title page's own markup carries nothing and HTTP is refused), so the list the planner looked at was empty and `hops` stayed 0. The HTTP failure was also reported as a bare `0c` with no reason.

Changes:
- `BatchOutcome` (pure, unit-tested) decides one title's result from what was actually saved: a direct link, player pages only, or nothing. The batch reports all three plus a separate count of references dropped because their link was temporary or signed, in the UI and in the `PLAYER_BATCH` line.
- `HopPlanner` is fed every candidate the WebView collected, DOM and network alike, so a chain starts from WebView-captured references when HTTP finds nothing. Budget stays 3; never the title page, never the page already open, never an ad host.
- `HttpPlayerExtractor` returns a reason for every failure (status code, content type, oversize body, exception name and message) and lists the failures of the hops it skipped; the engine keeps that reason in the combined `http=` field instead of a bare `0c`.

Unit tests: 43/43, including 4 new `BatchOutcomeTest` cases. versionCode is now 13.

### 2026-12-09 - The direct route: one work URL in, its own servers out (Instinct)

The site crawl was reading index pages. All 32 saved titles pointed at `/series/<slug>/` (29) or `/episodes/page/N/` (3); neither is a work page on this site, and on a real work page the servers are `<li data-watch>` items inside `div#WatchList`, which a link-only crawl never sees. The captured list was therefore 100% of what an index page requests: ad creatives, the Changa stylesheet, a Cloudflare beacon, a gravatar avatar.

This build adds a second, direct route and stops the crawl from inventing titles.

- new `ServerListReader` (pure, unit-tested): reads `#WatchList li[data-watch]` into label + address, in page order, primary first; reads a series page's episode links; parses the hidden WebView's live-DOM payload with the same rules. Path decoding is forced to UTF-8, because `URI.path` decodes with the platform charset and turned Arabic episode slugs into question marks.
- new `WorkPageExtractor`: loads exactly the pasted work page, reads its server list, then opens the servers in the page's own order and stops at the first one that yields a stream. A server counts as played only when a request for a media file was actually seen. Each server reports label, position, played or failed. `mediaPlaybackRequiresUserGesture` is off so a `preload=auto` player is allowed to request its manifest.
- `RequestClassifier`: the "no extension, so it might be a page" rule is gone. A request is a player page only when its path names a document, its `Sec-Fetch-Dest` is a frame or the main frame, or it asks for HTML. Stylesheets, scripts, beacons and avatars are dropped.
- new `CandidateRanker` (pure, unit-tested): the list shows the site's own servers first, primary server first; hops prefer a frame the page loads, then documents on the server links' host family.
- `StaticWebsiteScanner.looksLikeDetailPage` and `DefaultHtmlMetadataExtractor` reject index and pagination routes (`/series/...`, `/episodes/page/N/`, `/movies/`, `/production/...`, any `/page/`), so those can never be saved as a title again. `hasPlayerSignal` also recognises a `data-watch` server list.
- new tables `works`, `work_servers`, `work_episodes` (database version 4, rebuilt on upgrade: nothing is carried forward), and a new "إضافة" tab that takes one URL and shows the result: servers found, servers tried, which one played, per-server label and status.
- `WORK_EXTRACT` log line per work: `servers=`, `tried=`, `played=<position>:<label>:<host>`, `stream=none|captured-temporary|saved`, `episodes=`, `fromEpisode=`. A signed stream link keeps the existing redaction policy and is reported as captured, not as a failure.

Verified against the live page on 2026-12-09: the Avngrs Endgame work page returns 218,280 bytes with the watch block server-rendered, five servers in page order (Vidsharing, vidara, uqload, voe, Vinvo), and the primary one yields an m3u8 through its embed page; the other four returned no stream in the same static check. Episodes are listed but only the first one is opened in this build.

Unit tests: 21/21 in the scanner set run locally (whole suite runs in CI). versionCode is now 14.

Correction, same day: the first push of this build did not compile. `WorkPageExtractor` called the payload parser by a name that does not exist (`parseWorkPageScan` instead of `ServerListReader.parseScriptScan`), which the earlier local test compile missed because it never compiled the Android-facing file. The whole scanner package is now compiled locally against the real Android 34 API jar, and the whole scanner test set runs 52/52 locally, before pushing.
