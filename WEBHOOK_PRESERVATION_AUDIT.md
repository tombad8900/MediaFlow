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

## 4. Weaknesses and risks confirmed in the decompiled code

| Area | Static finding | Required improvement |
|---|---|---|
| Cookie isolation | The page's cookie string is attached to every discovered asset request, including URLs on unrelated hosts. | Apply cookies only when the request URL is eligible for that cookie's domain/path; never forward the page cookie wholesale to third parties. |
| TLS validation | `RequestNetworkController` contains a trust-all X509TrustManager and hostname verifier. | Use platform/OkHttp default certificate and hostname validation. |
| HTTPS downgrade | On an exception during an HTTPS asset attempt, the retry path rewrites the URL to HTTP. | Never downgrade automatically; preserve HTTPS and report the failure. |
| Download bounds | The asset download loop reads until EOF without a clear per-file or aggregate byte limit. | Enforce per-response, per-file, per-site and total storage limits. |
| Content validation | The capture path accepts any response below HTTP 400 without validating MIME type or expected resource kind. | Validate response type, status, redirects and content signatures where appropriate. |
| WebView hardening | The original browser enables file/content access and JavaScript-created windows; it creates a dialog WebView for pop-ups. | Retain normal page functionality while isolating file access, blocking unsafe schemes and controlling pop-ups/navigation. |
| Native bridge | Page JavaScript can call `HTMLOUT.process`, which initiates native asset-download work from the supplied payload. | Use a narrowly scoped, validated bridge; validate origin, URL scheme, host policy, sizes and payload shape. |
| CSS dependency graph | Inline style text is included in the JavaScript payload, but the native handler reads HTML/base/assets and does not process the `styles` field. CSS-internal `url(...)` dependencies are not recursively captured. | Parse downloaded CSS and discover nested resources with cycle detection and strict bounds. |
| Dynamic resources | The DOM selector covers a limited set of attributes. It does not explicitly cover `srcset`, CSS background URLs, preload links, or arbitrary fetch/XHR resource activity. | Add bounded resource observation and attribute/CSS parsing without assuming every request is an asset. |
| Local archive integrity | Assets are flattened to basenames and HTML replacement is string-based. CSS references and more complex URL contexts can remain broken. | Preserve a deterministic resource map, collision-safe paths, correct relative rewriting and an archive manifest. |
| Storage model | The app requests broad legacy/shared-storage permissions and writes directly to the public storage root. | Use scoped storage/MediaStore or the Storage Access Framework with clear export controls. |

### Additional behavior requiring a separate decision

- `MainActivity` and both primary `HomeActivity` actions fetch remote JSON from a Pastebin URL and terminate the app when its `show` field is true. This is a remote kill-switch dependency, not a website-capture capability; it must not be carried into MediaFlow.
- A package-name anti-tamper check is present. It is not part of the media-capture engine and should not be copied blindly.
- The trust-all network controller exists in the APK, but no call to `startRequestNetwork` was found in the inspected MainActivity/HomeActivity paths. Treat its runtime use as unconfirmed; the unsafe implementation is nevertheless present.
- The original app's manifest enables cleartext traffic and targets API 28. MediaFlow must not inherit these legacy defaults without a specific, tested requirement.

## 4.1 Additional original-app behavior

- The launcher uses an animated splash screen (Lottie/gradient/shimmer), checks network connectivity, then opens the browser activity or a dedicated offline screen.
- The home activity includes a navigation drawer with creator/community links.
- A first-run dialog asks the user to open three social/community links; it records three clicks and then dismisses. The code does not verify that a user actually subscribed. This is an existing user-facing behavior and must be accounted for in the redesign rather than silently deleted.
- The WebView download listener hands download URLs to an external Android VIEW intent.


- The launcher checks network connectivity and routes to a dedicated `NoWifiActivity` when offline. Preserve a clear offline/error state in MediaFlow, but do not make the whole app unusable when offline if the local library can still be browsed.
- `SketchApplication` installs an uncaught-exception handler that opens a selectable crash-details dialog through `DebugActivity`.
- `SketchLogger` executes `logcat -c` at startup, then reads and broadcasts device logcat lines. This can clear system logs and expose unrelated device diagnostics; do not reproduce this implementation. MediaFlow's existing bounded, local, privacy-redacting diagnostic logger is the safer replacement.
- `FileUtil` and `SketchwareUtil` contain generated/general-purpose helper methods; no call to `FileUtil` was found in the inspected app-owned classes. Do not treat unused helper code as a required user-facing feature.

## 5. Initial mapping to MediaFlow

MediaFlow already has separate modules for HTTP extraction, hidden WebView extraction, media verification, browser playback, Brave filtering, Room persistence and title-file export. These should remain modular.

The original Web Hook capture workflow is broader than MediaFlow's current player extraction in one important respect: it archives a page and a set of its assets, whereas the current MediaFlow player extractor primarily discovers player pages and candidate media URLs. A capability-parity plan must therefore decide how to retain the useful page/resource-capture behavior without turning every website scan into an unbounded full-site mirror.

Potential gap to investigate next:
- The current hidden WebView extraction path follows only same-site player-page hops. Web Hook's visible browser can load external pages and the capture script records off-site iframe/resource URLs. MediaFlow should preserve discovery of legitimate third-party embedded player pages while using an explicit observed-host policy, bounded hops, cookie isolation and ad/tracker filtering. Do not simply remove all cross-site restrictions.

## 6. Non-regression rules

1. No original Web Hook capability is removed merely to simplify the MediaFlow implementation.
2. Every capability is classified as preserve, strengthen, redesign, or explicitly exclude as non-core/unsafe behavior.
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
