# Web Hook → MediaFlow Integration Map

Last updated: 2026-12-05  
Reference repository: https://github.com/tombad8900/WebHook-Android-Analysis  
Target repository: https://github.com/tombad8900/MediaFlow  
Base branch: chatgpt/webhook-mediaflow-foundation
Batch 1 branch: chatgpt/webhook-mediaflow-batch1

## Purpose

Track implementation lineage and integration state. Copied/cloned means original implementation code/resources copied with provenance. Reimplemented means equivalent behavior written in MediaFlow-native code. Adapted means original logic modified for MediaFlow. Connected means reachable from the actual app workflow. Verified means tested against original behavior with evidence.

A file existing in the repository does not mean its feature is integrated.

## Architecture mapping — known at checkpoint

| Web Hook area | Original implementation evidence | MediaFlow area / known component | Transfer method | Connection status | Verification |
|---|---|---|---|---|---|
| URL entry and browser | `HomeActivity.initializeLogic()` URL button listener | `WebsiteUrlNormalizer.normalize()`, `WebsiteBrowserScreen`, `SourcesScreen` browser entry point | MediaFlow-native reimplementation | Connected from Sources screen via «فتح المتصفح»; source editor also normalizes missing schemes | JVM normalization tests pass; phone URL-entry/page-load test pending |
| Embedded WebView settings | `HomeActivity.initialize()` / `initializeLogic()` | `WebsiteBrowserScreen.createBrowserWebView()` | MediaFlow-native reimplementation | Connected from Sources screen; JavaScript and DOM storage enabled | CI success; phone JavaScript/DOM-storage test pending |
| WebView downloads | `HomeActivity.initialize()` — `DownloadListener.onDownloadStart()` | `WebsiteBrowserScreen.createBrowserWebView()` DownloadListener | MediaFlow-native reimplementation | HTTP(S) download URLs handed to Android via `Intent.ACTION_VIEW` | CI success; phone download handoff pending |
| WebView popups | `HomeActivity.initialize()` — `WebChromeClient.onCreateWindow()` | `WebsiteBrowserScreen.createBrowserWebView()` and popup Compose Dialog | MediaFlow-native reimplementation | Secondary WebView is displayed in an in-app dialog; ChromeClient reused for nested popups | CI success; phone `window.open()` test pending |
| Connectivity/offline routing | `MainActivity.initializeLogic()`, `SketchwareUtil.isConnected()`, `NoWifiActivity.initialize()` | `MainActivity` ConnectivityManager callback, `NetworkConnectivityPolicy`, `OfflineScreen` | MediaFlow-native reimplementation | Connected at Activity lifecycle; no Pastebin request and no package-name check | JVM connectivity test and CI pass; airplane-mode/reconnect phone test pending |
| External player hops | Observed player/iframe references in page | HiddenWebViewExtractor + PlayerNavigationPolicy | Adapted MediaFlow implementation with pure policy extraction | Shared policy is wired into hop selection, main-frame navigation, and blocked-host checks | JVM policy tests and CI pass; positive/negative WebView phone tests pending |
| Direct media validation | Same original capability not established; inspect call paths | MediaSourceVerifier | MediaFlow-native capability | Existing MediaFlow workflow | Not Web Hook parity proof |
| Background batch extraction | Direct Web Hook parity not established | PlayerBatchController | MediaFlow-native feature | Existing implementation documented elsewhere | Verify only if touched |
| Playback | Web Hook opens browser/player context; native playback not established | Media3 playback screen | MediaFlow-native extension | Existing MediaFlow workflow | Device verification separate |
| Ad filtering | Original APK behaviors/resources require full inventory | Brave filtering subsystem | Separate MediaFlow capability | Existing subsystem; relationship to Web Hook not established | Independent tests |
| Local persistence | Web Hook archives files; database behavior not established | Room entities/DAOs/repository | MediaFlow-native extension | Connected to library | Existing project verification; not Web Hook parity |
| Title JSON export | No confirmed Web Hook equivalent | Public Downloads/MediaFlow exporter | MediaFlow-native extension | Connected | User verification status in MASTER_TASKS |

## Provenance ledger

| Component / file | Origin | Action | Commit / evidence | Current conclusion |
|---|---|---|---|---|
| HiddenWebViewExtractor.kt | MediaFlow | Adapted | b352fe7e08b031d99483bcf9ace387ee2418339e | Allows explicitly observed cross-host HTTP(S) player pages while retaining unobserved-navigation guard and hop bounds |
| HiddenWebViewExtractor KDoc | MediaFlow | Documentation update | 8898e7600de8daa0d0254dc3f8a42e39fcad3e67 | Describes observed external player hops |
| PlayerNavigationPolicy.kt | MediaFlow | Extracted pure navigation policy for testability | 1b39ca6, 5b02e95, 5b117d5 | Centralizes HTTP(S), exact observed URL, same-site/www, hop-bound, revisit, and blocked-host decisions |
| PlayerNavigationPolicyTest.kt | MediaFlow | Added JVM policy regression tests | c608c15, 10a10eb | Positive/negative and boundary cases authored; CI execution pending at checkpoint |
| .github/workflows/android.yml | MediaFlow | CI branch configuration | 0a70c5dc1788fd48fccecc0458091412c897e3de | CI runs for isolated branch |
| Original Web Hook APK analysis | Separate reference repository | Decompiled/static analysis | APK SHA-256 89833af12d8b06329803cd6cefa7a2354c387869d3eee1019025b66993e0f864 | Evidence only; not source-code clone |

## Integration rules

1. Do not copy a decompiled package blindly. Identify app-owned code, dependencies, licenses, Android APIs, resources and call sites first.
2. Preserve original semantics and use cases when adapting architecture.
3. For every component record source path/class, target path/class, transfer method, dependencies, call site and test evidence.
4. Record compatibility shims and behavior differences explicitly.
5. A component is not connected until an actual app workflow invokes it and returns usable output.
6. A component is not verified until a named test passes; build alone is insufficient.
7. Keep the Web Hook reference repository unchanged during MediaFlow integration.
8. Preserve existing MediaFlow functionality and regression coverage.

## Required mapping fields

Original feature ID; original class/method/resource and evidence; target file/class/method; transfer type; dependencies and Android API implications; actual caller/entry point; input/output contract; test and result; commit SHA; remaining gaps and behavior differences.

## Batch 1 provenance and verification (2026-12-05)

| Feature | MediaFlow implementation | Main commits | CI | Phone status |
|---|---|---|---|---|
| WH-001 | WebsiteUrlNormalizer + browser address field + source editor normalization | `9131ce217241d60eaa84f8b8daacd3d1814f8ef1`, `c127073e1e0e4ee9e5c280c15917b532bd8e5bab` | Run `47563014543` success | Pending |
| WH-002 | JavaScript/DOM-enabled browser WebView | `2a8b9dc7cfe8cff865b004bc8966d16eb81e3699`, `ebfd09bdad3bc32bdb247bcb17b6560ecbbde1f6`, `af68040677da33764bcb442d62925dd12c1f04c9` | Run `47563014543` success | Pending |
| WH-014 | DownloadListener → Android ACTION_VIEW | `2a8b9dc7cfe8cff865b004bc8966d16eb81e3699` | Run `47563014543` success | Pending |
| WH-015 | Popup WebView + Compose Dialog | `2a8b9dc7cfe8cff865b004bc8966d16eb81e3699`, `c127073e1e0e4ee9e5c280c15917b532bd8e5bab` | Run `47563014543` success | Pending |
| WH-021 | Connectivity callbacks + dedicated offline screen | `eb53ce1adbc4828bbd3a9f86d93e2ea87633bbe4`, `2403e1b5ced4d45494e6d6f62b2b636f389766f4`, `124b438fec87f1e8e385da9164a382d84540db6b` | Run `47563014543` success | Pending |

The CI run above is for the cumulative branch head and validates the full Batch 1 source tree. It is not device parity evidence. No feature is marked fully transferred or verified until its phone acceptance test passes.


## Step 3b — browser media capture presentation and export (2026-12-06)

| Component | Target | Transfer | Caller | Verification |
|---|---|---|---|---|
| Per-frame request identity and segment suppression | `BrowserCapturedMediaPolicy.kt`, `WebsiteBrowserScreen.kt` | MediaFlow-native policy | WebView request observer callback | JVM tests added; CI pending |
| HLS child/master association | `BrowserCapturedMediaPolicy.kt`, `WebsiteBrowserScreen.kt` | Same-frame Referer association | Captured request list | JVM test added; depends on Referer matching captured master URL |
| Technical details and copy export | `WebsiteBrowserScreen.kt` | UI-native presentation/export | Captured-media card | CI and device test pending |


## Step 3i — explicit browser captures in Library (2026-12-06)

| Component | Target | Transfer | Caller | Verification |
|---|---|---|---|---|
| Standalone persistence | `BrowserCaptureEntity.kt`, `BrowserCaptureDao.kt`, `MediaFlowDatabase.kt`, `MediaFlowRepository.kt` | Room table with 4→5 migration and no title/source foreign keys | Explicit Save action | Header codec test authored; migration/build CI pending |
| Save UI | `WebsiteBrowserScreen.kt`, `SourcesScreen.kt` | User-triggered save of captured master or visible variant | Browser capture row | Device test pending |
| Library view | `MainActivity.kt` | Separate observing Captures section with delete action | Library navigation | Device test pending |
