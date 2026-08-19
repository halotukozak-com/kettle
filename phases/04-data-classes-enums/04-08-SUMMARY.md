---
phase: 04-data-classes-enums
plan: 08
subsystem: kettle-compiler-plugin
tags: [kotlin-ir, enum, tasty, scala3, exhaustivity, acceptance-test]

# Dependency graph
requires:
  - phase: 04-05
    provides: EnumSynthesis in KotlinToScala3Mapper (model-level enum mapping, dropped-body diagnostic text)
  - phase: 04-06
    provides: Scala3TreePickler enum-root/enum-companion TASTY pickling, the @Child annotation fix
provides:
  - Real-Kotlin-through-real-pipeline DATA-02 acceptance for parameterless enums (SimpleEnumAcceptanceTest)
  - Real-Kotlin-through-real-pipeline DATA-02 acceptance for enums with constructor arguments and
    per-entry anonymous-body overrides (EnumClassCaseAcceptanceTest)
  - A real production bug fix in IrModuleExtractor (entries property leak) discovered by running these
    tests against real scalac
affects: ["04-09 (runtime backing for DATA-01/DATA-02)", "phase-4 verification"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Kotlin's synthesized enum members split across two IR declaration kinds: values/valueOf are
      IrSimpleFunction, entries is IrProperty (val entries: EnumEntries<T>) -- a synthetic-member filter
      written against only one kind silently misses the other and must be checked on both extraction
      paths independently."

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt
  modified:
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt

key-decisions:
  - "DATA-02 is NOT marked complete in REQUIREMENTS.md by this plan -- it stays [ ] Pending, per this
    plan's own objective and the pattern 04-07 established for DATA-01. Real Kotlin enums now TYPECHECK
    end-to-end against real scalac, but Color$.class is an empty carrier with no MODULE$ and no method
    bodies, so Color.RED/Color.values would throw NoSuchMethodError if EXECUTED. 04-09 (not yet planned)
    closes DATA-02 for real by adding runtime backing."

patterns-established:
  - "A synthetic-member exclusion list (ENUM_SYNTHETIC_NAMES) must be applied at every IR declaration
    filter site that could carry one of its names, not just the most obvious one -- functions and
    properties are separate IrDeclaration subtypes and are filtered independently in IrModuleExtractor."

requirements-completed: []  # DATA-02 deliberately NOT marked complete -- see key-decisions and Requirements section below

# Metrics
duration: ~20min (this resumed session; continues a prior session interrupted mid-Task-1 by machine sleep)
completed: 2026-08-19
---

# Phase 4 Plan 08: Real-Kotlin-through-real-pipeline DATA-02 acceptance for enums Summary

**Real Kotlin `enum class` declarations — parameterless, with constructor arguments, and with per-entry
anonymous-body overrides — now compile through the real Kettle plugin into TASTY that real scalac 3.3.8/3.8.4
resolves, typechecks, and genuinely enforces exhaustivity for (`-Werror` catches a missing case with a real
`E029` diagnostic); one real production bug (an `entries` property leak past the enum-synthetic-member
filter) was found and fixed along the way.**

## Performance

- **Duration:** ~20 min this resumed session (prior session left `SimpleEnumAcceptanceTest.kt` as an
  uncommitted-but-compiling draft, preserved in `wip` commit `b79e18d`, killed by a machine sleep before it
  had ever been run)
- **Tasks:** 2 (both `type="auto" tdd="true"`)
- **Files modified:** 4 (2 test files created, 1 production file + 1 unit test file fixed)

## Accomplishments

- `SimpleEnumAcceptanceTest` (9 tests, both matrix legs): a real `enum class Color { RED, GREEN, BLUE }`
  compiled by a real kotlinc with `KettlePluginRegistrar` attached produces TASTY a real scalac accepts —
  every case nameable with Kotlin's own spelling (Scala-cased `Red` correctly rejected), full companion
  scaffolding (`values`/`valueOf`/`fromOrdinal`/`ordinal`) callable, an exhaustive match compiles clean under
  `-Werror`, a non-exhaustive one is genuinely diagnosed, an undeclared case and Kotlin's own `entries`
  static both correctly fail to resolve, and `tasty-query` sees the `Enum` parent plus every declared
  companion member. Also includes the plan's required "no landmine" mixed-module test (data class + enum +
  object + top-level function + interface in one compilation).
- `EnumClassCaseAcceptanceTest` (7 tests, both matrix legs): a parameterised `Planet(mass, radius)` enum
  exposes its properties and is exhaustively matchable; a `State` enum with two per-entry anonymous-body
  overrides still emits a `.tasty`, reports one `anonymous-class body is dropped` diagnostic per entry, keeps
  its cases nameable/matchable and its abstract root member (`signal()`) callable; a single-entry enum
  (`Only { SOLE }`) works; and 04-02 Decision A is pinned by a positive/negative pair — `WAITING` is readable
  as a companion member but treating it as a TYPE fails to compile, and no Kettle-authored `State$WAITING.tasty`
  is ever written (Kotlin's own `State$WAITING.class` from compiling the override body is unrelated kotlinc
  output, not a Kettle artifact, and is explicitly not asserted against).
- Real production bug found and fixed (see Deviations below): `IrModuleExtractor` excluded Kotlin's
  synthesized enum statics (`values`/`valueOf`/`entries`) only from `IrSimpleFunction` extraction. `entries`
  is actually an `IrProperty` (`val entries: EnumEntries<T>`), not a function, so it silently reached
  `KClassDecl.properties` and the mapper reported a spurious diagnostic
  (`kotlin.enums.EnumEntries is not representable in Phase 3`) for every real Kotlin enum — this was masked
  in every prior Phase 4 plan because none of them compiled a real Kotlin enum through the real pipeline
  until this one.

## Task Commits

1. **Task 1: DATA-02 acceptance — a parameterless Kotlin enum through the real pipeline** - `3263f2d` (test)
   — includes the `IrModuleExtractor`/`IrModuleExtractorTest` bug fix, since it was found and fixed inside
   this task's TDD loop, not a separate step
2. **Task 2: DATA-02 acceptance — enums with constructor arguments and per-entry body overrides** - `90c924b` (test)

Note: `SimpleEnumAcceptanceTest.kt`'s file content itself was authored in the prior interrupted session and
landed in `wip` commit `b79e18d`; this session's Task 1 commit is the point at which it was actually run
against real scalac for the first time, found the `entries` bug, and both were fixed/verified together.

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt` - 9 real-pipeline
  acceptance tests for a parameterless Kotlin enum, including the mixed-module "no landmine" test
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt` - 7 real-pipeline
  acceptance tests for parameterised enum entries and per-entry body overrides, pinning 04-02 Decision A
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - properties are now
  also filtered against `ENUM_SYNTHETIC_NAMES` for `ENUM_CLASS` owners, not just functions
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - regression test
  pinning `entries`' exclusion from `properties` specifically (the existing test only covered `functions`)

## Decisions Made

- DATA-02 is intentionally left `[ ]` Pending in `.planning/REQUIREMENTS.md` — see Requirements section
  below. This plan proves TYPECHECKING only; 04-09 (runtime backing, not yet planned) is required to close
  DATA-02 for real.
- The `no nested case-class type is emitted for any entry` test asserts absence of a Kettle-authored
  `State$WAITING.tasty` only, not `State$WAITING.class` — Kotlin's own compilation of the anonymous
  per-entry body override legitimately produces that `.class` file independent of anything Kettle does; an
  assertion against it would be testing kotlinc's behavior, not Kettle's.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `entries` enum-synthetic property leaked past the extractor's synthetic-member filter**

- **Found during:** Task 1, first real run of `SimpleEnumAcceptanceTest` (TDD RED — the draft test file
  compiled clean but had never been executed against real scalac before this session)
- **Issue:** `IrModuleExtractor.isSynthesizedEnumMember()` only screens `IrSimpleFunction` declarations
  against `ENUM_SYNTHETIC_NAMES = {"values", "valueOf", "entries"}`. Kotlin synthesizes `entries` as a
  **property** (`val entries: EnumEntries<T>`), not a function — `values()`/`valueOf(...)` are functions,
  but `entries` is not. The class-level `properties` extraction had no equivalent filter, so `entries` reached
  `KClassDecl.properties`, and `KotlinToScala3Mapper`'s property mapper reported a diagnostic
  (`property kettle.sample.Color.entries: applied generic type kotlin.enums.EnumEntries is not
  representable in Phase 3`) for every real Kotlin enum. This caused two acceptance-test failures:
  `out.kettleWarnings.isEmpty()` was false on both the plain `Color` fixture and the mixed-module fixture.
- **Fix:** Filter `irClass.declarations.filterIsInstance<IrProperty>()` against
  `ENUM_SYNTHETIC_NAMES` for `ENUM_CLASS` owners, reusing the same constant the function-side filter
  already used, before mapping to `KPropertyDecl`.
- **Files modified:** `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` (regression test added)
- **Commit:** `3263f2d`

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Necessary for correctness — without the fix, every real Kotlin enum (not just this
plan's fixtures) would report a spurious Kettle diagnostic. No scope creep; the fix is scoped to the exact
declaration this plan's fixtures exercise.

## Issues Encountered

None beyond the deviation above. `kotlin.Double` was already present in `Scala3TypeMapping`'s builtin table
(confirmed before writing the `Planet` fixture), so no mapper gap needed fixing there, contrary to the
plan's contingency note.

## User Setup Required

None - no external service configuration required.

## Requirements

Per this plan's own objective (and confirmed unchanged from 04-06/04-07's precedent): **DATA-02 is NOT
closed by this plan.** `.planning/REQUIREMENTS.md` is left unchanged — DATA-02 stays `[ ]` Pending. This
plan proves the TASTY-representation half: real Kotlin enum source, through the real plugin, into TASTY a
real scalac resolves, typechecks, and enforces exhaustivity for. It does NOT prove runtime behavior —
`Color.RED`, `Color.values`, `Planet.EARTH.mass` and `State.WAITING.signal()` all typecheck here but would
throw `NoSuchMethodError` if actually executed, because Kettle authors `Color$.class`/`Planet$.class`/
`State$.class` as empty carriers with no `MODULE$` and no method bodies. Closing DATA-02 for real needs
04-09 (runtime backing), which per `.planning/STATE.md`'s existing Blocker is not yet planned.

**Non-exhaustive-match diagnostic status (for 04-09 / phase verification):** the non-exhaustive match
diagnostic DID fire correctly for a real Kotlin-derived enum — `SimpleEnumAcceptanceTest`'s
`a non-exhaustive match is diagnosed` test passed on both matrix legs, with real scalac's own
`E029 Pattern Match Exhaustivity Warning` escalated to a hard failure under `-Werror`. This mirrors 04-06's
finding for the hand-built twin (`EnumShapeAcceptanceTest`) exactly — no gap here to carry forward.

## Next Phase Readiness

- Both planned wave-4 acceptance test classes are green on both matrix legs (`scalac 3.8.4` default,
  `-PscalaTestVersion=3.3.8` LTS floor); whole `:kettle-compiler-plugin:test` module confirmed green on both
  legs after these changes (not just the two new test classes in isolation).
- All 8 planned Phase 4 plans (04-01..04-08) are now executed. Per the existing STATE.md Blocker, Phase 4
  cannot close until a 9th plan (04-09, runtime backing for DATA-01/DATA-02) is planned and executed —
  `/gsd:plan-phase 4` (or equivalent) is still required before Phase 4 verification.
- The `entries`-property fix is a general correctness fix, not scoped narrowly to this plan's fixtures — any
  future real Kotlin enum compiled through Kettle now extracts cleanly with zero Kettle diagnostics.

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-19*

## Self-Check: PASSED

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SimpleEnumAcceptanceTest.kt` - FOUND
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumClassCaseAcceptanceTest.kt` - FOUND
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - FOUND
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/IrModuleExtractorTest.kt` - FOUND
- commit `b79e18d` (prior-session wip, test file draft) - FOUND
- commit `3263f2d` (Task 1 + entries-property bug fix) - FOUND
- commit `90c924b` (Task 2) - FOUND
