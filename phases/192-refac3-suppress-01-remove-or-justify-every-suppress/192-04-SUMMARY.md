---
phase: 192-refac3-suppress-01-remove-or-justify-every-suppress
plan: 04
completed: 2026-11-17
---

# 192-04 Summary: nothing left to change

Checked against origin/main at 972abf16a. Grep for `@Suppress`, `@file:Suppress`, `@nowarn`, `SuppressWarnings`, `UnstableApiUsage` over main code and build scripts:

- Filename suppresses, UnstableApiUsage, NOTHING_TO_INLINE (NonEmptyString), wildcard imports, FixtureDirectories wrapping rules, `constructorLevelTypeParam`: already removed.
- Remaining and already justified with a comment: DeepRecursive.kt (2x UnusedReceiverParameter/unused), AbstractBody.kt (SameReturnValue, IDE-only inspection, mirrors okhttp3.RequestBody).
- `.editorconfig` has `ktlint_standard_filename = disabled` repo-wide; no per-file filename suppress remains, so no renames and no javap parity run were needed (192-04-PARITY.txt not applicable).

No code, allow-list or ceiling change; no PR opened (empty diff). Guard: `python3 -I .github/scripts/check_suppress_justification.py` rc=0.
