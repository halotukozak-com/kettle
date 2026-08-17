# Deferred Items — Phase 4

Out-of-scope issues discovered during plan execution but not fixed, per the executor's scope boundary
(only fix issues directly caused by the current task's own changes).

## Found during 04-02 execution

1. **`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` fails to compile**
   (`Unresolved reference 'ir'` at line 238, from `isNullable = kotlin.ir.util.isNullable` — should be
   `this.isNullable()`). This is a pre-existing broken edit already present in the working tree (confirmed
   via `git diff`, unrelated to any commit made while executing 04-02) — a larger, uncommitted refactor
   pass across `kettle-compiler-plugin` (guard-`when` conditions, formatting, import cleanup) left this
   file in a non-compiling state before this plan's execution began. Not part of 04-01 or 04-02's scope
   (kettle-model only). Needs its own fix pass before `kettle-compiler-plugin` can build again.

2. **`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassGroundTruthTest.kt` — 8 failing
   tests.** This file is 04-01's own in-progress ground-truth measurement test (per the interrupted
   session's WIP commit `7c2fe7c`: "not yet run/adjusted against real scalac output"). All 8 failures in
   the whole `:kettle-tasty-emitter:test` run are confined to this one file; every other test (110 total,
   including everything that consumes 04-02's new `Scala3Tree.kt` fields) passes. Belongs to 04-01's
   execution, not 04-02's.

Neither item blocks 04-02: `kettle-model` and `kettle-mapper` both build and test green with the one
necessary, in-scope `KDeclKind.ENUM_CLASS` exhaustiveness fix (see 04-02-SUMMARY.md Deviations). Both items
should be picked up when 04-01 and/or the compiler-plugin refactor are resumed/finished.

## Found during 04-03 execution

3. **Uncommitted, out-of-order enum-mapping WIP already present in the working tree** at session start:
   `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (a `mapEnumClass` method),
   `kettle-mapper/src/main/kotlin/dev/kettle/mapper/EnumSynthesis.kt` (new, untracked), and
   `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — all reading like
   an in-progress, unfinished implementation of 04-05 (enum-class-to-Scala3 mapping), which has not been
   executed yet (no 04-04/04-05-SUMMARY.md exists as of this plan). Confirmed via `git diff`/`git status`:
   none of it was touched by 04-03, none of it is referenced by 04-03's own files, and it compiles cleanly
   alongside 04-03's changes (`:kettle-compiler-plugin:test` pulls in `kettle-mapper`/`kettle-tasty-emitter`
   as dependencies and built green throughout this plan). 04-03's own scope is `kettle-compiler-plugin`
   only; this stray work was left untouched and uncommitted exactly as found. Whoever executes 04-04/04-05
   should check this WIP before writing fresh code — it may be reusable, or may need to be reconciled with
   whatever that plan's own PLAN.md specifies.
