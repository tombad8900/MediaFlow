# Web Hook → MediaFlow Change Log

## 2026-12-05 — Batch 1: WH-001, WH-002, WH-014, WH-015, WH-021

- Work branch: `chatgpt/webhook-mediaflow-batch1`, forked from the approved foundation branch at `bdf4b6a35f703b19d1f86a0f3406c6abf1569d62`.
- Original evidence read before coding:
  - WH-001: `HomeActivity.initializeLogic()` URL button listener.
  - WH-002: `HomeActivity.initialize()` and `initializeLogic()` WebView settings.
  - WH-014: `HomeActivity.initialize()` / `DownloadListener.onDownloadStart()`.
  - WH-015: `HomeActivity.initialize()` / `WebChromeClient.onCreateWindow()`.
  - WH-021: `MainActivity.initializeLogic()`, `SketchwareUtil.isConnected()`, and `NoWifiActivity.initialize()`.
- Implemented:
  - URL entry normalizes missing schemes to HTTPS; same normalizer is used by the source editor.
  - Added an embedded WebView browser in Sources with JavaScript and DOM storage, original file/content access and related database/zoom/image settings.
  - Added Android `ACTION_VIEW` download handoff and JavaScript popup WebView dialogs.
  - Added ConnectivityManager monitoring and a dedicated Compose offline screen. The implementation contains no Pastebin request, package-name check, or remote kill switch.
  - Added safe blocked-navigation diagnostics: up to ten host/scheme + reason labels; no path, query, fragment, user-info, cookies or tokens.
- Code commits: `6d3475aadd50299f8a8dae7d06e5b960081c9d8c`, `9131ce217241d60eaa84f8b8daacd3d1814f8ef1`, `2a8b9dc7cfe8cff865b004bc8966d16eb81e3699`, `c127073e1e0e4ee9e5c280c15917b532bd8e5bab`, `eb53ce1adbc4828bbd3a9f86d93e2ea87633bbe4`, `2403e1b5ced4d45494e6d6f62b2b636f389766f4`, `124b438fec87f1e8e385da9164a382d84540db6b`, `ebfd09bdad3bc32bdb247bcb17b6560ecbbde1f6`, `50df358bbcbb6d292dcb43beb27a08db137329d0`, `af68040677da33764bcb442d62925dd12c1f04c9`.
- Final CI: `47563014543` — success; Unit Tests, Assemble debug APK and artifact upload succeeded. Commit: `af68040677da33764bcb442d62925dd12c1f04c9`.
- APK artifact: `mediaflow-debug-apk`, ID `15951241222`, SHA-256 `f9911a9ab33f29dff03d99292a230bf37f01ecc00d4c27f1d9a203760a51c0df`; versionCode 8.
- Intermediate CI failures were corrected: stale diagnostic assertion, misplaced browser dialog block, and incorrect WebSettings supportZoom property usage. Final CI passed after the corrections.
- Preservation: PlayerNavigationPolicy decisions, hidden-extractor activation timing, visited-page handling and three-hop limit unchanged; PlayerBatchController and existing extraction/playback flow untouched.
- Phone tests for all five capabilities remain pending. No parity-complete claim is made.

This is an evidence log, not a list of intentions. Record only changes and test results that actually occurred.

## 2026-12-05 — Continuity and preservation framework

### Project baseline
- Reference APK: Web Hook web.hook v1.0, versionCode 1.
- Reference APK SHA-256: 89833af12d8b06329803cd6cefa7a2354c387869d3eee1019025b66993e0f864.
- Development repository: tombad8900/MediaFlow.
- Isolated branch: chatgpt/webhook-mediaflow-foundation.
- Static audit: WEBHOOK_PRESERVATION_AUDIT.md.
- Feature matrix and integration map established in this documentation change.

### Existing implementation change recorded
- HiddenWebViewExtractor.kt was changed to accept explicitly observed external HTTP(S) player-page URLs as bounded extraction hops, while retaining the guard against unobserved top-level navigation.
- Code commit: b352fe7e08b031d99483bcf9ace387ee2418339e.
- KDoc commit: 8898e7600de8daa0d0254dc3f8a42e39fcad3e67.
- CI workflow branch configuration commit: 0a70c5dc1788fd48fccecc0458091412c897e3de.

### Verification
- GitHub Actions run 47552585696 completed successfully.
- Unit Tests: success.
- Assemble debug APK: success.
- Upload debug APK artifact: success.
- Artifact: mediaflow-debug-apk, ID 15947020010.
- Artifact digest: sha256:0171f6203bf91f26b1ef131ab4bae3666a235d61a78619fcf4f27d26261f2c52.
- Scope limitation: this CI run verifies the tested commit's unit-test/build pipeline. It does not prove runtime cross-host navigation, on-device behavior, or full Web Hook parity.

### Current open verification
- Positive test pending: observed external player page is followed within hop bounds.
- Negative test pending: unobserved external top-level navigation is blocked.
- No full feature has yet been marked parity verified in the matrix.

### Process rule
Every future code change must add its commit, affected feature IDs, transfer type, tests, results, and unresolved differences here. Keep chronological order newest first.

## 2026-12-05 — Testable external player navigation policy
- Added `PlayerNavigationPolicy`, a pure policy component shared by HiddenWebViewExtractor and JVM tests.
- HiddenWebViewExtractor now delegates hop eligibility, main-frame navigation permission, and blocked-host decisions to this policy; the behavior preserves HTTP(S)-only hops, exact observed external URL permission, same-site/subdomain handling, www canonicalization, visited-page rejection, blocked ad hosts, and configured hop limits.
- Added `PlayerNavigationPolicyTest` covering positive and negative policy cases, URL scheme validation, same-site compatibility, lookalike hosts, visited pages, hop bounds, and ad-host matching.
- Commits: `1b39ca6`, `c608c15`, `29749c5`, `5b02e95`, `5b117d5`, `10a10eb`.
- Verification at log time: CI run `47556057265` was still in progress. No passing test/build claim yet.
- Limitation: policy unit tests do not exercise Android WebView navigation callbacks or a live player-provider page. Device/runtime positive and negative tests remain open.


## 2026-12-06 — Step 3b: captured-media list quality

- Added per-frame normalized request identity for in-place refresh updates and suppression of classified segment/audio requests from the visible list.
- Added same-frame HLS child-to-master association when a child playlist Referer matches a captured playlist URL; this is request-context grouping, not manifest-body parsing.
- Increased the scrollable panel, removed URL clipping, added selectable LTR technical details, and added Copy output with playback headers and an ffplay command.
- Included Origin and permitted custom headers in Media3 playback request properties.
- Added JVM tests for normalization, frame separation, segment suppression, HLS parent association and copy formatting.
- Baseline CI `47582948010` succeeded on `139e91c9bf0104423e90280609571f4b5971143d`; step 3b CI and device verification are pending.
- VLC-specific guidance is omitted; UI notes that external players vary in header support.


## 2026-12-06 — Step 3i: explicit browser-capture persistence

- Added standalone `browser_captures` Room entity/DAO and migration 4→5.
- Added explicit Save action to captured media rows, including visible HLS master and variant rows; saved records appear in a dedicated Library Captures section.
- Stores the full media URL, originating top-page URL (frame/referer fallback), and raw replayable headers as JSON without redaction. Records remain local-only and are excluded from diagnostics and per-title JSON export.
- Table has no source/title foreign keys, deduplicates exact URL + source-page pairs, and is bounded to the latest 500 records.
- No token renewal or refresh behavior added.
- Initial CI run `47668926827` failed at Kotlin compilation because the public browser composable exposed internal `CapturedMediaRequest`; corrected by marking the composable internal. Unit tests and APK build were skipped in that failed run.
- Base: `6da69847d6868a39beb2dfcdb0e60e9d2ee1ec9c`. Corrected CI and device verification pending.
