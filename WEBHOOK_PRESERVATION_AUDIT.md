# Web Hook Preservation Audit — Initial Static Findings

**Date:** 2026-12-05  
**Original app repository:** https://github.com/tombad8900/WebHook-Android-Analysis  
**APK:** `web-hook.apk`  
**APK size:** 6,094,608 bytes  
**APK SHA-256:** `89833af12d8b06329803cd6cefa7a2354c387869d3eee1019025b66993e0f864`  
**Analysis artifact:** GitHub Actions run `47548868853`, artifact `webhook-apk-static-review`

## 1. Evidence quality and limits

- JADX produced 2,163 Java source files and 935 resource files.
- JADX returned exit code 3 and reported one decompilation error. Most application code was still extracted, but the result is not a perfect source reconstruction.
- The decompiled manifest identifies package `web.hook`, version `1.0` / versionCode 1, minSdk 21 and targetSdk 28.
- Eleven application-owned Java files were found under `web.hook`; the larger source count includes bundled libraries and generated/decompiled classes.
- The workflow run is marked successful, but its feature-index step did not actually run: the artifact's `feature-index.txt` contains `rg: command not found`. The step suppressed that failure with `set +e` and `exit 0`. Therefore, the empty feature index is not evidence that features are absent.
- Findings below are static-code findings. They do not by themselves prove runtime behavior on every Android version or website. Device regression tests remain required.

## 2. Confirmed original user-facing workflow

1. The user enters a website URL.
2. The blue/primary action normalizes a missing scheme to HTTPS and opens the site in the embedded WebView.
3. The red capture action asks the page's JavaScript context to serialize the current document and its observed asset references.
4. The app downloads discovered assets into a per-host folder under `/storage/emulated/0/Web Hook/<host>/`.
5. It writes a local `index.html`, rewrites some original asset URLs to local filenames, and displays a progress/result dialog.

## 3. Confirmed technical capabilities to preserve

### Embedded browser and page execution

- Android WebView with JavaScript and DOM storage enabled.
- The browser loads user-supplied websites and exposes the current page URL.
- A JavaScript bridge named `HTMLOUT` accepts a serialized page-capture payload.
- The capture script reads `document.documentElement.outerHTML` after the page has loaded.
- It discovers references from `link[href]`, `script[src]`, `img[src]`, `source[src]`, `video[src]`, and `audio[src]`.
- It also collects inline `<style>` text and the current page base URL in the payload.

### URL and asset processing

- Relative asset URLs are resolved against the current page URL.
- URL fragments are removed and duplicate references are collapsed.
- Asset filenames are derived from URL path basenames; collisions receive numeric suffixes.
- The original HTML is rewritten using the successful URL-to-local-filename mapping.
- A local `index.html` is written after the asset download pass.

### Network and session context

- The capture path reads the WebView's User-Agent and the current page's CookieManager cookie string.
- Asset requests use HttpURLConnection with connect/read timeouts and a retry loop.
- The UI displays discovered-file count, progress, successful filenames and failures.

## 4. Behaviors and engineering characteristics requiring validation

**Important classification rule:** A behavior is not a defect merely because it is unconventional, permissive, or differs from current security recommendations. It is part of the original app's observed design until its purpose and runtime effect are understood. The user's instruction is to retain all existing functionality and strengthen actual weaknesses—not to remove behavior based on assumptions.

The following are observations and investigation targets, not authorization to delete or disable features:

| Area | Observed implementation | Investigation and strengthening direction |
|---|---|---|
| Cookie handling | The page CookieManager string is attached to discovered asset requests, including cross-host URLs. | Determine which sites/resources rely on this behavior. Preserve required cross-host session behavior. Improve cookie selection and diagnostics without breaking resources that depend on the existing behavior. |
| TLS validation | `RequestNetworkController` contains a trust-all X509TrustManager and hostname verifier. | Identify every caller and why this path exists. Preserve compatibility with the original use case while adding a stronger verified-connection path, clear diagnostics and an explicit fallback policy. Do not silently remove the existing mode. |
| HTTPS retry | On an exception during an HTTPS asset attempt, the retry path can rewrite the URL to HTTP. | Establish which sites require this fallback and whether it actually recovers resources. Preserve the capability as an explicit, observable fallback while improving warning, user control and failure reporting. |
| Download size | The asset loop reads until EOF without an evident per-file or aggregate limit. | Measure real download behavior and large-file cases. Add configurable limits, progress and resume/continue behavior without unexpectedly truncating existing valid downloads. |
| Response validation | The capture path accepts responses below HTTP 400 without strict MIME/signature checks. | Record real response types used by supported sites. Add classification and warnings while retaining legitimate nonstandard responses. |
| WebView settings | File/content access and JavaScript-created windows are enabled; pop-ups use a dialog WebView. | Determine which settings and popup flows are required by real target sites. Preserve those flows; strengthen isolation and controls without breaking them. |
| JavaScript bridge | Page JavaScript can call `HTMLOUT.process` to initiate native capture work. | Preserve the bridge's capture purpose and compatible payloads. Improve input validation, error reporting and origin/session handling after compatibility tests. |
| CSS dependencies | Inline style text is sent in the payload, but the native handler does not appear to process the `styles` field or recursively fetch CSS `url(...)` dependencies. | Verify whether this causes incomplete offline pages. If confirmed, extend dependency capture while retaining current resource handling. |
| Dynamic resources | The DOM selector covers common tags but does not explicitly cover `srcset`, CSS background URLs, preload links or all fetch/XHR activity. | Measure missed resources on representative sites, then add discovery methods without reducing existing selector coverage. |
| Archive naming/rewriting | Resources are flattened to basenames and HTML replacement is string-based. | Test filename collisions, query variants, CSS paths and local replay. Improve archive mapping while preserving existing output compatibility where users rely on it. |
| Storage | The app writes under the public `/storage/emulated/0/Web Hook/<host>/` location using legacy storage permissions. | Preserve the user's ability to access exported files. Improve compatibility with current Android storage APIs without changing output location or access unexpectedly. |

### Additional observed behavior requiring purpose discovery

- `MainActivity` and both primary `HomeActivity` actions fetch remote JSON from a Pastebin URL and terminate the app when its `show` field is true. This is an existing operational behavior. Its purpose, control semantics and expected availability must be documented and preserved unless the user explicitly approves a change. It may be strengthened with clearer status/error handling and a compatible local fallback, but must not be silently removed.
- A package-name anti-tamper check is present. Determine its purpose and expected behavior; preserve it unless the user explicitly directs otherwise.
- The trust-all network controller exists in the APK, but no call to `startRequestNetwork` was found in the inspected MainActivity/HomeActivity paths. Runtime use remains unconfirmed; trace all call sites before classifying it as active or unused.
- The original manifest enables cleartext traffic and targets API 28. Treat these as compatibility characteristics to investigate against actual sites and Android versions, not as automatic defects to delete.

## 4.1 Additional original-app behavior

- The launcher uses an animated splash screen (Lottie/gradient/shimmer), checks network connectivity, then opens the browser activity or a dedicated offline screen.
- The home activity includes a navigation drawer with creator/community links.
- A first-run dialog asks the user to open three social/community links; it records three clicks and then dismisses. Preserve this existing first-run flow and its state behavior in the redesign unless the user explicitly requests a change.
- The WebView download listener hands download URLs to an external Android VIEW intent.


- The launcher checks network connectivity and routes to a dedicated `NoWifiActivity` when offline. Preserve a clear offline/error state in MediaFlow, but do not make the whole app unusable when offline if the local library can still be browsed.
- `SketchApplication` installs an uncaught-exception handler that opens a selectable crash-details dialog through `DebugActivity`.
- `SketchLogger` executes `logcat -c` at startup, then reads and broadcasts device logcat lines. Record this as an intentional observed diagnostic behavior and investigate what relies on it. Preserve its useful diagnostic capability; improve scope, controls and log handling only after confirming compatibility.
- `FileUtil` and `SketchwareUtil` contain generated/general-purpose helper methods; no call to `FileUtil` was found in the inspected app-owned classes. Do not treat unused helper code as a required user-facing feature.

## 5. Initial mapping to MediaFlow

MediaFlow already has separate modules for HTTP extraction, hidden WebView extraction, media verification, browser playback, Brave filtering, Room persistence and title-file export. These should remain modular.

The original Web Hook capture workflow is broader than MediaFlow's current player extraction in one important respect: it archives a page and a set of its assets, whereas the current MediaFlow player extractor primarily discovers player pages and candidate media URLs. A capability-parity plan must therefore decide how to retain the useful page/resource-capture behavior without turning every website scan into an unbounded full-site mirror.

Potential gap to investigate next (not an approved restriction or removal):
- The current hidden WebView extraction path follows only same-site player-page hops. Web Hook's visible browser can load external pages and the capture script records off-site iframe/resource URLs. MediaFlow should preserve discovery of legitimate third-party embedded player pages while using an explicit observed-host policy, bounded hops, cookie isolation and ad/tracker filtering. Do not simply remove all cross-site restrictions.

## 6. Non-regression rules

1. No original Web Hook capability is removed merely to simplify the MediaFlow implementation.
2. Every observed capability and behavior is classified as preserve, strengthen or redesign. Nothing is excluded or removed without the user's explicit approval.
3. Keep a feature matrix linking each original capability to MediaFlow implementation and its verification evidence.
4. Do not count a player-page URL as a verified direct media stream.
5. Do not treat a successful APK build as proof of functional parity.
6. Keep Web Hook analysis and MediaFlow development in separate repositories.
7. All changes for this work remain on the isolated MediaFlow branch until tests and review support promotion.

## 7. Next review tasks

- Inspect the complete decompiled `HomeActivity` capture/download worker and supporting `FileUtil` behavior.
- Inspect all Web Hook-owned classes and relevant XML/resources for additional user-facing capabilities.
- Correct the analysis workflow's broken feature-index command and preserve the JADX diagnostic output.
- Compare Web Hook's capture path against MediaFlow's `HttpPlayerExtractor`, `HiddenWebViewExtractor`, `MediaSourceVerifier` and player WebView.
- Build a feature-parity matrix and a regression test plan before modifying runtime code.
