---
phase: 23-ulr-relay-emission
plan: 02
subsystem: runtime
tags: [kotlin-stdlib, reflection, scala3, ulong, uint, relay, type-alias, tdd]

# Dependency graph
requires:
  - phase: 23-ulr-relay-emission
    plan: 01
    provides: "ULR-RELAY-DECISION.md: chose-hand-written relay (Option A — type alias receivers + reflection)"
provides:
  - "runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala"
  - "runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala"
affects:
  - requirements.md ULR-RELAY-02..06

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Type-alias relay: type X = kotlin.ranges.ULongProgression compiles cleanly; extension on alias also compiles — confirmed by Phase 23-01 spike"
    - "setAccessible(true) on public static methods in kotlin.ranges.URangesKt___URangesKt — required under JDK 21 module system despite methods being public"
    - "getDeclaredMethods.find + setAccessible for mangled-name instance methods (getFirst-s-VKNKU etc.)"
    - "Relay extension naming: avoid shadowing inherited instance members — renamed getStart/getEndInclusive to rawStart/rawEndInclusive/rawEndExclusive to avoid conflict with ClosedRange<ULong>.getStart(): ULong"

key-files:
  created:
    - "runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala"
    - "runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala"
  modified:
    - ".planning/REQUIREMENTS.md"

key-decisions:
  - "BRANCH chose-hand-written executed: zero plugin source changes; relay lives in runtime/"
  - "Extension naming conflict resolved: rawStart/rawEndInclusive/rawEndExclusive for ULongRange/UIntRange (avoid shadowing getStart(): ULong member from ClosedRange<ULong>)"
  - "setAccessible(true) required on URangesKt___URangesKt static methods under JDK 21 even though they are public static final — getMethod alone not sufficient for invocation"
  - "Two imports required in consumers: import kotlin.interop.ulr.* (package-level type aliases) AND import ULongRangeSyntax.* (extension methods)"

requirements-completed: [ULR-RELAY-02, ULR-RELAY-03, ULR-RELAY-04, ULR-RELAY-05, ULR-RELAY-06]

# Metrics
duration: 14min
completed: 2026-04-27
---

# Phase 23 Plan 02: ULR Relay Emission Summary

**Hand-written type-alias relay in `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` exposes 26 extension methods across 4 unsigned range/progression receiver types via reflection; all 147 relay tests pass; zero plugin source changes; plugin/test 261/261 and example/test 578/578 unaffected.**

## Performance

- **Duration:** ~14 min
- **Started:** 2026-04-27T16:24:54Z
- **Completed:** 2026-04-27T16:38:51Z
- **Tasks:** 4 (TDD RED → GREEN → REFACTOR-skipped → REQUIREMENTS.md)
- **Files created:** 2

## Chosen Branch

**BRANCH: chose-hand-written** (per `ULR-RELAY-DECISION.md` Section 5).

## Accomplishments

### Phase 1 (RED)
- Created `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala` (359 lines, 147 tests)
- Test imports `kotlin.interop.ulr.ULongRangeSyntax.*` — fails to compile because relay package didn't exist
- Committed as `test(23-02): add failing ULongRangeRelayTest for ULR relay emission` (217e21e)

### Phase 2 (GREEN)
- Created `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` (~270 lines)
- 4 package-level type aliases: `ULongProgressionRelay`, `UIntProgressionRelay`, `ULongRangeRelay`, `UIntRangeRelay`
- 26 extension methods across 4 `extension` blocks:
  - `ULongProgressionRelay`: getFirst, getLast, getStep, reversed, step, first, last (7)
  - `UIntProgressionRelay`: getFirst, getLast, getStep, reversed, step, first, last (7)
  - `ULongRangeRelay`: rawStart, rawEndInclusive, rawEndExclusive, containsRaw, reversed, step (6)
  - `UIntRangeRelay`: rawStart, rawEndInclusive, rawEndExclusive, containsRaw, reversed, step (6)
- Fixed test file to add `import kotlin.interop.ulr.*` (package-level type aliases not inside object)
- Fixed `setAccessible(true)` on `URangesKt___URangesKt` static methods (JDK 21 module restriction)
- All 147 tests green
- Committed as `feat(23-02): implement ULR relay emission per DECISION.md BRANCH:chose-hand-written` (6cd7f1a)

### Phase 3 (REFACTOR)
No refactor commit — `findDecl`/`findStatic` helpers already centralize reflection logic; method bodies are 2-3 lines each; code is clean.

### Phase 4 (REQUIREMENTS.md)
- Marked ULR-RELAY-02..06 as `[x]` complete in `.planning/REQUIREMENTS.md`
- Updated traceability table
- Committed as `docs(23-02): update REQUIREMENTS.md per Phase 23 outcome` (a3dbb90)

## Method Count

| Receiver Type | Methods | Exposed as |
|---|---|---|
| ULongProgressionRelay | 7 | getFirst, getLast, getStep, reversed, step, first, last |
| UIntProgressionRelay | 7 | getFirst, getLast, getStep, reversed, step, first, last |
| ULongRangeRelay | 6 | rawStart, rawEndInclusive, rawEndExclusive, containsRaw, reversed, step |
| UIntRangeRelay | 6 | rawStart, rawEndInclusive, rawEndExclusive, containsRaw, reversed, step |
| **Total** | **26** | **≥ 12 requirement: exceeded** |

## Acceptance Gates

| Gate | Result |
|---|---|
| `ULongRangeSyntax.scala` exists and compiles | PASS |
| File contains ≥ 12 `def` method entries | PASS (26) |
| Type aliases for all 4 receiver types declared | PASS |
| All 4 extension blocks present | PASS |
| `sbt runtime/test` exits 0 | PASS (147/147) |
| `sbt plugin/test` exits 0 (regression guard) | PASS (261/261) |
| `sbt example/clean example/compile` exits 0 | PASS |
| `sbt example/test` exits 0 | PASS (578/578) |
| Plugin source diff = 0 lines | PASS (0 lines) |
| `unsupportedReceiverTypes` byte-equal to baseline | PASS (no change) |
| `problematicReceivers` unchanged | PASS (unchanged) |
| RED commit precedes GREEN commit in git log | PASS |
| REQUIREMENTS.md marks ULR-RELAY-02..06 complete | PASS |

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Extension method shadowing by inherited instance members**
- **Found during:** Phase 2 (GREEN)
- **Issue:** `getStart()`, `getEndInclusive()`, `getEndExclusive()` on `ULongRange`/`UIntRange` are shadowed by inherited `getStart(): kotlin.ULong` (from `ClosedRange<ULong>`) — Scala 3 prefers the instance member over an extension with the same name. Tests comparing the result to `Long` failed to compile (`kotlin.ULong` vs `Long` type mismatch).
- **Fix:** Renamed relay extensions to `rawStart()`, `rawEndInclusive()`, `rawEndExclusive()`, `containsRaw()`. These names are unique (no instance member conflict), clearly signal the raw-primitive nature of the value, and are consistent with the "raw Long = unboxed ULong bit pattern" semantic.
- **Files modified:** `ULongRangeSyntax.scala`, `ULongRangeRelayTest.scala`
- **Commit:** 6cd7f1a

**2. [Rule 1 - Bug] IllegalAccessException on URangesKt___URangesKt static methods**
- **Found during:** Phase 2 (GREEN) — runtime test failure
- **Issue:** `getMethod()` finds the method but `method.invoke()` throws `IllegalAccessException: class ... cannot access a member of class kotlin.ranges.URangesKt___URangesKt with modifiers "public static final"` under JDK 21 module system.
- **Fix:** Added `m.setAccessible(true)` in `findStatic` helper after `cls.getMethod(...)`. Consistent with Phase 14 pattern (all other relay files use `setAccessible(true)` uniformly).
- **Files modified:** `ULongRangeSyntax.scala`
- **Commit:** 6cd7f1a

**3. [Rule 1 - Bug] Test import scope — type aliases not visible via ULongRangeSyntax.***
- **Found during:** Phase 2 (GREEN) — compile error after creating relay file
- **Issue:** Type aliases `ULongProgressionRelay` etc. are declared at top-level in `package kotlin.interop.ulr`, not inside the `ULongRangeSyntax` object. Importing `ULongRangeSyntax.*` only brings in the object's members; the aliases require `import kotlin.interop.ulr.*`.
- **Fix:** Added `import kotlin.interop.ulr.*` to the test file alongside `import kotlin.interop.ulr.ULongRangeSyntax.*`.
- **Files modified:** `ULongRangeRelayTest.scala`
- **Commit:** 6cd7f1a

## Task Commits

| Task | Name | Commit | Files |
|---|---|---|---|
| RED | ULongRangeRelayTest (failing) | 217e21e | runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala |
| GREEN | ULongRangeSyntax relay + test fixes | 6cd7f1a | runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala, ULongRangeRelayTest.scala |
| DOCS | REQUIREMENTS.md update | a3dbb90 | .planning/REQUIREMENTS.md |

## Surgical Diff Actual vs Budget

| Scope | Budget | Actual |
|---|---|---|
| plugin/src/main | ≤ 50 lines | **0 lines** |
| runtime/src/main (new file) | new file | ~270 lines |
| runtime/src/test (new file) | new file | ~360 lines |

Plugin diff well within budget. Hand-written relay as decided in Plan 23-01.

## Self-Check: PASSED

- `runtime/src/main/scala/kotlin/interop/ulr/ULongRangeSyntax.scala` — FOUND
- `runtime/src/test/scala/kotlin/interop/ULongRangeRelayTest.scala` — FOUND
- `.planning/phases/23-ulr-relay-emission/23-02-SUMMARY.md` — FOUND
- commit 217e21e (RED) — FOUND
- commit 6cd7f1a (GREEN) — FOUND
- commit a3dbb90 (REQUIREMENTS) — FOUND

---
*Phase: 23-ulr-relay-emission*
*Completed: 2026-04-27*
