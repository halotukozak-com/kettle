---
phase: 16-operator-symbol-verification
plan: 01
subsystem: codegen
tags: [kotlin-metadata, inline-class, operator-symbols, MetadataReader, WrapperGenerator]

requires:
  - phase: 14-inlineclassmangledmethod-proxy
    provides: "Hash-mangled operator proxies + relay pattern for inline class members"
  - phase: 15-skip-reasons-zero
    provides: "MilestoneGateTest + 198 plugin tests + 578 example tests baseline"

provides:
  - "Diagnostic script scanning kotlin-stdlib for isOperator flag on mangled inline class members"
  - "Written verdict: BUG — MetadataReader lines 167-189 omit isOperator/isInfix/isInline/isDeprecated"
  - "MetadataReader fix: isOperator/isInfix/isInline/isDeprecated/deprecationMessage now propagated on inline class member path"
  - "Bonus: WrapperGenerator proxy safety filter (isSafeForRelay) eliminates 12 pre-existing UIntRange compile errors"
  - "16-VERDICT.md with BRANCH: bug marker and verbatim diagnostic data"

affects:
  - phase: 17-duration-ux
  - phase: 18-nel-wrapper
  - phase: 19-ulongprogression
  - phase: 20-state-refactor

tech-stack:
  added: []
  patterns:
    - "Investigation-first: run diagnostic before writing fix code"
    - "Symmetric metadata extraction: inline class member path now matches package-level path field coverage"
    - "isSafeForRelay filter in renderConflictingWrapper to prevent unsafe type references in proxy signatures"

key-files:
  created:
    - plugin/src/test/scala/kotlininterop/OperatorSymbolDiagnosticTest.scala
    - .planning/phases/16-operator-symbol-verification/16-VERDICT.md
  modified:
    - plugin/src/main/scala/kotlininterop/MetadataReader.scala
    - plugin/src/main/scala/kotlininterop/WrapperGenerator.scala
    - plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala
    - plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala
    - .planning/PROJECT.md

key-decisions:
  - "Verdict: BUG — isOperator/isInfix/isInline/isDeprecated omitted in MetadataReader inline class member extraction path (lines 167-189), confirmed by 0/126 isOperator=true pre-fix diagnostic"
  - "Fix scoped to MetadataReader only — CodeGenerator.buildMethodDefs gate and unsupportedReceiverTypes unchanged per CONTEXT.md constraints"
  - "Symbol aliases on relay-path types (Duration, UInt, ULong, UByte, UShort) remain suppressed at WrapperGenerator.scala:355 — structural by design, not a bug"
  - "WrapperGenerator.renderConflictingWrapper now filters proxy methods via isSafeForRelay to prevent referencing cyclically-broken types (e.g. kotlin.ranges.UIntRange) in proxy signatures"
  - "SYM-03 closes via MetadataReaderTest unit assertion — no grep-based integration test target exists because all affected stdlib inline classes are relay-path types"

patterns-established:
  - "Diagnostic-first investigation: OperatorSymbolDiagnosticTest pattern for scanning kotlin-stdlib and printing per-family flag counts"
  - "Symmetric field propagation: any new field added to package-level KotlinExtensionFunction construction must also be added to inline class member extraction path"

requirements-completed: [SYM-01, SYM-02, SYM-03]

duration: 18min
completed: 2026-04-19
---

# Phase 16 Plan 01: Operator Symbol Verification Summary

**MetadataReader bug confirmed and fixed: isOperator/isInfix/isInline/isDeprecated now propagated on inline class member path; diagnostic shows 0→126/126 (0%→100%) isOperator=true for mangled operators**

## Performance

- **Duration:** 18 min
- **Started:** 2026-04-19T13:03:15Z
- **Completed:** 2026-04-19T13:21:00Z
- **Tasks:** 3 (Task 1 diagnostic, Task 2 verdict, Task 3b bug fix — Task 3a skipped per BRANCH: bug)
- **Files modified:** 6

## Accomplishments

- Diagnostic test scans kotlin-stdlib and confirms 0/126 mangled-operator candidates have `isOperator=true` pre-fix, with 63/63 package-level `plus` functions correctly flagged (positive control)
- Bug verdict written with verbatim diagnostic data, branch marker `<!-- BRANCH: bug -->`, root cause citation (MetadataReader lines 167-189), and relay-suppression note for Duration/UInt/etc.
- MetadataReader fix: `isOperator = Attributes.isOperator(fn)`, `isInfix = Attributes.isInfix(fn)`, `isInline = Attributes.isInline(fn)`, `isDeprecated = deprecatedMethods.contains(jvmName)`, `deprecationMessage = deprecatedMethods.get(jvmName)` now wired through in both `memberFns` and `memberProps` branches
- Post-fix diagnostic: 126/126 (100%) with `isOperator=true` — confirmed flip
- Bonus fix: `WrapperGenerator.renderConflictingWrapper` applies `isSafeForRelay` filter on proxy methods, eliminating 12 pre-existing `kotlin.ranges.UIntRange` cyclic-reference compile errors in the generated UByte/UInt/UShort wrapper files

## Verdict

**Verdict: BUG**

| Family | Total candidates | isOperator=true (pre-fix) | isOperator=true (post-fix) |
|--------|-----------------|--------------------------|---------------------------|
| kotlin/UByte | 26 | 0 | 26 |
| kotlin/UInt | 26 | 0 | 26 |
| kotlin/ULong | 26 | 0 | 26 |
| kotlin/UShort | 26 | 0 | 26 |
| kotlin/time/Duration | 9 | 0 | 9 |
| other (UByteArray, ValueTimeMark, etc.) | 13 | 0 | 13 |
| **Grand total** | **126** | **0 (0%)** | **126 (100%)** |

Note: Symbol aliases (`def +`, `def -`, etc.) for relay-path types (Duration, UInt, ULong, UByte, UShort, ValueTimeMark, U*Array) remain suppressed at `WrapperGenerator.scala:355`. The `isOperator` fix improves metadata correctness (and enables aliases for any future non-relay inline class), but relay-path suppression is structural and correct.

## Task Commits

1. **Task 1: isOperator diagnostic test** - `9e8f7e9` (test)
2. **Task 2: verdict document** - `08ce0d5` (docs)
3. **Task 3b RED tests** - `019c045` (test)
4. **Task 3b GREEN fix** - `dfec6ab` (fix)

## Files Created/Modified

- `plugin/src/test/scala/kotlininterop/OperatorSymbolDiagnosticTest.scala` — Diagnostic test printing per-family isOperator count table; positive control assertion
- `.planning/phases/16-operator-symbol-verification/16-VERDICT.md` — Bug verdict with diagnostic data, branch marker, relay suppression note
- `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala` — 3 new Phase 16 tests: Duration mangled operators have isOperator=true (was RED, now GREEN), isInfix smoke test, isDeprecated smoke test
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — 1 new Phase 16 test: synthetic mangled member with isOperator=true emits `def +` alias
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — Bug fix: 5 missing fields added to inline class member extraction path (lines 167-189 memberFns, lines 196-218 memberProps)
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` — Bonus fix: `isSafeForRelay` filter in `renderConflictingWrapper` proxy block
- `.planning/PROJECT.md` — SYM-01/02/03 validated; bonus fix documented; Out of Scope updated with relay suppression rationale

## Decisions Made

- **Investigation-first honored**: diagnostic ran (Task 1) and verdict written (Task 2) before any MetadataReader change — no speculative fix
- **Fix scoped to MetadataReader only**: `CodeGenerator.buildMethodDefs` gate (`if fn.isOperator`) and `unsupportedReceiverTypes` unchanged — layering respected per CONTEXT.md
- **No grep-based integration test target**: all stdlib inline classes with affected operators are relay-path types; SYM-03 closed via MetadataReaderTest unit assertion on Duration mangled operators
- **WrapperGenerator safety filter**: using existing `isSafeForRelay` predicate (already defined for relay generation) rather than a new ad-hoc check — consistent with existing type-safety infrastructure

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] WrapperGenerator proxy methods reference cyclically-broken return types**
- **Found during:** Task 3b (GREEN fix) — after `example/clean` and regeneration revealed 15 pre-existing compile errors
- **Issue:** `renderConflictingWrapper` included ALL inline class member functions in the proxy object, including those returning `kotlin.ranges.UIntRange` / `kotlin.ranges.ULongProgression` which cause "Cyclic reference involving class UInt" errors in the Scala compiler
- **Fix:** Applied `isSafeForRelay` filter on `implFns` before building proxy block — reuses the existing relay safety predicate, eliminating 12 of 15 pre-existing compile errors
- **Files modified:** `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`
- **Verification:** `sbt "example/compile"` reduced from 15 errors to 3 errors (3 remaining are ULR-02 ULongProgression pre-existing blocker, Phase 19 scope)
- **Committed in:** `dfec6ab` (part of Task 3b fix commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 — pre-existing bug surfaced by regeneration, bonus improvement)
**Impact on plan:** Auto-fix necessary for correctness; no scope creep; reuses existing `isSafeForRelay` infrastructure.

## Issues Encountered

- **ULR-02 pre-existing blocker**: 3 compile errors in `kotlin_ranges_extensions.scala` for `kotlin.ranges.ULongProgression` receiver type remain after the WrapperGenerator fix. These are the ULongProgression/classfile-reader issue documented in STATE.md as a Phase 19 (ULR) scope item. The example test suite (578 tests) cannot run until ULR-02 is resolved. These errors existed before Phase 16 (confirmed by stash revert test) and are NOT introduced by this phase.

## Method Count Delta

- **Pre-fix**: Extension methods on inline class receivers generated but ALL with `isOperator=false` → no `def +` / `def -` / etc. aliases for mangled members
- **Post-fix**: `isOperator` correctly propagated for 126 mangled operators in kotlin-stdlib
- **Visible delta in generated output**: NONE for relay-path types (Duration, UInt, ULong, UByte, UShort, ValueTimeMark, U*Array) because WrapperGenerator.scala:355 suppresses symbol aliases on relay path by design
- **Positive control unchanged**: `kotlinx_datetime_extensions.scala` contains 3 `def +` occurrences at lines 64, 70, 112 (package-level extension path, unaffected)

## SYM Requirement Status

- **SYM-01** ✅ — Diagnostic script landed as `OperatorSymbolDiagnosticTest.scala`; per-family count table printed
- **SYM-02** ✅ — Written verdict: BUG. See `16-VERDICT.md` with `<!-- BRANCH: bug -->`
- **SYM-03** ✅ — Fix landed at `MetadataReader.scala:167-189`; verified by `MetadataReaderTest` unit test (Duration mangled operators have `isOperator=true` post-fix). No grep-based integration test target exists because all affected stdlib inline classes route through the relay path.

## Key Lesson

Investigation-first approach worked exactly as designed. The four researchers disagreed: the diagnostic resolved the disagreement in one test run (0/126 = 100% bug signal). Without the diagnostic:
- Widening the CodeGenerator guard (Pitfalls researcher) would have been a no-op (the gate is fine; the metadata was wrong)
- Documenting as structural (Stack researcher) would have left a real bug unfixed
- The diagnostic took 2 minutes to write and provided unambiguous evidence

## Follow-up Hooks

- **isInfix not verified in integration**: `isInfix = Attributes.isInfix(fn)` is now wired through on the inline class member path. If any Kotlin `infix fun` exists on an inline class, it will now emit correctly. No existing test exercises this path — consider adding a SYM-04 requirement if infix inline class methods become relevant.
- **typeParameters not wired for inline class member functions**: The plan's Step 4 note says "if fn.getTypeParameters returns function-level type params, wire them" but inline class member functions typically have empty `typeParameters` (the type params are on the class, not the function). No typeParameters wiring was added. If a generic function on an inline class (e.g. `fun <T> toList(): List<T>`) is discovered, SYM-05 would cover this.
- **ULR-02 (3 remaining compile errors)**: `kotlin_ranges_extensions.scala:135` — `kotlin.ranges.ULongProgression` as receiver type triggers Scala classfile reader cyclic reference. Phase 19 scope. The WrapperGenerator proxy fix reduced errors from 15 to 3; the 3 remaining are in extension receivers (not wrapper proxy methods), requiring a different fix strategy (TypeMapper deflection or targeted missingJvmClassReason skip).

## Self-Check: PASSED

| Check | Result |
|-------|--------|
| OperatorSymbolDiagnosticTest.scala exists | FOUND |
| 16-VERDICT.md exists | FOUND |
| 16-01-SUMMARY.md exists | FOUND |
| commit 9e8f7e9 (diagnostic test) | FOUND |
| commit 08ce0d5 (verdict) | FOUND |
| commit 019c045 (RED tests) | FOUND |
| commit dfec6ab (GREEN fix) | FOUND |
| MetadataReader has ≥2 isOperator = Attributes.isOperator(fn) | 2 (lines 187, 273) |
| 204 plugin tests pass | PASS |
| Positive control (def + in kotlinx_datetime_extensions.scala) | 3 occurrences ≥ 3 |
