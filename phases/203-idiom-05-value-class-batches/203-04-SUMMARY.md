---
phase: 203-idiom-05-value-class-batches
plan: 04
subsystem: emitter, testkit, metadata-frontend
tags: [value-class, jvm-internal-name, idiom]
requires: [203-01, 203-04a]
provides:
  - JvmInternalName typed across the rest of the emitter, testkit class-file facts and metadata frontend (PR #206, merged 2026-11-18 20:53Z)
  - JvmInternalName is a CharSequence with a NonEmptyString-shaped API (review request on the PR)
metrics:
  completed: 2026-11-18
---

# Phase 203 Plan 04 Summary

PR https://github.com/halotukozak-com/kettle/pull/206 migrated the remaining internal-name declarations to `JvmInternalName` and, on review, made the type a `CharSequence` that is `Comparable<JvmInternalName>` with `toJvmInternalName()`/`toJvmInternalNameOrNull()`, `plus`, `child` and one validation function. Merge commit a7422be2e (74 files, +1046/-879 against 94d4bb2b8).

## Deviations

- Merged with `test-plugin` and `test-rest` red at the time of the merge. Cause: kotest `shouldContain` accepts any element type, so assertions that compared a `JvmInternalName` collection with `NES(...)` values compiled and failed at runtime once the type stopped being a plain string wrapper. Fixed in a4ad07089 (7 test files, interface assertions; merged with #206) and 7529d518e (PR #209, `ClassFileFactsTest` `readAll` keys).
- The census check "no `String`/`NonEmptyString` declaration with `InternalName` in its name outside the allowlist" was not re-run after the review change.

## Not verified

- CI result of main after #209 (run for b83b7485a) was still pending when this summary was written; requirement IDIOM-05 stays open until 203-05 lands.
