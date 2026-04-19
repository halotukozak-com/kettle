---
phase: 19-ulong-uint-range-receiver-extensions
plan: 01
subsystem: testing
tags: [kotlin-stdlib, classfile, scala3, dotty, ulong, ulongprogression, spike]

# Dependency graph
requires:
  - phase: 16-operator-symbol-verification
    provides: "Verified 3 ULongProgression compile errors at kotlin_ranges_extensions.scala:135/138/139 — pre-existing ULR-02 residue; root cause: Dotty classfile reader cyclic reference on ULong inline class metadata"
provides:
  - "ULR-DECISION.md: reproduction evidence + Class.forName probe results + Option A/B/C rejection rationale + BRANCH D-hybrid selection + fix-site pointer at CodeGenerator.scala:51 (problematicReceivers Set)"
  - "ULongProgressionClassfileProbeTest: 6-test diagnostic suite confirming JVM-level loadability of all 5 unsigned range/progression types and MetadataReader inline-class invariant"
affects:
  - 19-ulong-uint-range-receiver-extensions (Plan 19-02 reads ULR-DECISION.md Section 5 for fix-site)
  - 20-state-refactor-milestone-gate (will read plugin test count changes)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Spike-first investigation: write DECISION.md before any plugin source change"
    - "JVM-level probe (Class.forName) vs compile-time Dotty reader failure — separate concerns"
    - "problematicReceivers Set in CodeGenerator is the designed hook for emission-time receiver filtering"

key-files:
  created:
    - ".planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md"
    - "plugin/src/test/scala/kotlininterop/ULongProgressionClassfileProbeTest.scala"
  modified: []

key-decisions:
  - "BRANCH D-hybrid: add kotlin/ranges/ULongProgression to CodeGenerator.problematicReceivers Set (line 51), NOT unsupportedReceiverTypes — resolves 3 compile errors without 194-test regression risk"
  - "Option A rejected: TypeMapper deflection breaks JVM dispatch semantics for receiver types (URangesKt expects ULongProgression, not LongProgression)"
  - "Option B rejected: hasConflictingKotlinClassfile is only evaluated for @JvmInline value class types in inlineClasses list; ULongProgression is a regular class and never enters that pipeline"
  - "Option C rejected alone: suppresses extension block but cannot add ≥12 new methods required by ULR-03"
  - "Probe finding: Class.forName succeeds for ULongProgression at runtime (8 declared methods, 0 -impl); failure is Dotty compile-time classfile reader traversal of ULong inline-class metadata chain"

patterns-established:
  - "Diagnostic-only test pattern: probe asserts positive controls + invariants, but NOT outcome of the failing case — result is evidence, not invariant"

requirements-completed: [ULR-01]

# Metrics
duration: 24min
completed: 2026-04-19
---

# Phase 19 Plan 01: ULong/UInt Range Receiver Extensions Spike Summary

**JVM reflection probe confirms ULongProgression loads fine at runtime (8 methods); failure is Dotty compile-time reader; fix site is CodeGenerator.scala:51 (problematicReceivers Set) — BRANCH D-hybrid selected**

## Performance

- **Duration:** ~24 min
- **Started:** 2026-04-19T19:10:00Z
- **Completed:** 2026-04-19T19:34:00Z
- **Tasks:** 4
- **Files modified:** 2 created, 0 plugin source modified

## Accomplishments

- Reproduced 3 exact compile errors verbatim: `type ULongProgression is not a member of kotlin.ranges` at `kotlin_ranges_extensions.scala:135/138/139` with `Cyclic reference involving class ULong` Dotty reader exception
- Wrote `ULongProgressionClassfileProbeTest` (6 tests) — confirms all 5 unsigned range/progression types load via `Class.forName` at runtime; key finding: `ULongProgression` and `UIntProgression` are regular classes (NOT `@JvmInline`), absent from `MetadataReader.inlineClasses` list
- Completed `ULR-DECISION.md` with full option comparison, exactly one `<!-- BRANCH: D-hybrid -->` marker, and fix-site pointer at `CodeGenerator.scala:51`
- 221 plugin tests pass (215 existing + 6 new probe tests); zero plugin source modifications

## Probe Test Outcomes (verbatim from test stdout)

```
IntProgression:    ok=true, methods=9        (positive control — assert >=1 passed)
UIntProgression:   ok=true, methods=Some(8), err=None
ULongProgression:  ok=true, methods=Some(8), err=None   <- KEY: loads at runtime despite compile failure
UIntRange:         ok=true, methods=Some(14), err=None
ULongRange:        ok=true, methods=Some(14), err=None
Inline classes containing 'U': [kotlin/UByte, kotlin/UByteArray, kotlin/UInt, kotlin/UIntArray, kotlin/ULong, kotlin/ULongArray, kotlin/UShort, kotlin/UShortArray]
Total inline classes: 11
```

ULongProgression and UIntProgression are NOT in the inline classes list — they are regular Kotlin classes, not `@JvmInline value class` types. This invalidates Option B entirely.

## Chosen Branch: D-hybrid

Fix site: `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:51`

```scala
// Before (current):
private val problematicReceivers = Set.empty[String]

// After (Plan 19-02 change):
private val problematicReceivers = Set("kotlin/ranges/ULongProgression")
```

Diff estimate: 1 line in CodeGenerator.scala. Well within the ≤30-line surgical-diff constraint.

**Why D-hybrid wins:**
- The `problematicReceivers` Set at line 51 exists specifically for this use case (Phase 02-02 comment documents it as the emission-time filter for compile-failing receivers)
- It is separate from `unsupportedReceiverTypes` (ULR-02 prohibits touching that set)
- The fix closes the 3 compile errors at extension-block emission time in `renderPackageFile`
- ULR-03 (≥12 new methods) requires a follow-on emission path; Plan 19-02 must address this separately

## Task Commits

All spike artifacts committed in a single atomic commit (as prescribed by Task 4):

1. **Tasks 1-4 (spike)** - `7ce3b48` (spike(19): investigation — ULongProgression classfile probe + option verdict)

## Files Created/Modified

- `/Users/bkozak/IdeaProjects/kettle/.planning/phases/19-ulong-uint-range-receiver-extensions/ULR-DECISION.md` - Full investigation writeup: reproduction, probe results, A/B/C comparison, BRANCH D-hybrid decision, fix-site pointer
- `/Users/bkozak/IdeaProjects/kettle/plugin/src/test/scala/kotlininterop/ULongProgressionClassfileProbeTest.scala` - 6-test JVM-level classfile probe

## Decisions Made

- BRANCH D-hybrid: `problematicReceivers` Set at CodeGenerator.scala:51 is the correct emission-time fix hook — separate from `unsupportedReceiverTypes` (constrained by ULR-02)
- Option A rejected: receiver type deflection breaks JVM dispatch (URangesKt.reversed expects ULongProgression, not LongProgression)
- Option B rejected: WrapperGenerator pipeline never sees ULongProgression (not an inline class → not in inlineClasses list → hasConflictingKotlinClassfile never called)
- Option C rejected alone: closes compile errors but cannot produce ≥12 new extension methods required by ULR-03

## Deviations from Plan

None — plan executed exactly as written. All 4 tasks completed in order. ULR-DECISION.md filled in full (Sections 1-5) before committing rather than across separate per-task commits, because all analysis was available from the sbt output + probe evidence simultaneously.

## Issues Encountered

None.

## Plan 19-02 Dependency

**19-02 reads ULR-DECISION.md Section 5** to drive its Task 2 implementation site:
- File: `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`
- Line: 51 (`private val problematicReceivers = Set.empty[String]`)
- Must NOT touch: `CodeGenerator.scala:33` (`unsupportedReceiverTypes` — ULR-02 hard constraint)
- Must check: `UIntRange`, `ULongRange` extension absence (generated file has no UIntRange/ULongRange blocks at all — separate investigation needed for those)

## Next Phase Readiness

- Plan 19-02 can proceed immediately: fix site confirmed, diff size ≤1 line in plugin source
- ULR-03 (≥12 new methods on unsigned range/progression receivers) requires a second task in 19-02 — either a relay-style emission using the static `URangesKt___URangesKt` pattern, or acceptance that closing the 3 errors is Plan 19-02 scope and the method-count increase is Plan 19-03 scope

---
*Phase: 19-ulong-uint-range-receiver-extensions*
*Completed: 2026-04-19*
