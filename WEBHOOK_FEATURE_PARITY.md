# Web Hook → MediaFlow Feature Parity Matrix

Last updated: 2026-12-05  
Reference APK: web.hook v1.0, versionCode 1  
Reference repository: https://github.com/tombad8900/WebHook-Android-Analysis  
Development base branch: chatgpt/webhook-mediaflow-foundation
Batch 1 implementation branch: chatgpt/webhook-mediaflow-batch1

## Purpose and status rules

This is the authoritative inventory of observed original-app capabilities and their parity status in MediaFlow. Static discovery is not runtime proof; code changes are not integration proof; a successful APK build is not behavior-parity proof.

Allowed statuses:
- غير مفحوص — not investigated.
- تم تحليلها — original implementation understood from available evidence.
- تم استخراجها — original implementation/source artifact extracted.
- تم استنساخها — original implementation copied with traceable provenance.
- أُعيد تنفيذها — equivalent behavior implemented in MediaFlow using a different implementation.
- تم دمجها — connected to the actual MediaFlow application flow.
- تم اختبارها — passed a named test with recorded evidence.
- تحقق التكافؤ — behavior and relevant outputs verified against original Web Hook.
- غير محسوم — evidence is insufficient or runtime usage is unknown.

Never infer a later stage from an earlier one.

## Original capability inventory

| ID | Web Hook capability / observed behavior | Original evidence | MediaFlow counterpart | Current status | Required parity evidence |
|---|---|---|---|---|---|
| WH-001 | Enter website URL and normalize missing scheme to HTTPS | `HomeActivity.java` — `initializeLogic()`, URL button listener | `WebsiteUrlNormalizer.normalize()`; `WebsiteBrowserScreen`; `SourcesScreen.SourceEditorDialog` | أُعيد تنفيذها | JVM URL normalization tests pass in CI; phone URL-entry and page-load test pending |
| WH-002 | Embedded Android WebView with JavaScript and DOM storage | `HomeActivity.java` — `initialize()`, `initializeLogic()` | `WebsiteBrowserScreen.createBrowserWebView()` with JavaScript, DOM storage, database, zoom, image, and original file/content access settings | أُعيد تنفيذها | Phone test on a JavaScript + DOM-storage-dependent page pending |
| WH-003 | Capture current document HTML after page load | HTMLOUT bridge and documentElement.outerHTML | Full-page archive parity not proven | تم تحليلها | Capture same test page and compare DOM |
| WH-004 | JavaScript bridge HTMLOUT.process accepts capture payload | Decompiled bridge | Hidden WebView bridge differs; compatibility unproven | تم تحليلها | Payload schema and bridge tests |
| WH-005 | Discover link[href], script[src], img[src], source[src], video[src], audio[src] | Static capture script | Existing scanners/extractors may overlap; complete parity unproven | تم تحليلها | Per-selector fixture tests |
| WH-006 | Capture inline style text and base URL | Static capture payload | CSS/style capture mapping unknown | تم تحليلها | Style payload and relative URL tests |
| WH-007 | Resolve relative URLs, strip fragments, deduplicate resources | Static URL processing | Similar normalization exists; parity unknown | تم تحليلها | Same input/output fixture comparison |
| WH-008 | Download discovered assets with WebView UA and page cookies | Static download worker | HTTP extraction exists; archive asset behavior unproven | تم تحليلها | Authenticated and cross-host resource tests |
| WH-009 | Retry behavior including HTTPS-to-HTTP fallback | Static download worker | Exact counterpart unknown | تم تحليلها | Controlled HTTPS failure and fallback test |
| WH-010 | Filename from basename with collision suffixes | Static download worker | Archive asset naming unknown | تم تحليلها | Collision and query-variant fixtures |
| WH-011 | Rewrite captured HTML URLs to local filenames | Static audit | Full offline archive rewriting unproven | تم تحليلها | Local replay test |
| WH-012 | Per-host archive folder in public Web Hook directory | Static audit | Title JSON export exists; archive layout unproven | تم تحليلها | Android storage and external access test |
| WH-013 | Progress, successful filenames, failures and result dialog | Static audit | Diagnostics/progress exist; exact capture parity unknown | تم تحليلها | User-visible progress/result comparison |
| WH-014 | WebView download listener opens Android VIEW intent | `HomeActivity.java` — `initialize()`, `DownloadListener.onDownloadStart()` | `WebsiteBrowserScreen.createBrowserWebView()` installs `DownloadListener` and opens `Intent.ACTION_VIEW` for HTTP(S) download URLs | أُعيد تنفيذها | Phone test of an actual downloadable file and Android VIEW handoff pending |
| WH-015 | JavaScript-created popup window/dialog WebView | `HomeActivity.java` — `initialize()`, `WebChromeClient.onCreateWindow()` | `WebsiteBrowserScreen.createBrowserWebView()` creates a secondary WebView and displays it in a Compose Dialog | أُعيد تنفيذها | Phone test of a JavaScript `window.open()` popup and close lifecycle pending |
| WH-016 | CookieManager page cookie string passed to asset requests, including cross-host | Static audit | Cookie handling mapping unknown | تم تحليلها | Same-host and cross-host authenticated asset tests |
| WH-017 | Permissive TLS controller exists | RequestNetworkController; callers not fully traced | Runtime usage unknown | غير محسوم | Trace all call sites and runtime paths |
| WH-018 | HTTPS-to-HTTP retry path | Static audit | Counterpart unknown | تم تحليلها | Compatibility test and observable fallback |
| WH-019 | Accept responses below HTTP 400 without strict MIME gate | Static audit | Response handling differs; parity unknown | تم تحليلها | Nonstandard valid response fixtures |
| WH-020 | Animated launcher/splash flow | Lottie/gradient/shimmer resources | MediaFlow identity redesign; UX mapping pending | تم تحليلها | Record original behavior and approved redesign |
| WH-021 | Connectivity check and dedicated offline activity | `MainActivity.java` — `initializeLogic()`; `SketchwareUtil.java` — `isConnected()`; `NoWifiActivity.java` — `initialize()` | `MainActivity` ConnectivityManager callbacks, `NetworkConnectivityPolicy`, and dedicated Compose `OfflineScreen`; no package-name check or Pastebin request | أُعيد تنفيذها | JVM connectivity policy test passes in CI; airplane-mode/offline and reconnection phone test pending |
| WH-022 | Navigation drawer with creator/community links | Static audit | UI redesign mapping pending | تم تحليلها | Record destinations and approved mapping |
| WH-023 | First-run dialog with three community links and click-count state | Static audit | Counterpart unknown | تم تحليلها | First-run state and link behavior |
| WH-024 | Remote JSON flag can terminate app when show=true | Static audit; purpose unknown | Counterpart not mapped | تم تحليلها | Discover purpose, timing and failure semantics |
| WH-025 | Package-name anti-tamper check | Static audit | Counterpart not mapped | تم تحليلها | Trace purpose and expected behavior |
| WH-026 | Uncaught exception handler and crash-details dialog | Static audit | Central diagnostics exists; crash-dialog parity unknown | تم تحليلها | Controlled crash/report visibility test |
| WH-027 | SketchLogger clears logcat then reads/broadcasts device logs | Static audit | Central diagnostics is not assumed equivalent | تم تحليلها | Identify consumers, scope and behavior |
| WH-028 | Public storage access and export discoverability | Manifest and FileUtil | MediaStore Downloads/MediaFlow title JSON export exists | أُعيد تنفيذها جزئيًا | Verify all relevant exported artifacts |
| WH-029 | General helper methods in bundled/generated classes | Decompiled classes; call sites unknown | Not mapped | غير محسوم | Determine app-owned, reachable, user-relevant methods |

## MediaFlow work already evidenced

| Item | Evidence | Status |
|---|---|---|
| Hidden WebView external player-page hop expansion and navigation guard | Commits b352fe7e08b031d99483bcf9ace387ee2418339e, 29749c5d8effc7df04b9a2c0c08c408a6f39c468, and PlayerNavigationPolicy test commits | Policy extracted and wired; JVM tests added; CI/device behavior pending |
| CI build and Unit Tests for commit 0a70c5dc1788fd48fccecc0458091412c897e3de | Workflow run 47552585696: all steps success | CI-level test only |
| Debug APK artifact | Artifact ID 15947020010 | Built; not evidence of parity |

## Current next task

Complete the five Batch 1 phone acceptance checks on the APK from CI run `47563014543` (versionCode 8):
1. WH-001: enter `example.com`; verify it becomes `https://example.com` and loads inside MediaFlow.
2. WH-002: open a page whose interaction depends on JavaScript and DOM storage; verify its controls work and stored state survives reload where applicable.
3. WH-014: tap a direct downloadable file; verify Android receives an `ACTION_VIEW` handoff.
4. WH-015: open a JavaScript-created popup; verify a secondary WebView appears in a dialog and closes cleanly.
5. WH-021: disable all network connectivity; verify the offline screen appears, then restore connectivity and verify the app returns automatically.

The five features are reimplemented and connected, but none is marked phone-tested or parity-verified yet. Do not begin Batch 2 until the user authorizes it.

## Coverage rule

This inventory is provisional until the full decompiled APK, all app-owned classes, resources, manifest, and reachable call paths have been inspected. Add rows as new capabilities are discovered. No row may be deleted merely because it is inconvenient or unconventional. Any proposed behavior change requires purpose analysis and explicit user approval.

## Step 3b — MediaFlow browser capture list quality (2026-12-06)

- Status: source implementation prepared; CI and device verification pending.
- Added per-frame deduplication, suppression of classified media segments, Referer-based HLS child playlist association, selectable LTR request details and copyable playback headers/ffplay command.
- This is MediaFlow browser-capture UI work, not a claim of Web Hook feature parity.
