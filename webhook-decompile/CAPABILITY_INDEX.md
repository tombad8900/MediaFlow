# Web Hook — Capability Index (29)

**Source branch:** `webhook-decompile-output`  
**APK:** `webhook-decompile/web-hook.apk`  
**Decompile snapshot:** JADX 1.5.2; prior published output commit `7ea497670536857cc62f997c8d804ae5e7470b69`  
**Inventory source:** `WEBHOOK_FEATURE_PARITY.md` on `chatgpt/webhook-mediaflow-foundation`  
**Scope:** This maps the 29 already-inventoried behaviors to files actually present in the published decompile. It is static evidence, not runtime verification.

Paths below are repository-relative and begin with `webhook-decompile/decompiled/`.

| ID | Capability | Decompiled files / classes | Evidence read in source | Confidence | قرار الدمج |
|---|---|---|---|---|
| WH-001 | URL entry and missing-scheme normalization | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `HomeActivity.initialize()`, URL-entry button listener | Reads `edittext1.getText().toString().trim()`; if it does not start with `HttpHost.DEFAULT_SCHEME_NAME` (`http`), prefixes `https://`; then calls `webview1.loadUrl(strTrim)`. | عالية | — |
| WH-002 | Embedded WebView with JavaScript and DOM storage | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `HomeActivity.initialize()`, `initializeLogic()` | Calls `setJavaScriptEnabled(true)`, `setDomStorageEnabled(true)`, `setAllowFileAccess(true)`, `setAllowContentAccess(true)`, and database/zoom settings. | عالية | — |
| WH-003 | Capture current document HTML after page load | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — capture button listener | JavaScript assigns `document.documentElement.outerHTML` to `html`, adds `location.href` as `base`, and sends JSON to the bridge. | عالية | — |
| WH-004 | JavaScript bridge `HTMLOUT.process` | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `HomeActivity.AnonymousClass10.process(String)` | Method is annotated `@JavascriptInterface`; calls `runOnUiThread(new AnonymousClass1(str))`. Bridge registered as `HTMLOUT`. | عالية | — |
| WH-005 | Discover link/script/image/source/video/audio references | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — capture button JavaScript | Exact selector: `link[href],script[src],img[src],source[src],video[src],audio[src]`; pushes each node's `href` and/or `src`. | عالية | — |
| WH-006 | Capture inline style text and base URL | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — capture button JavaScript | `Array.from(document.querySelectorAll('style')).map(n=>n.innerText)`; payload contains `styles` and `base: location.href`. | عالية | — |
| WH-007 | Resolve relative URLs, remove fragments, deduplicate | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `AnonymousClass10.AnonymousClass1.run()` | Uses `new URL(new URL(str), strTrim).toURI().normalize().toString()`; removes substring beginning at `#`; inserts into `LinkedHashSet`. On resolution exception it inserts the original string. | عالية | — |
| WH-008 | Download assets using WebView UA and page cookies | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset-download worker inside `AnonymousClass10.AnonymousClass1` | Reads `CookieManager.getInstance().getCookie(str)` and WebView `getUserAgentString()`; sets `HTTP.USER_AGENT` and `SM.COOKIE` request properties before opening the response stream. | عالية | — |
| WH-009 | Retry behavior for asset downloads | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset-download worker | Loop condition `while (!z2 && i3 < 2)` shows up to two attempts for an asset. | عالية | — |
| WH-010 | Basename filenames and collision suffixes | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset-download worker | Gets `url.getPath()`, takes substring after last `/`; empty names become `file_ + hash`; existing files trigger suffixes `_1`, `_2`, etc. | عالية | — |
| WH-011 | Rewrite captured HTML references to local filenames | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — HTML archive writer inside `AnonymousClass10.AnonymousClass1` | Iterates a URL-to-local-name map and calls `strReplace.replace(str5, str6)` plus a protocol-stripped replacement; writes result to `index.html`. | عالية | — |
| WH-012 | Per-host public archive directory | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset setup | Builds host folder from `new URL(str).getHost()`; creates `Environment.getExternalStorageDirectory()/Web Hook/<host>`; archive root contains `index.html`. | عالية | — |
| WH-013 | Progress, filenames, failures and result dialog | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — capture/download UI in `AnonymousClass10` | Constructs a progress bar and scroll view; displays asset URL/name with success or Arabic `(خطأ)` status; displays `index.html` and the resulting absolute path. | عالية | — |
| WH-014 | WebView download listener opens Android VIEW intent | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `HomeActivity.initialize()`, listener `HomeActivity.19` | `onDownloadStart` creates `Intent("android.intent.action.VIEW")`, sets the downloaded URL, and calls `startActivity`. | عالية | — |
| WH-015 | JavaScript-created popup window/dialog WebView | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — `WebChromeClient.onCreateWindow` | Creates a second WebView, enables JavaScript, places it in a Dialog, assigns it to `WebViewTransport`, and sends the message. | عالية | — |
| WH-016 | Page cookies passed to asset requests, including cross-host requests | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — cookie capture and asset-download worker | One cookie string is read for the page URL before iterating the asset list; that same `finalCookie` is set on each asset connection without a visible per-asset-host cookie lookup. This establishes the code path, not the server-side outcome. | عالية | — |
| WH-017 | Permissive TLS controller exists | `webhook-decompile/decompiled/sources/web/hook/RequestNetworkController.java` — `getClient()` | Anonymous `X509TrustManager.checkServerTrusted()` is empty; `HostnameVerifier.verify()` returns `true`. No complete call-site/runtime trace was established in this index. | متوسطة | **لا ينقل** |
| WH-018 | HTTPS-to-HTTP retry path | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset-download worker | In the exception branch, if `url.getProtocol().equalsIgnoreCase("https")`, rebuilds URL with `replaceFirst("^https", HttpHost.DEFAULT_SCHEME_NAME)`; retry loop can then make the second attempt. | عالية | — |
| WH-019 | Accept responses with status below 400 without a strict MIME gate | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` — asset-download worker | The visible acceptance condition is `httpURLConnection.getResponseCode() < 400`; then it reads and writes the response stream. No MIME-type check appears in that path. | عالية | — |
| WH-020 | Animated launcher/splash flow | `webhook-decompile/decompiled/sources/web/hook/MainActivity.java`; `webhook-decompile/decompiled/resources/assets/7892-android-move.json`; `webhook-decompile/decompiled/resources/res/layout/main.xml` | `MainActivity.initializeLogic()` loads `7892-android-move.json` into Lottie, calls `playAnimation()`, and applies translation/alpha/rotation animators. | عالية | — |
| WH-021 | Connectivity check and dedicated offline activity | `webhook-decompile/decompiled/sources/web/hook/MainActivity.java`; `webhook-decompile/decompiled/sources/web/hook/SketchwareUtil.java`; `webhook-decompile/decompiled/sources/web/hook/NoWifiActivity.java`; `webhook-decompile/decompiled/resources/res/layout/no_wifi.xml` | `SketchwareUtil.isConnected()` checks active `NetworkInfo`; MainActivity routes to `HomeActivity` or `NoWifiActivity`; offline screen button finishes the activity. | عالية | — |
| WH-022 | Navigation drawer with creator/community links | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`; `webhook-decompile/decompiled/resources/res/layout/_drawer_home.xml`; `webhook-decompile/decompiled/resources/res/layout/home.xml` | Drawer click listeners open YouTube creator URLs and Telegram `https://t.me/Shadow_Dev_2007` through `ACTION_VIEW`. | عالية | — |
| WH-023 | First-run dialog requiring three community-link clicks | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`; `webhook-decompile/decompiled/resources/res/layout/custom_dialoag.xml` | Checks SharedPreferences key `channels_clicked`; three click targets open YouTube, Telegram, and WhatsApp URLs; counter reaching 3 stores `channels_clicked=true` and dismisses dialog. | عالية | — |
| WH-024 | Remote JSON flag can terminate the app | `webhook-decompile/decompiled/sources/web/hook/MainActivity.java`; `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java` | Requests `https://pastebin.com/raw/iCFmHGhX`, parses JSON, checks `getBoolean("show")`; when true calls `finishAffinity()` and `System.exit(0)`. | عالية | **لا ينقل** |
| WH-025 | Package-name anti-tamper check | `webhook-decompile/decompiled/sources/web/hook/MainActivity.java`; `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`; `webhook-decompile/decompiled/sources/web/hook/NoWifiActivity.java` | Checks `getPackageName().equals("web.hook")`; mismatch displays tampering toast, calls `finishAffinity()` and `System.exit(0)`. | عالية | **لا ينقل** |
| WH-026 | Uncaught-exception handler and crash-details dialog | `webhook-decompile/decompiled/sources/web/hook/SketchApplication.java`; `webhook-decompile/decompiled/sources/web/hook/DebugActivity.java` | `SketchApplication.onCreate()` installs `Thread.setDefaultUncaughtExceptionHandler`, places stack trace in Intent extra `error`, schedules DebugActivity, broadcasts trace, and kills process. DebugActivity displays selectable error details in AlertDialog. | عالية | — |
| WH-027 | SketchLogger clears logcat and broadcasts device logs | `webhook-decompile/decompiled/sources/web/hook/SketchLogger.java`; `webhook-decompile/decompiled/sources/web/hook/SketchApplication.java` | Logger executes `logcat -c`, then `logcat`; broadcasts lines with action `com.sketchware.remod.ACTION_NEW_DEBUG_LOG`; exposes `startLogging()` and `stopLogging()`. | عالية | — |
| WH-028 | Public storage access and export discoverability | `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`; `webhook-decompile/decompiled/sources/web/hook/FileUtil.java`; `webhook-decompile/decompiled/resources/AndroidManifest.xml` | Archive is created under public external storage; FileUtil exposes `getExternalStorageDir()`, `getPublicDir()`, `writeFile()`, `copyFile()`, and directory helpers. Manifest declares legacy read/write and all-files permissions. | عالية | — |
| WH-029 | General helper methods in bundled/generated classes | `webhook-decompile/decompiled/sources/web/hook/SketchwareUtil.java`; `webhook-decompile/decompiled/sources/web/hook/FileUtil.java`; `webhook-decompile/decompiled/sources/web/hook/RequestNetwork.java`; `webhook-decompile/decompiled/sources/web/hook/RequestNetworkController.java`; `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`; `webhook-decompile/decompiled/sources/web/hook/MainActivity.java`; `webhook-decompile/decompiled/sources/web/hook/NoWifiActivity.java` | Examples actually read: `sortListMap`, `CropImage`, `copyFromInputStream`, `hideKeyboard`, `showKeyboard`, `getRandom`, `getDip`, `getDisplayWidthPixels`, `getDisplayHeightPixels`, FileUtil file/URI helpers, and RequestNetwork parameter/header methods. The broad inventory row does not define a single cohesive user-facing capability. | منخفضة | — |

## Confidence counts

- High: 27 capabilities
- Medium: 1 capability
- Low: 1 capability
- "لم أجد": 0 capabilities in this inventory

**Interpretation:** "High" means the decompiled source contains a direct code path or exact string for the behavior. It does not mean the behavior was exercised at runtime. WH-017 is medium because the permissive TLS implementation is present but its effective runtime use was not traced. WH-029 is low because the original row is an intentionally broad bucket of generated/helper APIs, not one coherent app feature.

## Coverage boundaries

- Only the 29 rows already present in `WEBHOOK_FEATURE_PARITY.md` were mapped; this is not a claim that the APK contains only 29 behaviors.
- The decompile file list identifies 11 app-package Java source files under `webhook-decompile/decompiled/sources/web/hook/`; most other source files are bundled libraries.
- File paths in this document are repository-relative. The original `decompiled-files.txt` records runner-temporary absolute paths beginning `/tmp/webhook-decompile/`.
- Runtime behavior, all third-party library internals, and all APK archive entries are outside this static mapping.


## قرارات نطاق الدمج الملزمة

| Capability | قرار الدمج | السبب |
|---|---|---|
| WH-017 — متحكم TLS الذي يتجاهل الشهادات | **لا ينقل** | سلوك يضعف التحقق من هوية الخادم ويعرّض الاتصال لهجمات الوسيط. |
| WH-024 — أمر الإيقاف البعيد عبر Pastebin | **لا ينقل** | يمنح جهة خارجية قدرة إنهاء التطبيق عن بُعد. |
| WH-025 — التحقق من اسم الحزمة `web.hook` | **لا ينقل** | فحص مرتبط بهوية الحزمة الأصلية، وليس وظيفة مطلوبة في هوية MediaFlow. |

هذه قرارات نطاق صريحة وثابتة: لا تُنقل هذه السلوكيات إلى MediaFlow، ولا يُعاد إنتاجها بصيغة مكافئة أو غير مباشرة.
