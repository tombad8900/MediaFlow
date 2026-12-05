# Web Hook Preservation Rules

Applies to all Web Hook → MediaFlow work. Reference app: Web Hook (web.hook). Target app: MediaFlow.

## 1. Non-negotiable preservation requirement

The goal is to retain all user-relevant capabilities and observed behaviors of the original Web Hook application inside MediaFlow, with the MediaFlow identity and user experience.

No observed behavior may be removed, disabled, narrowed, silently replaced, or made inaccessible merely because it is unconventional, permissive, unfamiliar, or inconvenient to integrate.

Before proposing a behavior change:
1. Identify the exact original code path and callers.
2. Determine its purpose and real-world dependent use cases.
3. Reproduce the behavior in a controlled test where possible.
4. Identify the concrete failure or weakness with evidence.
5. Design a strengthening approach that retains the original use case.
6. Explain unavoidable behavior differences and obtain the user's explicit approval before implementing them.

## 2. Preserve first; strengthen without regression

Prefer additive strengthening: reliability, observability, diagnostics, compatibility paths, explicit fallbacks, configurable limits and improved error reporting while preserving existing use cases.

Do not silently remove:
- Cookie/session behavior, including cross-host behavior.
- TLS or cleartext compatibility paths before tracing purpose and runtime usage.
- HTTP fallback behavior.
- Accepted response types or MIME compatibility without evidence.
- JavaScript, DOM storage, popups, downloads or browser features relied on by sites.
- Remote configuration, first-run flows, diagnostics, crash reporting, community links or anti-tamper behavior before purpose discovery and explicit approval.
- Public export location or file accessibility.
- Any discovered HTML/resource selector or archive output behavior.

These are investigation constraints, not a demand to copy every implementation byte-for-byte. The required outcome is preservation of capability and intended behavior, with an equivalent implementation where direct copying is incompatible with MediaFlow.

## 3. Distinguish implementation stages

- Analyzed: original behavior and code path understood.
- Extracted: source/artifact obtained from APK.
- Cloned: original implementation copied with provenance.
- Reimplemented: equivalent behavior written anew.
- Adapted: original logic modified to fit MediaFlow.
- Integrated: reachable from the real MediaFlow workflow.
- Tested: named test passed with recorded evidence.
- Parity verified: original and target produce equivalent behavior/results for the defined test scope.

Never call a feature fully transferred when it was only analyzed, partially rewritten, or compiled.

## 4. Test and release gates

For each feature: capture original behavior and representative inputs; define expected outputs, side effects, error behavior and compatibility cases; implement/adapt; run targeted unit tests; run integration tests for real callers; run device/site checks for browser, storage, network, lifecycle or UI behavior; compare results; record differences. Mark parity verified only for the tested scope.

Release gates:
- No feature marked parity verified without evidence.
- No successful build described as functional parity.
- No untested behavior change hidden in a refactor.
- Keep work on chatgpt/webhook-mediaflow-foundation until reviewed and promoted.
- Never merge to main as part of this task without user approval.

## 5. Evidence and continuity

Project records:
- MASTER_TASKS.md — active task, progress, failures, lessons and resume point.
- WEBHOOK_FEATURE_PARITY.md — capability inventory and parity state.
- INTEGRATION_MAP.md — source-to-target implementation lineage and call graph.
- PRESERVATION_RULES.md — preservation and approval rules.
- CHANGELOG.md — chronological commits, tests and outcomes.
- WEBHOOK_PRESERVATION_AUDIT.md — static evidence and original-app observations.
- PROJECT_MASTER_PLAN.md — product and architecture direction.

Before each work session, read the records and verify Git branch/head and CI state. After each meaningful implementation or test, update records in the same work cycle. If evidence is missing, mark unknown/pending rather than guessing.