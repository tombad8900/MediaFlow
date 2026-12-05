# MediaFlow — Project Master Plan

## 1. Project Identity

- Name: MediaFlow
- Platform: Android
- Repository: https://github.com/tombad8900/MediaFlow
- Development environment: Termux
- Application language: Kotlin
- UI framework: Jetpack Compose
- Product type: Personal media discovery and organization application
- Monetization: No advertisements, subscriptions, or paid services.

## 2. Vision

MediaFlow collects and organizes information about movies and TV series from multiple websites added by the user.

The user adds sources, MediaFlow scans them, discovers available titles and episodes, extracts available player/source information, and presents the results in one organized library.

The application must remain focused on this purpose. Avoid unrelated features, unnecessary AI features, cloud accounts, social features, and recommendation systems.



## 2.1 Web Hook foundation and preservation strategy

On 2026-12-05, the user explicitly authorized review of the separate Web Hook APK-analysis repository and approved using the original Web Hook application as the technical foundation for MediaFlow.

This changes the implementation strategy:
- Preserve the useful capabilities and behavior already present in Web Hook; do not weaken or remove them for convenience.
- Strengthen proven weaknesses before or while integrating them, including cookie isolation, TLS validation, redirect safety, bounded downloads, resource completeness and WebView bridge security.
- Redesign the application identity and user experience as MediaFlow without sacrificing the underlying capabilities.
- Keep Web Hook analysis and MediaFlow development in separate repositories.
- Treat decompiled APK output as evidence, not as complete original source code; verify behavior through tests and device checks.
- Maintain a capability-parity matrix and regression evidence for every preserved capability.
- Do not remove, disable, narrow or replace any observed Web Hook behavior merely because it is unconventional or conflicts with general security preferences. First establish its purpose and verify its real-world use. Strengthen through better reliability, diagnostics, controls, compatibility and optional enhanced paths while retaining the original behavior and its use cases. Any removal or behavior change requires the user's explicit approval.

## 3. Core User Workflow

1. Add one or more websites.
2. Configure automatic scanning or start a manual scan.
3. Discover movies, series, seasons, and episodes.
4. Extract available media-player and stream information.
5. Generate and maintain one independent local data file for every discovered movie or series, containing its metadata, episode structure when available, and associated player entries.
6. Display discovered titles in the main library.
6. Open a title to view its details, episodes, and available sources.
7. Play supported media internally or open the relevant player page.
8. Edit or remove sources and manage their collected results.
9. Back up and restore the local library.

## 4. Main Application Sections

The application uses a bottom navigation bar.

### 4.1 Home / Library
- Display discovered movies and series.
- Show recently discovered titles.
- Search the local library.
- Filter by movies and series.
- Open title details.
- Avoid duplicate entries when multiple sources describe the same title.

### 4.2 Sources / Websites
- Add multiple website sources.
- Edit source address and settings.
- Delete a source.
- Enable or disable a source.
- Show scan status and last scan time.
- Start a manual scan.
- Configure automatic scanning.
- Show scan errors without hiding other successful results.

### 4.3 Search and Categories
- Search discovered titles.
- Filter by type and available metadata.
- Browse locally collected categories.
- Search must operate on the local library without requiring a network request.

### 4.4 Title Details
For movies:
- Title and available metadata.
- Artwork when available.
- Description and release information when available.
- Sources associated with the title.
- Available player entries.

For series:
- Series details.
- Seasons.
- Episodes within each season.
- Available sources and player entries per episode.

### 4.5 Settings
- Scan behavior and scheduling.
- Browser and playback behavior.
- Ad-blocking controls.
- Backup and restore.
- Storage and application information.

## 5. Source Management

A source represents a website added by the user.

Each source should support:
- Unique local identifier.
- Website URL.
- Display name.
- Enabled/disabled state.
- Scan configuration.
- Last scan timestamp.
- Last scan result.
- Error details when applicable.

Multiple sources must be supported.

Removing a source must remove its source-specific relationships and extracted player entries. A title must only be deleted when no other source still references it.

Editing a source must not accidentally erase unrelated titles or data belonging to other sources.

## 6. Scanning Engine

The scanning engine is responsible for discovering relevant content from configured websites.

Required capabilities:
- Manual scanning.
- Automatic scanning.
- Multiple source support.
- Scan progress and status.
- Duplicate detection.
- Error handling per source.
- Safe cancellation.
- Respect for Android background execution limits.

The implementation should support different website structures through a modular extraction architecture rather than assuming every website uses the same HTML layout.

### Discovery stages
1. Fetch or open the source.
2. Identify relevant pages and navigation links.
3. Identify movie and series pages.
4. Extract available title metadata.
5. Identify seasons and episodes.
6. Discover player pages and media references.
7. Normalize and store the results.
8. Record scan status and errors.

Static pages may be processed using HTTP and HTML parsing. Dynamic pages may require the embedded WebView.

Do not assume that a website can always be scanned automatically. Record unsupported structures and provide clear error information.

## 7. Player and Media Extraction

MediaFlow should associate discovered players with the correct movie or episode.

Store, when available:
- Player page URL.
- Media URL.
- Source website.
- Related title or episode.
- Media type or format.
- Relevant non-secret request headers, only when required and safe.
- Discovery timestamp.
- Availability or last-check status.

Supported media possibilities include:
- HLS.
- MP4.
- DASH when supported by the selected playback stack.
- Embedded player pages.

Do not assume every extracted URL is directly playable. Some URLs require a webpage context, temporary session, or supported browser behavior.

Do not store account passwords or expose private tokens in logs, backups, or repository files.

### Independent per-title files
- In addition to Room, MediaFlow must automatically create one independent local data file for every discovered movie or series; the user must not manually create or populate these files.
- Each file must contain the title's stable local identifier, title metadata, source references, seasons/episodes when available, and all player entries associated with that title or its episodes.
- Use a documented, versioned machine-readable format (initially JSON) and a stable per-title filename/identifier. Update the same file when metadata or player entries change; do not create duplicates on every scan.
- Write updates atomically and keep the database as the source of truth; provide a reproducible export/regeneration path if a file is missing.
- Do not include passwords, cookies, authorization headers, or private/temporary secrets in the files. Expiring URLs must be marked as potentially temporary rather than treated as permanent.

### Player extraction automation acceptance requirements
- Extraction must run without a visible dialog, browser window, or manual page interaction.
- Attempt a bounded direct HTTP request first and inspect static HTML for iframe/embed/video/source elements and HLS/DASH/MP4 references.
- If evidence indicates JavaScript-built player content, use a non-visible WebView probe with a fixed timeout; do not display it as application UI.
- Block pop-up creation and off-site top-level navigation. Apply a generic ad/tracker host filter to WebView requests and ignore blocked requests; never click page elements.
- Run extraction for saved titles as a rate-limited background batch with pause/resume controls and visible progress. Respect Android background execution limits and preserve progress across interruption.
- Export each title JSON to a user-accessible Downloads/MediaFlow location. Include the full absolute path in diagnostics and provide an in-app open/share action.
- Emit one diagnostic completion record per title containing titleId, candidate count, saved count, elapsed seconds, and full exported file path. Also record extraction method (HTTP or hidden WebView), timeout, blocked request count, and failure reason without logging secrets.
- Acceptance is not met until at least one title from each of the five user-supplied test sources has a correctly associated player, no visible extraction window, and a JSON file verified openable outside MediaFlow with title, source page URL, and player list.

## 8. Embedded Browser

The embedded browser is an internal component used for:
- Scanning dynamic websites.
- Loading player pages that construct their player or media URL through JavaScript; after normal page execution, inspect accessible DOM/player attributes and browser resource information for candidate media URLs, without bypassing authentication, DRM, CAPTCHA, or access controls.
- Loading pages that require JavaScript.
- Opening player pages when direct playback is unavailable.
- Supporting websites that depend on browser context.

It is not a separate general-purpose browsing section.

The browser should:
- Keep navigation within the relevant workflow.
- Report loading and playback errors.
- Support required JavaScript where appropriate.
- Avoid unnecessary permissions.
- Provide a clear way to return to the application.
- Keep website data isolated as reasonably supported by Android WebView.

Use Android WebView initially. Keep browser-related code behind a component boundary so the implementation can evolve if testing demonstrates that another engine is necessary.

## 9. Ad Blocking

Ad blocking is a core requirement, not an optional unrelated add-on.

It should be considered during:
- Website scanning.
- Embedded browser navigation.
- Player-page loading.
- Media viewing.

Implementation must be based on tested filtering techniques and documented compatibility behavior.

Requirements:
- Maintain a clear filtering component.
- Allow filtering rules to be updated.
- Avoid blocking essential website functionality.
- Handle false positives.
- Provide a way to disable filtering for troubleshooting.
- Test representative websites and player pages.

Important limitation: no implementation can guarantee that every website will remain unaware of filtering or that all advertisements and tracking mechanisms will always be blocked. Do not bypass DRM, authentication, or access restrictions.

Implement and verify this subsystem within MediaFlow. Do not inspect or reuse code from other repositories unless the user explicitly authorizes that work.

## 10. Playback

Use Android Media3 / ExoPlayer for supported direct media streams.

Playback behavior:
- Play compatible direct media URLs internally.
- Support HLS and MP4 where compatible.
- Support DASH only where the chosen Media3 configuration and stream permit it.
- Open embedded player pages in the internal WebView when direct playback is not possible.
- Offer external application handling when appropriate.
- Associate playback entries with their title, episode, and originating source.
- Show understandable errors for unsupported or expired streams.

DRM support is not assumed. Do not claim compatibility until it is implemented and tested.

## 11. Local Data and Database

Use Room over SQLite for persistent local storage.

Initial logical entities:

### WebsiteSource
Stores configured websites and scan settings.

### MediaTitle
Stores movies and series with normalized metadata.

### Episode
Stores series episodes and season information.

### SourceTitle
Associates a title with one or more websites.

### MediaPlayer
Stores player pages and media references associated with titles or episodes and their source.

### ScanHistory
Stores scan timestamps, outcomes, and relevant error information.

Relationships must support the same title being discovered on multiple websites.

Use stable identifiers and normalized URLs where possible. Duplicate detection must not merge unrelated titles simply because their names are similar.

### Deletion rules
- Deleting a website removes its own associations and player records.
- Preserve a title if another source still references it.
- Delete an orphaned title and its dependent records only when no source references it.
- Deleting one player entry must not delete other entries for the same title.

## 12. Backup and Restore

Support local backup and restore.

Backup should include:
- Database records.
- Source definitions.
- Title and episode metadata.
- Player/source associations.
- Relevant application settings.

Backup must not expose secrets or private authentication data.

Requirements:
- Export to a user-accessible location.
- Restore from a previously created backup.
- Validate backup structure before restoration.
- Avoid silently overwriting current data.
- Report success or failure clearly.

Cloud synchronization is outside the initial scope.

## 13. Privacy and Security

- Store the library locally.
- Do not upload user data to an external server.
- Do not include tokens, passwords, cookies, or private data in Git.
- Avoid logging sensitive request headers.
- Request only necessary Android permissions.
- Validate imported backup files.
- Treat website content as untrusted input.
- Use HTTPS where supported.
- Do not bypass authentication, DRM, or access controls.

## 14. Proposed Technical Architecture

Initial technology choices:

- Kotlin.
- Jetpack Compose.
- Android WebView.
- Room / SQLite.
- WorkManager for scheduled background work.
- OkHttp for HTTP requests.
- Jsoup for static HTML parsing.
- AndroidX Media3 / ExoPlayer for direct playback.
- DataStore for application preferences.
- Coroutines for asynchronous operations.

Architecture should separate:
- UI and navigation.
- Local data and repositories.
- Website source management.
- Scanning and discovery.
- Metadata extraction.
- Player extraction.
- Ad filtering.
- Browser integration.
- Playback.
- Backup and restore.

Keep website-specific extraction logic modular. Avoid placing the entire scanning engine inside UI screens.

Technical versions and dependency compatibility must be checked against the actual Android build environment before implementation. The initial Phase 1 scaffold currently uses AGP 9.4.0, Kotlin Compose plugin 2.5.0, Gradle Wrapper 9.8.1, Compose BOM 2026.09.00, compileSdk 37, targetSdk 36, and provisional minSdk 26. Treat these as scaffold settings until the first Termux build verifies them; minSdk and targetSdk remain subject to explicit compatibility review.

## 15. UI and Design Principles

- Original visual identity, not a copy of another application.
- Arabic and RTL support from the beginning.
- Clear navigation and readable layouts.
- Consistent components and spacing.
- Responsive layouts for different screen sizes.
- Loading, empty, success, and error states.
- Main library is the primary destination.
- Bottom navigation is the approved navigation model.
- No separate manual browsing section.
- Approved initial visual direction: restrained "MediaFlow" wordmark, with "Media" in navy and "Flow" in teal; do not show a descriptive tagline beneath the name.
- Initial palette: deep navy, teal accent, and a light neutral background; refine only when implementation review demonstrates a need.

- Original visual identity, not a copy of another application.
- Arabic and RTL support from the beginning.
- Clear navigation and readable layouts.
- Consistent components and spacing.
- Responsive layouts for different screen sizes.
- Loading, empty, success, and error states.
- Main library is the primary destination.
- Bottom navigation is the approved navigation model.
- No separate manual browsing section.

## 16. Development Phases

### Phase 0 — Repository and specification
- Create the independent GitHub repository.
- Store the master plan and project instructions.
- Confirm the approved product scope and development rules.
- Keep all development and inspection within the MediaFlow repository.

### Phase 1 — Android foundation
- Verify Android SDK, Java, Gradle, and Kotlin compatibility.
- Create the Android project.
- Configure application identity and build settings.
- Establish Compose navigation and RTL foundations.
- Produce and verify a working debug build.

### Phase 2 — Local library
- Implement Room entities and relationships.
- Implement repositories.
- Build the main library and title details.
- Verify duplicate and deletion behavior.

### Phase 3 — Website management
- Add, edit, enable, disable, and delete websites.
- Implement source status and scan history.

### Phase 4 — Discovery engine
- Implement static page scanning.
- Add modular extraction.
- Add dynamic WebView scanning.
- Verify results against real test sources.

### Phase 5 — Player extraction
- First deliver a one-title proof, then meet the five-source acceptance matrix before crawl-prioritization work resumes.
- Extraction must be fully automatic and invisible: bounded HTTP/HTML inspection first, then a hidden non-UI WebView fallback only when JavaScript execution is required.
- Keep extraction site-independent through generic HTML, iframe, media URL, DOM, and browser-resource inspection; no hardcoded site-specific selectors or host branches.
- Block pop-ups, off-site top-level navigation, and generic ad/tracker requests in WebView without clicking page elements or bypassing access controls.
- Run saved-title extraction as a rate-limited background batch with pause/resume and progress; export each title JSON to user-accessible Downloads/MediaFlow with open/share access.
- Log titleId, candidates, saved count, elapsed seconds, extraction method, blocked request count, result, and full exported path for every title.
- Associate players with titles and episodes.
- Handle supported media references and mark temporary/expiring references as such.
- Verify browser fallback.

### Phase 6 — Ad filtering
- Inspect and adapt verified reference implementations.
- Integrate filtering into scanning and browser workflows.
- Test compatibility and false positives.

### Phase 7 — Playback
- Integrate Media3.
- Implement WebView and external playback fallbacks.
- Verify supported formats and error states.

### Phase 8 — Backup and hardening
- Implement export and restore.
- Test deletion, recovery, data integrity, and failure handling.
- Verify privacy and permissions.

### Phase 9 — Release readiness
- Test on the target Android device.
- Fix blocking defects.
- Document limitations and build instructions.
- Produce a verified release build.

## 17. Acceptance Criteria

The application is not considered complete until:
- It builds successfully.
- Multiple websites can be managed.
- Manual and automatic scanning work within Android constraints.
- Discovered titles appear in the library.
- Series and episodes are represented correctly.
- Player entries are associated with the correct content.
- Supported direct media can play.
- Embedded player pages can open when needed.
- Ad filtering is integrated and tested.
- Deleting a source preserves data belonging to other sources.
- Backup and restore work.
- RTL and Arabic UI are usable.
- No private secrets are committed to Git.

## 18. Risks and Known Limitations

- Website layouts vary and can change without notice.
- Some sites render content dynamically.
- Some media URLs expire or require session context.
- Android may defer background tasks.
- WebView behavior differs across Android versions.
- Ad filters can cause false positives or break player pages.
- Some streams are unsupported by Media3.
- DRM and protected playback are not guaranteed.
- Automatic discovery cannot be guaranteed for every website.

Record each verified limitation and its reproduction steps rather than hiding failures.

## 19. Confirmed Product Decisions

| Decision | Approved value |
|---|---|
| Application name | MediaFlow |
| Platform | Android |
| Website sources | Multiple |
| Scan mode | Automatic, with manual control |
| Main destination | Library of discovered titles |
| Browser | Embedded; scanning and playback only |
| Navigation | Bottom navigation |
| Player behavior | Internal and external/browser fallback |
| Backup | Local export and restore |
| Ad blocking | Integrated core subsystem |
| Database | Local |
| Monetization | None |
| Cloud account | Not required |
| Design | Original, RTL-first |

## 20. Open Technical Decisions

The following are implementation decisions, not reasons to delay the project:
- Exact Android minimum SDK.
- Compatible dependency versions.
- Final Room schema and migration strategy.
- Scanning concurrency and resource limits.
- Website-specific extraction interfaces.
- Ad-filter engine and rule format.
- Exact backup file format.

Resolve these through repository inspection, compatibility checks, and working prototypes. Document the reason for each decision.

## 21. Change Control

- Preserve the original product vision.
- Do not add features outside the defined scope without explicit approval.
- Inspect existing code before changing it.
- Prefer small, verifiable implementation steps.
- Do not mark a task complete without evidence.
- Record failed approaches and their reasons.
- Keep the master plan updated when an approved decision changes.


## 22. Central Diagnostics and Local Event Logs

MediaFlow includes a shared local diagnostic timeline accessible from Settings.

Requirements:
- Record timestamped application events with severity, subsystem/category, event name, and relevant non-sensitive details.
- Use one central logging service across scanning, source management, browser, ad filtering, playback, database, backup, and background work.
- Record operation start, meaningful stages, completion, warnings, failures, and exception type/message where safe.
- For every scanned page, capture the HTTP status, response content type, final host/path after redirects, discovered anchor count, metadata extraction count, and a specific reason when the page is skipped (non-success HTTP, missing body, non-HTML response, size limit, off-site redirect, or exception). Do not log credentials, cookies, or sensitive query values.
- Keep diagnostics separate from user-facing scan history.
- Allow viewing event details, copying one event or the full log, exporting a text file, deleting individual events, and clearing all events.
- Store events locally in Room; no diagnostic upload or cloud reporting.
- Redact passwords, tokens, cookies, authorization values, API keys, and sensitive URL query parameters before persistence.
- Bound event size and retained history to prevent unbounded database growth.
- Preserve existing user data through explicit Room migrations when adding diagnostic storage.
- Do not claim complete subsystem coverage until each subsystem has been instrumented and verified.


## 23. Listing Page Classification

The generic metadata extractor must distinguish individual title/detail pages from listing routes. Pages whose path identifies a category, genre, latest/popular/upcoming collection, search, archive, or general TV-series listing must not be stored as individual movie or series records merely because their URL slug contains words such as "movie", "film", "series", or their Arabic equivalents. Keep this rule route-based and site-independent; do not add hardcoded selectors for individual test websites. Verify it against both movie/series detail URLs and category/listing URLs before treating the extractor as stable.


## Web Hook continuity records

The following files are the required continuity record for the Web Hook integration. Read them before each work session and update them after each meaningful implementation or verification:
- MASTER_TASKS.md — current task, exact progress, failures, lessons and resume point.
- WEBHOOK_FEATURE_PARITY.md — original capability inventory and per-feature parity state.
- INTEGRATION_MAP.md — original-to-target code mapping, transfer method, callers and evidence.
- PRESERVATION_RULES.md — no-removal/no-behavior-change rules and approval gates.
- CHANGELOG.md — chronological commits, CI/device tests, outcomes and remaining differences.
- WEBHOOK_PRESERVATION_AUDIT.md — static reverse-engineering findings and evidence limitations.

A feature is complete only when its behavior is connected to the real MediaFlow workflow and the defined parity tests pass. A build or copied file alone is not parity evidence.
