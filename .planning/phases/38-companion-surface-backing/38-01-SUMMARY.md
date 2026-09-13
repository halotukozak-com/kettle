---
phase: 38-companion-surface-backing
plan: 01
subsystem: testkit
tags: [kotlin, scala3, companion-object, jvmfield, jvmname, http4k, fixture]

# Dependency graph
requires: []
provides:
  - "companionFixture source set/jar/consumable configuration in kettle-testkit (kettle.companion.Signal,
    kettle.companion.Envelope), wired into kettle-metadata-frontend's test task via a resolvable
    companionFixture configuration"
  - "CompanionEvidence: Phase 38's own per-matrix-leg evidence recorder writing to
    kettle.companionEvidence.dir, structurally identical to DataObjectEvidence"
  - "CompanionFixtureTest: a green anti-vacuity bytecode-shape pin (Signal's READY/DONE as real ACC_STATIC
    fields with no companion getter, Envelope$Companion's only real member named create with no invoke
    method, both negative controls present) plus a green RED-baseline measurement test"
  - "Committed evidence: 38-01-fixture-shape-guard-scala-3.9.0.txt, 38-01-red-baseline-scala-3.9.0.txt --
    the honest pre-fix derivation/compile/execute record plans 38-03/38-05 will cite"
affects: [38-02, 38-03, 38-04, 38-05, 38-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "companionFixture source set/jar/consumable-configuration recipe copied verbatim from the existing
      coreFixture/dataObjectFixture shape (kettle-testkit/build.gradle.kts), with its own
      companionFixtureImplementation(kotlin(\"stdlib\")) dependency and its own
      kettle.companionFixture.jar / kettle.companionEvidence.dir jvmArgumentProviders entries"
    - "kettle-metadata-frontend consumer wiring copied verbatim from the existing dataObjectFixture
      resolvable-configuration recipe -- isCanBeConsumed=false/isCanBeResolved=true/isTransitive=false,
      consumed as a file input outside checkFrontendPurity's four scanned classpaths"

key-files:
  created:
    - kettle-testkit/src/companionFixture/kotlin/kettle/companion/Signal.kt
    - kettle-testkit/src/companionFixture/kotlin/kettle/companion/Envelope.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt
    - .planning/phases/38-companion-surface-backing/evidence/38-01-fixture-shape-guard-scala-3.9.0.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-01-red-baseline-scala-3.9.0.txt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "Evidence directory deliberately points at this phase's OWN .planning/phases/38-companion-surface-backing/evidence
    path (kettle.companionEvidence.dir), not the known-stale kettle.dataObjectEvidence.dir property flagged
    in STATE.md Blockers/Concerns (37-03) -- new property, not a reuse-and-hope-it's-fine shortcut."
  - "Signal.PLAIN and Envelope.plainFactory are load-bearing negative controls, not filler: they pin that
    the ordinary (non-@JvmField / non-@JvmName) companion-member path keeps working unchanged through
    plans 38-03/38-04."

patterns-established:
  - "A synthetic fixture's own bytecode shape must be pinned with real ASM ClassNode reads (not merely
    'it compiles'), asserting both the presence of the exact expected member/field AND the documented
    ABSENCE of the wrong-shaped alternative (no getREADY/getDONE getter; no invoke method on
    Envelope$Companion) -- this is what makes the pin a genuine anti-vacuity guard, not a smoke test."

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-09-13
---

# Phase 38 Plan 01: Companion-surface fixture substrate + RED baseline Summary

**Landed a synthetic, network-free `companionFixture` jar (real kotlinc-compiled `@JvmField`-hoisted
companion constants and an `@JvmName("create")`-renamed `operator fun invoke`) wired into both
`kettle-testkit` and `kettle-metadata-frontend`, pinned its real bytecode shape with ASM, and recorded the
honest pre-fix derivation/compile/execute baseline as committed evidence — zero production code touched.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2/2 completed
- **Files modified:** 2 build files; 6 files created (2 fixture sources, 2 test sources, 2 evidence files)

## Accomplishments

- `companionFixture` source set (`kettle.companion.Signal`, `kettle.companion.Envelope`), jar, and
  `companionFixtureElements` consumable configuration added to `kettle-testkit/build.gradle.kts`, copying
  the existing `coreFixture`/`dataObjectFixture` recipe verbatim (source set, jar task, consumable
  configuration, `Implementation(kotlin("stdlib"))` dependency, `tasks.test` `inputs.files` +
  `jvmArgumentProviders` entries).
- Mirror consumer-side wiring added to `kettle-metadata-frontend/build.gradle.kts`: a resolvable
  `companionFixture` configuration (`isCanBeConsumed=false`, `isCanBeResolved=true`,
  `isTransitive=false`), consumed as a file input outside `checkFrontendPurity`'s four scanned classpaths.
- `./gradlew :kettle-testkit:companionFixtureJar` and `./gradlew :kettle-metadata-frontend:test` both
  BUILD SUCCESSFUL; the produced jar carries all four expected `kettle/companion/*.class` entries
  (`Signal.class`, `Signal$Companion.class`, `Envelope.class`, `Envelope$Companion.class`).
- `CompanionEvidence` (the structural twin of `DataObjectEvidence`) writes into
  `kettle.companionEvidence.dir`, this phase's own evidence directory — never the stale
  `kettle.dataObjectEvidence.dir`.
- `CompanionFixtureTest` lands two green tests:
  1. An ASM-based anti-vacuity bytecode-shape pin: `Signal.class` really declares `READY`/`DONE` as real
     `ACC_STATIC` fields typed `Lkettle/companion/Signal;`; `Signal$Companion.class` declares NO
     `getREADY`/`getDONE` getter (but DOES declare `getPLAIN`, the negative control);
     `Envelope$Companion.class`'s only real compiled factory member is `create(Ljava/lang/String;I)...`
     with NO method named `invoke` at all (but DOES declare `plainFactory`, the negative control).
  2. A RED-baseline measurement driving the real production `DerivedJarAssembler.assemble()` over the
     fixture jar, attempting a Scala 3 `-Werror` compile of four call shapes (`Signal.READY`,
     `Signal.PLAIN`, `Envelope("a",1)`, `Envelope.create("b",2)`), and recording everything (skip list,
     mapper-unsupported, front-end diagnostics, derived `.tasty` entries, full compiler output, per-method
     execution outcomes) before any assertion. The recorded compile failed with
     `value create is not a member of object kettle.companion.Envelope` and a 4-entry runtime-backing skip
     list reproducing both http4k-shaped diagnostics from 38-RESEARCH.md
     (`Envelope$.invoke expected Envelope$Companion.invoke(...) but that host declares under 'invoke': []`,
     `Signal$.READY expected Signal$Companion.getREADY() but that host declares under 'getREADY': []`, and
     the `DONE` twin) — the fixture faithfully reproduces both COMPANION-01 and COMPANION-02's real
     triggering shapes.

## Task Commits

Each task was committed atomically:

1. **Task 1: Add the companionFixture source set, jar, and both modules' wiring** - `4bff3a4` (feat)
2. **Task 2: Pin the fixture's real bytecode shape and record the RED baseline** - `7a109df` (test)

## Files Created/Modified

- `kettle-testkit/src/companionFixture/kotlin/kettle/companion/Signal.kt` - COMPANION-01 trigger: a
  companion with two `@JvmField` constants (`READY`, `DONE`) plus a negative-control ordinary property
  (`PLAIN`).
- `kettle-testkit/src/companionFixture/kotlin/kettle/companion/Envelope.kt` - COMPANION-02 trigger: a
  companion `operator fun invoke` renamed via `@JvmName("create")` plus a negative-control ordinary
  function (`plainFactory`).
- `kettle-testkit/build.gradle.kts` - `companionFixture` source set/jar/consumable configuration,
  `companionFixtureImplementation(kotlin("stdlib"))`, `tasks.test` `inputs.files(companionFixtureJar)` and
  two new `jvmArgumentProviders` entries (`kettle.companionFixture.jar`, `kettle.companionEvidence.dir`).
- `kettle-metadata-frontend/build.gradle.kts` - resolvable `companionFixture` configuration, the
  `add("companionFixture", project(...))` dependency, `tasks.test` `inputs.files`/`jvmArgumentProviders`
  wiring.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionEvidence.kt` - Phase 38's own
  per-matrix-leg evidence recorder.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` - the bytecode-shape
  anti-vacuity pin + RED-baseline measurement test.
- `.planning/phases/38-companion-surface-backing/evidence/38-01-fixture-shape-guard-scala-3.9.0.txt` -
  the fixture's real ASM-read field/method inventory.
- `.planning/phases/38-companion-surface-backing/evidence/38-01-red-baseline-scala-3.9.0.txt` - the full
  pre-fix derivation/compile/execute record.

## Decisions Made

- `kettle.companionEvidence.dir` is a brand-new property pointing at this phase's own evidence directory,
  deliberately NOT reusing the known-stale `kettle.dataObjectEvidence.dir` (logged in STATE.md
  Blockers/Concerns from plan 37-03) — the pre-existing stale wiring is left untouched, out of this plan's
  scope.
- Both fixture files omit default parameter values by design — defaults are DEFAULTBRIDGE-01's (Phase 39)
  territory and would have contaminated this phase's measurement.

## Deviations from Plan

None — plan executed exactly as written. Both tasks' automated verification commands and acceptance
criteria passed on the first attempt with no auto-fixes needed.

## Issues Encountered

None.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- The `companionFixture` jar, both modules' wiring, and the RED baseline are all in place for plans 38-03
  (COMPANION-01 engine fix) and 38-04 (COMPANION-02 engine fix) to test RED-then-GREEN against, and for
  plan 38-05's separate real-http4k proof to cite.
- `Signal.PLAIN`/`Envelope.plainFactory`'s negative-control pins mean any regression in the ordinary
  (non-`@JvmField`/non-`@JvmName`) companion-member path will be caught by `CompanionFixtureTest` itself.
- No blockers for 38-02.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-13*

## Self-Check: PASSED

All 8 claimed files found on disk; both task commit hashes (4bff3a4, 7a109df) found in git log.
