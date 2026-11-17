---
phase: 200-idiom-02-idiom-slices
plan: 06
requirements: [IDIOM-02]
completed: 2026-11-17
---

# 200-06 Summary: review idioms sweep

Draft PR: https://github.com/halotukozak-com/kettle/pull/139 (branch `idiom/200-06-review-idioms`).

## Counts (before -> after, main sources and tests)

- Trailing-`_` positional destructuring: 15 -> 0 (7 files). Leading `_` stays, it is required.
- Braced single-expression `when` branches: 137 heuristic hits -> about 90 rewritten. ktlint's `when-entry-bracing` rule forces braces when any entry of a `when` is multiline, and `ktlintFormat` restored them there; `TargetNameSpikeTest` (long string entries) was reverted whole.
- Private factory forwarding to a constructor: moot on current main; `Picked` already has the secondary constructor, `plain(...)` is a shared default-argument helper used about 40 times, left alone.

## Proof

`ktlintCheck` BUILD SUCCESSFUL; `compileKotlin` + `compileTestKotlin` BUILD SUCCESSFUL for kettle-mapper, kettle-metadata-frontend, kettle-testkit, kettle-tasty-emitter, kettle-compiler-plugin, kettle-gradle-plugin (one invocation each). Full suites and P1/P2 comparison are left to CI on the draft PR (no signature changed).
