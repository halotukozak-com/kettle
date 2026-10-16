---
phase: 83-value-class-position-reach
plan: 03
subsystem: derivation
tags: [value-class, nested, interface, erasure, kotlin-mapper, scala3, jvm-inline]

# Dependency graph
requires: ["83-02"]
provides:
  - "A nested value-class chain with an interface-implementing intermediate level is consumable at boxed positions (nullable return/parameter, List element) from a real Scala 3 caller, not just at direct-position function erasure"
  - "unrepresentableConstruct/unrepresentableReason in Scala3TypeMapping.kt refuse only a value class declaring its own type parameter(s); the nested+interface VALUE_CLASS refusal and its nestedValueClassChainHasInterfaceLevel helper are gone"
  - "docs/FEATURE_PARITY.md and docs/SUPPORT.md match the measured boundary; the plain-nested-construction fix from 83-02 is disclosed as a found-in-passing fix"
  - "Phase 83's closing gate evidence, and the correction that this project's Scala 3 test matrix collapsed to a single leg (3.9.0) on 2026-10-02, before this phase's own research/planning started"
affects: [84-value-class-member-property-ctor-param-reach]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "unrepresentableConstruct/unrepresentableReason's VALUE_CLASS refusal is now scoped to exactly one condition (ref.typeArguments.isNotEmpty(), i.e. a value class declaring its own type parameter) -- no other value-class shape is refused at any position"

key-files:
  created:
    - .planning/phases/83-value-class-position-reach/83-GATE-EVIDENCE.md
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - docs/FEATURE_PARITY.md
    - docs/SUPPORT.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/phases/83-value-class-position-reach/83-VALIDATION.md

key-decisions:
  - "Task 1 took the SUCCESS path, not the fallback: measuring the boxed nested+interface shape on a real JVM confirmed it round-trips correctly once unrepresentableConstruct/unrepresentableReason stop refusing it, so the refusal and nestedValueClassChainHasInterfaceLevel were deleted outright rather than kept as a measured residual"
  - "Found and corrected a stale premise in this phase's own planning artifacts (83-VALIDATION.md, all three PLAN.md files): the project's Scala 3 test matrix collapsed to a single leg (kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0, CI dedupes) in commit 8c34f2c8 on 2026-10-02, eleven days before this phase's research started on 2026-10-13. The '-PscalaTestVersion=3.3.8 alt leg' every plan in this phase instructed running against no longer exists in the real build; it was carried over from an older convention nobody re-checked against the current gradle.properties. No code or test behavior was affected -- the 3.3.8 runs already done in 83-01/83-02 were extraneous, not wrong -- but 83-VALIDATION.md's Test Infrastructure section is corrected so future phases don't repeat this"
  - "The phase's closing gate ran once (single leg) and is red with 5 pre-existing, unrelated failure clusters (kettle-runtime:compileTestScala coroutine-SPI mismatch, DataObjectFixtureTest, RequestBodyFixtureTest, KettleKmpGroundTruthDualTargetTest, Mill/SbtPluginArrowValidationTest's known kotlin-stdlib sha256 mismatch). Every one reproduces byte-for-byte on the pre-phase base commit b385ff5e in a disposable worktree, recorded in 83-GATE-EVIDENCE.md per kettle-gsd-phase-workflow's disclosure convention -- none block the phase per that skill's own rule (a red blanket gate does not block a tick when every failure reproduces on the pre-phase commit)"

patterns-established: []

requirements-completed: ["VALCLASS-11"]

# Metrics
duration: ~3h (spread across multiple resumed sessions; active work well under an hour)
completed: 2026-10-16
---

# Phase 83 Plan 03: Boxed-Position Nested+Interface Narrowing, Docs, and Phase Gate Summary

**Measured the boxed-position nested+interface value-class shape on a real JVM, confirmed it is consumable, narrowed `unrepresentableConstruct`/`unrepresentableReason` to drop the now-unnecessary refusal, corrected every doc to the measured boundary, and closed Phase 83's gate -- also catching and correcting a stale "two Scala legs" premise baked into this phase's own planning.**

## Performance

- **Duration:** ~3h wall-clock across several resumed executor/orchestrator sessions (each individual
  session's active work was well under an hour; the wall-clock span reflects repeated background-task
  interruptions across session boundaries, not continuous effort)
- **Started:** 2026-10-13 (RED tests + narrowing fix)
- **Completed:** 2026-10-16
- **Tasks:** 2
- **Files modified:** 8 (3 production/test, 3 docs, 2 planning bookkeeping) + 1 new evidence file

## Accomplishments

- `outerOrNull(5)`, `describe(Outer(6))`, and `countOuters(List(Outer(1), Outer(2)))` over a nested chain
  whose inner level implements `Comparable<Inner>` now round-trip correctly from a real Scala 3 caller on a
  real JVM (`"Outer(i=Inner(v=5))|Outer(i=Inner(v=6))|2"`), matching the already-working plain-nested
  control.
- `unrepresentableConstruct`/`unrepresentableReason` in `Scala3TypeMapping.kt` now refuse exactly one shape
  (a value class declaring its own type parameter); `nestedValueClassChainHasInterfaceLevel` and its
  KDoc are deleted (no remaining caller, confirmed via grep).
- `ValueClassAcceptanceTest`'s class KDoc, `docs/FEATURE_PARITY.md`'s Supported row and Deferred table, and
  `docs/SUPPORT.md` all now say a nested value-class chain is representable at every depth, with or without
  an interface-implementing level, constructible from Scala at every depth.
- `docs/FEATURE_PARITY.md` discloses plan 83-02's un-scoped plain-nested-construction fix as a found-in-passing
  fix, per that plan's own hand-off instruction.
- Two more stale "stays refused" assertions were flipped in this plan (`Scala3TypeMappingTest`'s
  `a single-level interface-implementing value class is representable, unlike a nested one`, renamed to
  `a single-level or nested interface-implementing value class is representable`); the
  `a value class declaring its own type parameter stays refused` control test stays green, unmodified.
- VALCLASS-09 and VALCLASS-11 are both ticked `[x]` Complete in `REQUIREMENTS.md`; Phase 83 and all three
  of its plans are marked complete in `ROADMAP.md`.

## Corrected premise: the Scala 3 test matrix is a single leg, not two

While running this plan's closing gate, discovered that `gradle.properties`'s `kettleScalaLtsVersion` and
`kettleScalaLatestVersion` are both `3.9.0` (commit `8c34f2c8`, 2026-10-02 -- "bump Scala LTS to 3.9.0,
collapse CI matrix when LTS == latest"), and `.github/workflows/ci.yml` generates its matrix from those two
values, deduping to one leg when they're equal. There is no `3.3.8` leg in the real build or CI anymore --
it was retired eleven days before this phase's own research (2026-10-13) started. `83-VALIDATION.md` and all
three of this phase's `PLAN.md` files nonetheless instructed running every gate against
`-PscalaTestVersion=3.3.8` as a second leg, carried over from an older convention nobody re-checked. This
had no effect on correctness -- the measured SC1/SC2/SC3/SC4 value-class behaviors in 83-01/83-02 were
correctly verified against the one real version (`3.9.0`) either way, and the extra `3.3.8` runs were simply
unnecessary, not wrong. A `-PscalaTestVersion=3.3.8` build was caught running during this plan's execution
(two separate background-process interruptions had delayed noticing this) and was stopped; `83-VALIDATION.md`
is corrected so future phases (84-88) don't repeat the two-leg instruction.

## Gate Evidence

Full `./gradlew build --continue` (single leg, `kettleScalaLatestVersion` default) is red with 5
pre-existing, unrelated failure clusters -- none touching this phase's production diff
(`KotlinToScala3Mapper.kt`, `Scala3TypeMapping.kt`, `RuntimeBackingSpec.kt`). Every failure reproduces
byte-for-byte on the pre-phase base commit `b385ff5e` in a disposable worktree. Full detail, including the
reproduction commands and each failure's exact text, is in `83-GATE-EVIDENCE.md`.

**PHASE83-GATE: PASS (disclosed: 5 pre-existing failure clusters, all reproduced on base; zero regressions)**

## Task Commits

1. **Task 1: RED -- boxed-position nested value-class tests, then narrow the refusal (measured SUCCESS path)**
   - `b2aca455` (test, RED)
   - `611135e5` (fix, GREEN -- success path, not fallback)
2. **Task 2: Docs to the measured boundary, disclose the plain-nested fix, phase gate, close VALCLASS-11**
   - `dcf95614` (docs: KDoc, FEATURE_PARITY.md, SUPPORT.md)
   - `00e7364f` (docs: tick VALCLASS-11, mark Phase 83 complete, correct the stale alt-leg claim, record gate evidence)

_Note: Task 1 is RED-first TDD -- the interface-boxed acceptance test and the flipped mapper-unit test
failed for the measured reasons (FUTURE-05 diagnostics naming the three refused functions) while the
plain-nested control passed, confirming the control/experiment split was correctly set up before any
production-code change (`git diff --stat -- '*/src/main/*'` empty at the RED commit). Task 2's fix commit
removed the refusal and the dead helper with zero test-assertion edits beyond Task 1's own flip._

## Files Created/Modified

- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` - `unrepresentableConstruct`/
  `unrepresentableReason`'s VALUE_CLASS refusal narrowed to the own-type-parameter case only;
  `nestedValueClassChainHasInterfaceLevel` and its KDoc deleted
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/Scala3TypeMappingTest.kt` - Flipped the nested+interface
  "stays refused" unit test to assert both `unrepresentableReason`/`unrepresentableConstruct` are null; the
  own-type-parameter control test is untouched and still green
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - Added
  `NESTED_VC_BOXED_FIXTURE` (plain-nested control) and `NESTED_VC_IFACE_BOXED_FIXTURE` (interface-boxed
  experiment) with a shared `assertNestedBoxedRoundTrip` helper; corrected the class KDoc's representable/
  refused lists; Task 2 further corrected the "Still refused" framing to match the final measured boundary
- `docs/FEATURE_PARITY.md` - Widened the Supported row to cover nested chains at any depth including an
  interface-implementing level; deleted the now-shipped nested+interface Deferred row; added a disclosed
  Known-gaps bullet for plan 83-02's un-scoped plain-nested-construction fix
- `docs/SUPPORT.md` - Deleted the stale "Nested value-class chain with an interface-implementing level" Not
  Supported row; noted nested chains are included in the companion-apply construction support
- `.planning/REQUIREMENTS.md` - Ticked `VALCLASS-09` and `VALCLASS-11` both `[x]` Complete; updated the
  traceability table and coverage footer (2/8 complete)
- `.planning/ROADMAP.md` - Marked Phase 83 and all three of its plans (83-01/83-02/83-03) complete in the
  Summary section and the Progress table
- `.planning/phases/83-value-class-position-reach/83-VALIDATION.md` - Corrected the Test Infrastructure,
  Sampling Rate, and 83-03-T2 verification-map rows to drop the stale "alt leg 3.3.8" instructions
- `.planning/phases/83-value-class-position-reach/83-GATE-EVIDENCE.md` - New: full single-leg gate result,
  the 5 pre-existing failure clusters, and their base-commit reproduction

## Decisions Made
- See `key-decisions` in frontmatter above.

## Deviations from Plan

- **Test matrix correction (not anticipated by the plan):** the plan's own Task 2 instructed a full two-leg
  gate (`./gradlew build --continue` then `-PscalaTestVersion=3.3.8`). Mid-execution, confirmed the second
  leg does not exist in the real build/CI matrix (see "Corrected premise" above) and ran a single-leg gate
  instead, with `83-VALIDATION.md` corrected to match. This is a stricter-than-planned verification, not a
  weaker one: the single real leg's full gate was run to completion with every failure traced to the
  pre-phase base commit.
- Everything else executed as planned: Task 1's measurement took the SUCCESS path exactly as the plan's own
  "Scope Decision" anticipated as the likely outcome (boxed positions consumable once the refusal mirroring
  83-02's removed direct-position guard is itself removed).

## Issues Encountered

- Several background-process interruptions (the executing session and its background Gradle builds were
  each interrupted and resumed more than once across this plan's wall-clock span) delayed closing the
  phase, but caused no data loss -- each resume picked up from the last committed state, confirmed via
  `git log`/`git status` before continuing, per `subagent-session-limit-recovery`.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 83 (Value-Class Position Reach) is fully complete: all three plans landed, both its requirements
  (`VALCLASS-09`, `VALCLASS-11`) are ticked Complete, and the closing gate is evidenced green-apart-from-
  pre-existing-failures.
- Phase 84 (Value-Class Member/Property/Ctor-Param Reach, `VALCLASS-13`) has not yet had its own
  discuss-phase/research/plan steps run.
- Any future phase in this milestone (84-88) should run its gate as a single Scala leg
  (`./gradlew build --continue`, no `-PscalaTestVersion` override) -- the two-leg convention this phase
  started with is retired.
- No blockers.

---
*Phase: 83-value-class-position-reach*
*Completed: 2026-10-16*

## Self-Check: PASSED
