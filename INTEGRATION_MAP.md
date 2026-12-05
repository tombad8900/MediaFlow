# Web Hook → MediaFlow Integration Map

Last updated: 2026-12-05  
Reference repository: https://github.com/tombad8900/WebHook-Android-Analysis  
Target repository: https://github.com/tombad8900/MediaFlow  
Active branch: chatgpt/webhook-mediaflow-foundation

## Purpose

Track implementation lineage and integration state. Copied/cloned means original implementation code/resources copied with provenance. Reimplemented means equivalent behavior written in MediaFlow-native code. Adapted means original logic modified for MediaFlow. Connected means reachable from the actual app workflow. Verified means tested against original behavior with evidence.

A file existing in the repository does not mean its feature is integrated.

## Architecture mapping — known at checkpoint

| Web Hook area | Original implementation evidence | MediaFlow area / known component | Transfer method | Connection status | Verification |
|---|---|---|---|---|---|
| URL entry and browser | MainActivity/HomeActivity and embedded WebView | Website source management and browser components; exact call graph to inspect | To be determined | Not proven | Not proven |
| HTML and asset capture | HTMLOUT bridge, page JavaScript capture, native download worker | No complete archive counterpart identified | Not implemented as proven parity | Not connected | None |
| URL/resource normalization | Original capture worker | Existing URL handling in scanners/extractors; exact parity not established | Reimplementation/adaptation to verify | Partial/unknown | Fixture comparison required |
| Player-page discovery | Original WebView loads pages and exposes page context | HttpPlayerExtractor and HiddenWebViewExtractor | MediaFlow-native reimplementation | Connected to extraction flow; exact Web Hook parity unproven | External-hop change has CI evidence only |
| External player hops | Observed player/iframe references in page | HiddenWebViewExtractor + PlayerNavigationPolicy | Adapted MediaFlow implementation with pure policy extraction | Shared policy is wired into hop selection, main-frame navigation, and blocked-host checks | JVM policy tests added; Android CI run 47556057265 in progress; WebView runtime tests pending |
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