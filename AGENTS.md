# Instructions for coding agents

## Before making changes
1. Read `PROJECT_MASTER_PLAN.md`.
2. Read `MASTER_TASKS.md`.
3. Inspect the existing project structure and relevant code in this repository only.
4. Verify assumptions against actual files and tool output.

## Project rules
- Preserve the approved MediaFlow scope.
- Do not add unrelated features without explicit approval.
- Keep the UI RTL-ready and support Arabic.
- Keep scanning, extraction, filtering, storage, browser, and playback logic modular.
- Work only in the MediaFlow repository. Do not inspect, fetch, clone, or modify other repositories unless the user explicitly authorizes it.
- Never assume code works without testing it.
- Never expose or commit secrets, cookies, tokens, or credentials.
- Respect source ownership when deleting records.
- Prefer small changes that can be built and verified.

## Reporting
For each task, report:
- What changed.
- What was verified.
- What remains.
- Failures and their causes.
- Exact commands needed to reproduce relevant checks.

Do not mark work complete without verification.
