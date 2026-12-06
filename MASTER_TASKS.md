# MediaFlow — Master Tasks

## Current project status
- Status: تم دفع commit إعادة التأهيل الأول إلى `today/mediaflow-core-rebuild`، لكن CI كشف أخطاء تجميع؛ يجري الآن استرجاع الملفات الكاملة من `main` وإعادة دمج الوظائف دون مساس بالفرع الرئيسي.
- Branch baseline: الفرع مطابق لـ `main` عند البداية (commit `69aeb6cc562588b603f5f0a71608604a4e2548da`)، ولا تغييرات على `main`.
- Current milestone (2026-12-05): تنفيذ مسودة تصنيف مصادر الوسائط والتحقق الشبكي، ترحيل Room غير هدّام، واجهة تميّز player pages عن direct media وتعرض أخطاء التشغيل ومصدرًا بديلاً.
- Verification: workflow `workflow_dispatch` للـcommit الأول فشل في `compileDebugKotlin` بسبب اقتطاع Repository وواجهات UI؛ لم تُشغّل اختبارات JVM أو بناء APK بنجاح. يلزم إعادة اختبار بعد الاستعادة. لم يُختبر استخراج حي أو تشغيل فعلي على Android.
- Remaining: مراجعة تغييرات الدمج النهائية، تحديث schema v4 دون حذف/إسقاط بيانات والتحقق من migration من قاعدة v3، اختبارات JVM، بناء APK وCI، واختبار مسار اكتشاف عمل ومصدر مصرح وتشغيل Media3 على جهاز. لا PR أو merge.

---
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


## New strategic task — Web Hook preservation and MediaFlow transformation

- Status: جاري
- Exact requirement: Use the user's original Web Hook application as the technical foundation for MediaFlow. Preserve all useful existing Web Hook capabilities, strengthen proven weaknesses, and redesign the application identity/UI as MediaFlow. Do not remove or weaken original capabilities. Keep the Web Hook analysis repository separate from the MediaFlow development repository.
- Done so far: Confirmed both repositories and access. Created isolated MediaFlow branch `chatgpt/webhook-mediaflow-foundation` from `today/mediaflow-core-rebuild` (which is 8 commits ahead of main). Retrieved the Web Hook APK static-analysis artifact. Decompiled 2,163 source files and 935 resources; identified the original WebView page-capture and local asset-archive workflow. Recorded initial evidence and risks in `WEBHOOK_PRESERVATION_AUDIT.md`.
- Remaining: Complete review of all Web Hook-owned classes/resources; correct the analysis workflow's missing `rg` feature-index step and capture JADX diagnostics; build a feature-parity matrix; compare each capability with MediaFlow modules; define regression tests; then implement improvements in small isolated changes and verify before UI redesign.
- Failed + why: JADX returned exit code 3 with one decompilation error, although most sources were extracted. The workflow's feature-index step failed because `rg` was unavailable; its shell suppressed the failure, so the workflow's green status does not validate that index. No app runtime behavior has been modified or verified in this task yet.
- New info to add: Web Hook's primary workflow is URL entry → JavaScript-enabled WebView → DOM/asset capture → per-host local asset downloads → rewritten `index.html`. The initial audit found cookie forwarding to all asset hosts, trust-all TLS code, HTTPS-to-HTTP retry, unbounded asset downloads, limited CSS dependency capture, and a permissive WebView/JS bridge.
- Lessons learned: A green analysis workflow can still contain a failed non-blocking indexing step; inspect artifacts, not only run conclusions. Preserve useful capture behavior but do not reproduce insecure cookie, TLS, redirect or storage behavior. Player pages and direct media streams must remain separately classified.
- Complete: No.

## Event log additions
- 2026-12-05: User approved changing the strategy from selectively porting Web Hook features to using Web Hook as the full technical foundation for MediaFlow, while preserving and strengthening its existing capabilities.
- 2026-12-05: Verified both repositories, created isolated branch `chatgpt/webhook-mediaflow-foundation` from `today/mediaflow-core-rebuild`, retrieved the completed APK analysis artifact, and documented initial static findings.

- 2026-12-05: Fixed the Web Hook analysis workflow's feature-index step to use standard `grep` instead of unavailable `rg`; a new analysis run was queued. Also recorded the original offline screen, crash dialog, and logcat-clearing/broadcast behavior in the audit.

- 2026-12-05: User clarified a strict preservation requirement: do not label existing Web Hook behavior a defect merely because it is unconventional or conflicts with general security preferences. Existing behavior must be understood by purpose and tested in its real context. Do not remove, disable, replace or narrow any behavior without explicit user approval. Strengthening means adding reliability, diagnostics, controls, compatibility and optional safer paths while preserving the original behavior and its use cases.

- 2026-12-05: First runtime implementation change: updated `HiddenWebViewExtractor` to follow an exact external player-page URL only when it was observed in the page's extracted player references. The extractor still limits hops, rejects non-HTTP(S), rejects blocked hosts, and blocks arbitrary unobserved cross-host top-level navigation. This addresses the known gap where hidden WebView extraction would not follow observed third-party player providers. Updated class documentation and enabled Android CI on the isolated branch. CI run `47552585696` was queued at the time of logging; build/tests are not yet verified.


## Web Hook → MediaFlow continuity checkpoint (2026-12-05)

### الهدف الثابت
تحقيق تكافؤ وظيفي موثق مع تطبيق Web Hook الأصلي داخل MediaFlow، مع إعادة تصميم هوية وواجهة MediaFlow. لا يُفترض أن إعادة كتابة بعض الوظائف تعادل نقل التطبيق بالكامل. يجب الحفاظ على جميع القدرات والسلوكيات المرصودة؛ لا حذف أو تعطيل أو تضييق أو تغيير سلوكي دون فهم الغرض وموافقة المستخدم الصريحة.

### الحالة المؤكدة عند إنشاء هذا السجل
- مستودع مرجع Web Hook: https://github.com/tombad8900/WebHook-Android-Analysis
- مستودع التطوير: https://github.com/tombad8900/MediaFlow
- فرع التطوير المعزول: chatgpt/webhook-mediaflow-foundation
- آخر تغيير وظيفي موثق: توسيع HiddenWebViewExtractor.kt لقبول صفحات مشغلات HTTP/HTTPS الخارجية التي تم رصدها واعتماد رابطها مسبقًا، مع استمرار منع التنقلات الرئيسية غير المرصودة وحدود القفزات.
- commits المعروفة: b352fe7e08b031d99483bcf9ace387ee2418339e (التغيير)، 8898e7600de8daa0d0254dc3f8a42e39fcad3e67 (KDoc)، 0a70c5dc1788fd48fccecc0458091412c897e3de (CI workflow)، db3f5ba0b8e949fb5bf596dc2989381a2e9c644b (تسجيل المهمة؛ يلزم فحص HEAD الحالي عند الاستئناف).
- تحقق CI: workflow run 47552585696 اكتمل بنجاح؛ Unit Tests وAssemble debug APK ورفع artifact كلها نجحت.
- Artifact: mediaflow-debug-apk, ID 15947020010, SHA-256 0171f6203bf91f26b1ef131ab4bae3666a235d61a78619fcf4f27d26261f2c52.
- غير مثبت بعد: التكافؤ الوظيفي مع Web Hook، تشغيل فعلي على الجهاز لهذا التغيير، نجاح حالة cross-host player hop، أو اكتمال نقل أي وظيفة أخرى من Web Hook.

### المهمة النشطة
**التحقق من سلوك external player hops**
- الحالة: جاري.
- المطلوب: إثبات أن صفحة مشغل خارجية تم اكتشافها صراحةً من الصفحة الأصلية يمكن تتبعها ضمن الحدود، وأن رابطًا خارجيًا غير مرصود لا يُسمح له بالتنقل الرئيسي.
- المنجز: التغيير البرمجي ونجاح Unit Tests والبناء على CI.
- المتبقي: اختبار إيجابي لرابط مشغل خارجي مرصود، واختبار سلبي لتنقل خارجي غير مرصود، ثم تسجيل النتائج والأدلة. لا تدّعِ التكافؤ قبلها.
- الفشل: لا يوجد فشل معروف في CI لهذا التغيير؛ الاختبارات الحالية لا تثبت وحدها السلوك على جهاز أو موقع حي.
- الدرس: نجاح البناء ليس اختبارًا وظيفيًا. لا تُعِد الاختبارات التي نجحت دون سبب.

### دورة العمل الإلزامية
1. اقرأ هذا الملف وملفات WEBHOOK_FEATURE_PARITY.md وINTEGRATION_MAP.md وPRESERVATION_RULES.md وCHANGELOG.md قبل أي تعديل.
2. تحقق من HEAD والفرع وحالة العمل وCI الحالية؛ لا تفترض أن SHA قديم ما زال HEAD.
3. اختر وظيفة واحدة فقط من مصفوفة التكافؤ.
4. افحص التنفيذ الأصلي والأدلة أولًا، ثم طابقه مع MediaFlow.
5. صنّف التنفيذ بصدق: غير مفحوص، محلل، مستخرج، مستنسخ، معاد تنفيذه، مدمج، مختبر، أو متكافئ.
6. نفّذ أصغر تغيير يحافظ على السلوك، واختبر الوظيفة المستهدفة فقط مع اختبارات عدم الانحدار ذات الصلة.
7. حدّث المصفوفة وخريطة التكامل وسجل التغييرات وسجل المهام في نفس دورة العمل.
8. لا تعتبر وظيفة مكتملة لمجرد وجود كود أو نجاح APK. لا تعلن اكتمال المشروع قبل تغطية جميع الوظائف التي تم حصرها واختبارها.
9. لا تدمج إلى main ولا تعدّل مستودع Web Hook المرجعي ضمن عمل MediaFlow.

### سجل الحدث — 2026-12-05
- أكد المستخدم أن المطلوب ليس مجرد تكييف ملفات متفرقة، بل حفظ جميع وظائف Web Hook وتحقيق تكافؤ وظيفي داخل MediaFlow.
- اتُّفق على استخدام سجلات مستودع ثابتة لمنع فقدان نقطة التوقف أو الخلط بين المنسوخ والمعاد تنفيذه والمربوط والمختبر.
- أُنشئت ملفات المتابعة التفصيلية المشار إليها في المستندات المرافقة؛ راجع Git history لتأكيد commits الإنشاء.

## 2026-12-05 — External player navigation policy tests (in progress)
- Scope: one task only — validate the observed external player-hop allowlist and navigation guard.
- Implemented: extracted the WebView navigation decisions into pure JVM-testable `PlayerNavigationPolicy`; wired the hidden WebView to the shared policy; corrected the stale same-site-only comment to describe exact observed external player URLs.
- Coverage added: observed external player URL allowed; unobserved external main-frame URL blocked; same-site/subdomain and www canonicalization preserved; deceptive host suffix rejected; non-HTTP(S), revisits, hop-limit overflow, and blocked advertising hosts rejected; non-matching lookalike ad host remains eligible.
- Commits: `1b39ca6` (policy), `c608c15` (tests), `29749c5` (WebView integration), `5b02e95` (shared blocked-host method), `5b117d5` (www behavior preservation), `10a10eb` (www regression test).
- CI: Android CI run `47556057265` was observed in progress; Unit Tests and APK build results are not yet verified.
- Important limitation: JVM tests validate the policy decisions, not an actual Android WebView redirect lifecycle or a live third-party player. Device/runtime verification remains outstanding.
- Status: جاري; do not mark external player behavior complete until CI passes and the positive/negative runtime cases are exercised.


## 2026-12-05 — Web Hook batch 1: safe blocked-navigation diagnostics

- Scope: prerequisite diagnostic improvement before WH-001/002/014/015/021 implementation.
- Branch: `chatgpt/webhook-mediaflow-batch1`, forked from `chatgpt/webhook-mediaflow-foundation` at `bdf4b6a35f703b19d1f86a0f3406c6abf1569d62`.
- Implemented in commit: `6d3475aadd50299f8a8dae7d06e5b960081c9d8c`.
- Changed: `HiddenWebViewExtractor.kt`, `PlayerNavigationPolicy.kt`, `PlayerNavigationPolicyTest.kt`, and Android CI branch filter.
- Diagnostic behavior: `PLAYER_EXTRACT` now includes up to ten blocked navigation labels with host (or scheme) and fixed reason. It intentionally omits path, query, fragment, user-info, cookies, and tokens. Existing blocked-navigation count remains.
- Preserved: `PlayerNavigationPolicy`, observed-player allowlist, three-hop cap, automatic activation timing, visited-page handling, and existing ad/tracker request blocking.
- Verification: JVM tests and CI are pending; the Git-data ref update itself did not create a push-triggered Actions run. A subsequent contents commit on this branch is needed to trigger CI for the accumulated branch state.
- Phone test: pending. The negative test must show the rejected target host and reason in `PLAYER_EXTRACT`.
- Status: diagnostic implementation committed; not accepted until CI and phone verification.


## 2026-12-05 — Web Hook Batch 1 (WH-001, WH-002, WH-014, WH-015, WH-021)

- Status: جاري — implementation and final CI succeeded; all five phone acceptance tests remain pending.
- Branch: `chatgpt/webhook-mediaflow-batch1`, created from `chatgpt/webhook-mediaflow-foundation` at `bdf4b6a35f703b19d1f86a0f3406c6abf1569d62`. No merge to main.
- Exact scope: WH-001 URL entry/HTTPS normalization; WH-002 embedded WebView JavaScript/DOM storage; WH-014 WebView download handoff to Android VIEW; WH-015 JavaScript popup WebView; WH-021 connectivity/offline route.
- Original source paths and functions read before implementation:
  - WH-001: `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `initializeLogic()`, URL-entry button listener.
  - WH-002: same file — `initialize()` and `initializeLogic()`, WebView settings.
  - WH-014: same file — `initialize()`, `DownloadListener.onDownloadStart()`.
  - WH-015: same file — `initialize()`, `WebChromeClient.onCreateWindow()`.
  - WH-021: `MainActivity.java` — `initializeLogic()`; `SketchwareUtil.java` — `isConnected()`; `NoWifiActivity.java` — `initialize()`.
- Implementation:
  - WH-001: `WebsiteUrlNormalizer.kt` adds HTTPS when scheme is absent; rejects unsupported schemes, malformed hosts and embedded user-info. Used by the new browser address field and source editor.
  - WH-002: `WebsiteBrowserScreen.kt` embeds WebView with JavaScript, DOM storage, database, zoom and image settings. Original file/content access capability is retained in this browser surface.
  - WH-014: browser WebView DownloadListener sends HTTP(S) download URLs to Android with `Intent.ACTION_VIEW`; diagnostics retain host only.
  - WH-015: `WebChromeClient.onCreateWindow()` creates a second WebView and presents it in a Compose Dialog; popup WebView reuses the ChromeClient for nested popups.
  - WH-021: `MainActivity` observes ConnectivityManager and routes to a dedicated Compose offline screen; network-state permission and pure connectivity policy added. No Pastebin request, package-name check, or remote kill-switch behavior was added.
- First commit of the batch was the requested safe blocked-navigation diagnostic improvement: `6d3475aadd50299f8a8dae7d06e5b960081c9d8c`. It records up to ten blocked targets as host/scheme plus reason; it omits path, query, fragment, user-info, cookies and tokens. `PLAYER_EXTRACT` receives the details through the existing result.detail path.
- Relevant implementation commits:
  - Diagnostics: `6d3475aadd50299f8a8dae7d06e5b960081c9d8c`; diagnostic test correction `7569bb0257882aa68ed8f6242ea654d2adc79730`, `f8c57b0664d6262cd68afc824e458c411aab47a6`.
  - WH-001 URL normalizer + JVM tests: `9131ce217241d60eaa84f8b8daacd3d1814f8ef1`.
  - WH-002/014/015 browser component: `2a8b9dc7cfe8cff865b004bc8966d16eb81e3699`; SourcesScreen integration `c127073e1e0e4ee9e5c280c15917b532bd8e5bab`; scope correction `aababef69953df4dfd21c7e04344b185cc52b3fb`; download diagnostic correction `c1756dea8fc8167a54c40452595a62c02da78316`; preservation settings/network semantics `ebfd09bdad3bc32bdb247bcb17b6560ecbbde1f6`; WebSettings setter correction `af68040677da33764bcb442d62925dd12c1f04c9`.
  - WH-021 network permission `eb53ce1adbc4828bbd3a9f86d93e2ea87633bbe4`; policy + JVM test `2403e1b5ced4d45494e6d6f62b2b636f389766f4`; MainActivity/offline route `124b438fec87f1e8e385da9164a382d84540db6b`.
  - Phone-test build version bump: `50df358bbcbb6d292dcb43beb27a08db137329d0` (versionCode 8).
- Final CI: run `47563014543`, commit `af68040677da33764bcb442d62925dd12c1f04c9`, conclusion **success**. Unit Tests, Assemble debug APK, and Upload debug APK all succeeded.
- Artifact: `mediaflow-debug-apk`, ID `15951241222`, digest `sha256:f9911a9ab33f29dff03d99292a230bf37f01ecc00d4c27f1d9a203760a51c0df`.
- Intermediate failures and corrections:
  - Initial diagnostic test expected an old URI scheme label; corrected to test a hostless JavaScript scheme and query redaction.
  - Browser Dialog was initially placed outside `SourcesScreen`; moved inside the composable.
  - Android `WebSettings.supportZoom` is a setter method, not a Kotlin property; changed to `setSupportZoom(true)`. Final run above passed.
- Preservation checks: `PlayerNavigationPolicy` allow/deny methods unchanged; `HiddenWebViewExtractor` changes only replace the two blocked-navigation counter increments with diagnostic recording. Automatic activation, its timing, visited-page handling and maxHops=3 remain unchanged. PlayerBatchController and existing extraction/playback paths were not edited.
- Phone tests: pending for all five capabilities. No capability is considered fully transferred or parity-verified until the user performs and reports its phone test.
- Remaining: run the five phone tests on the versionCode 8 APK; capture screenshots and Diagnostics logs; update each feature's phone result. Do not start Batch 2 before user approval.
- Complete: No.

### Event log — Batch 1
- 2026-12-05: Created isolated sub-branch from the approved foundation branch.
- 2026-12-05: Added blocked-navigation host/reason diagnostics as the first batch commit.
- 2026-12-05: Added URL normalization, embedded browser, Android download handoff and popup WebView.
- 2026-12-05: Added connectivity monitoring and dedicated offline screen without remote kill-switch or package-name checks.
- 2026-12-05: Final Android CI run 47563014543 succeeded; versionCode 8 APK artifact published. Phone verification remains pending.

## 2026-12-05 — Browser phone-test evidence update (build 77a8014)

- Confirmed by user on the MediaFlow app itself: entering the direct PDF URL `https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf` handed the user to the ordinary Chrome app. The in-app browser panel remained empty and continued showing its hint text.
- Expected behavior recorded for a future, separately authorized fix: MediaFlow should handle the direct file through its browser download/open flow (DownloadListener) rather than handing navigation to Chrome and leaving the in-app panel empty.
- Scope decision: this entry is evidence/ticket tracking only. No PDF download/open code was changed in this task.
- Popup test evidence from the earlier report is withdrawn as inconclusive: the screenshots for steps 3 and 4 were from ordinary Chrome, not MediaFlow. Popup behavior remains unverified; do not change popup code based on that report.
- Current approved fix in this task is visual only: make the browser screen background opaque so underlying screen titles do not show through around/behind the URL field. Implementation commit: `3eb405c63d657996bc116cbbd24b98fc1aa44954`; CI run `47568394497` was in progress when recorded.
- No Batch 2 work started.


## 2026-12-06 — Step 3b: captured-media list quality

- Status: جاري; source changes prepared on `chatgpt/webhook-mediaflow-batch1`; final CI and device verification pending.
- Scope: per-frame normalized URL deduplication with in-place refresh updates; suppress classified `.ts`, `.m4s`, and `.aac` media segments; associate HLS child playlists with a same-frame captured master when the child request Referer matches; selectable LTR technical details; larger scrollable list; Copy URL/Referer/Origin/User-Agent/cookies/custom headers plus one-line ffplay command.
- Changed: `WebsiteBrowserScreen.kt`; added `BrowserCapturedMediaPolicy.kt` and `BrowserCapturedMediaPolicyTest.kt`.
- Preserved: `mediaType(url, headers)` and Accept-header classification; no DRM/protection detection or labels; no signing-key, token-renewal, bypass, license, key-extraction or decryption changes.
- Verification: JVM tests added; CI and device checks pending. HLS association is Referer-based and does not parse playlist bodies. External-player header support varies; no VLC hint added.
- Complete: No.


## 2026-12-06 — Step 3b follow-up: single-item player controls

- Status: جاري — follow-up patch prepared on `chatgpt/webhook-mediaflow-batch1`; final CI and device verification pending.
- Starting branch tip: `f8532ba1be829ad6c3b2fac719bcb39f754474bb`.
- Existing CI run `47585164299` completed with failure before this follow-up. Its build log identified Kotlin compilation errors at `WebsiteBrowserScreen.kt:228`: `java.net.URI` has no `lastPathSegment`; the debug APK and artifact steps were skipped. This failure is recorded, not discarded.
- Follow-up changes: hide Media3 previous/next buttons for the single-item playback dialog; extract the item-count visibility rule into `BrowserPlayerNavigationPolicy` and add JVM tests for one vs multiple items; fix the URI path-segment compile error found by the prior CI.
- Copy formatter and full raw URL/header values are unchanged. No signing-key, token-renewal, protection-detection, or unrelated changes.
- New CI and artifact status: pending after push; device verification pending.
- Complete: No.


## 2026-12-06 — Step 3b correction: HLS variant grouping and raw request headers

- Status: جاري — one corrective commit on `chatgpt/webhook-mediaflow-batch1`; final CI and device verification pending.
- Scope: replace the invalid `java.net.URI.lastPathSegment` call with explicitly typed `runCatching<String>` using `URI.path`; fold same-frame HLS child/variant playlists into their master card as quality options; key expanded details by frame plus normalized URL; retain all replayable request headers and raw values.
- Explicitly dropped: previous/next player-control work (item E) was reverted completely, including its policy, UI changes, import, and test. No player navigation controls were changed.
- Header policy: excludes only Host, Connection, Content-Length, Transfer-Encoding, Accept-Encoding, and `sec-*`; Authorization, Cookie, X-MB-Token, session/token/auth-like names and other headers are retained verbatim. Copy keeps the complete raw URL and header values.
- Tests updated: raw header retention/exclusions, HLS master/variant grouping across rotating token query values with frame isolation, stable expansion identity, and raw Copy output.
- Type/API review: `java.net.URI.path` is used for Java URI path access; `android.net.Uri.parse` remains the Android URI parser for the download Intent. No Java URI `lastPathSegment` calls remain.
- CI: pending for this commit; no success claim until a final workflow conclusion and artifact publication are observed.
- Complete: No.


## 2026-12-06 — Step 3c: browser navigation, bounded capture panel, and HLS qualities

- Status: جاري — implementation prepared on `chatgpt/webhook-mediaflow-batch1`; CI pending.
- Confirmed causes: HLS child association depended on Referer matching the master URL; capture panel defaulted expanded with a fixed 360dp cap; popup WebViews were created; hardware Back did not use WebView history; Open did not call loadUrl on every tap; browser history controls were absent.
- Changes: fetch master manifests with captured headers and parse/resolve EXT-X-STREAM-INF variants; collapse the panel by default with a 40% screen-height cap and independent scrolling; deny popups and block cross-registrable-domain main-frame navigations without user gesture; use WebView history for Back; force loadUrl on every Open; add Back/Forward/Refresh controls.
- Tests: HLS relative URI/quality parsing and deduplication; URL normalization, registrable-domain and gesture policy.
- Constraints retained: unredacted Copy, Play on every captured item, no protection detection, no signing-key/token-renewal work, no merge to main.
- Complete: No.


## 2026-12-06 — Step 3d: non-obscuring capture overlay and row clarity

- Status: جاري — one corrective commit on `chatgpt/webhook-mediaflow-batch1`; CI and phone verification pending.
- Baseline: `a84a33610165ef70f454fb67280327173a8b360d`; prior CI run `47586112507` confirmed success with artifact `15960058596`.
- Confirmed causes: capture Card was a child of the browser's vertical `Column`, consuming layout height and shrinking WebView; HLS label selection preferred raw `NAME` values and therefore exposed numeric names; header counted only groups; row filename and vertically stacked action buttons competed for horizontal width; request-details link and expanded details block were still present.
- Changes: move browser content into a full-size `Box` and render capture panel as a top overlay (collapsed to a compact count row, expanded with bounded independent scrolling); format resolution labels as `Np`, numeric NAME fallback as `N kbps` when bandwidth exists; show media-group and variant-quality counts separately; constrain names to one ellipsized line and keep Play/Copy fixed-width side-by-side; remove request-details UI entirely.
- Tests: added JVM tests for numeric NAME with resolution, numeric NAME with bandwidth fallback, descriptive NAME fallback, and media/quality counts.
- Preserved: full raw URL and header values in Copy formatter; Play on master and every variant; no protection detection, signing-key/token-renewal changes, unrelated work, or merge to main.
- Complete: No.


## 2026-12-06 — Step 3d follow-up: compact horizontal qualities and per-site capture reset

- Status: جاري — small follow-up commit on `chatgpt/webhook-mediaflow-batch1`; new CI and device verification pending.
- Baseline: `09826c620b394c0dee8c99a4d4b1b248d85cf24a`; prior CI run `47590680105` completed successfully and published artifact `15962203901`.
- Clarifications implemented: capture rows contain only host/type (or quality label) plus Play and Copy; filename text removed; each group's quality options are a horizontal, side-scrollable strip with adjacent Play/Copy controls; explicit Open clears the current capture list; main-frame navigation clears it only when registrable domain changes; same-site navigation retains items.
- Library entries are not accessed or modified. Copy formatter remains untouched and unredacted.
- Tests: added coverage for same-site retention and cross-site clearing.
- API/call-site audit: pending final pre-commit check.
- Complete: No.


## 2026-12-06 — Step 3i: explicit save of browser captures to the library

- Status: جاري — implementation prepared on `chatgpt/webhook-mediaflow-batch1`; CI and runtime verification pending.
- Base: Step 3h `6da69847d6868a39beb2dfcdb0e60e9d2ee1ec9c`.
- Scope: explicit Save action, standalone `browser_captures` Room table, originating page URL, and a separate Captures view in Library.
- Persistence: full media URL and raw replayable header values (including Cookie/Authorization/token-like values) are retained in private local Room storage. They are not written to diagnostics, per-title JSON exports, backups, or Git. No token renewal/refresh behavior.
- Storage: idempotent save by exact media URL + source page URL; latest 500 captures retained. Captures have no source/title foreign keys and survive source/title deletion.
- Preservation: existing DOM/network dedupe, HLS master/branch display, and WebView threading paths are not intentionally changed.
- Verification: raw-header serialization unit test added. Room migration 4→5 and KSP schema generation require CI verification; device save/list/delete test pending.
- Complete: No.
