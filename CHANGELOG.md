# Web Hook → MediaFlow Change Log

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
