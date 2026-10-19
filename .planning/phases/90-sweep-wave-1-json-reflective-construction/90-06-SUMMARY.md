---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 06
subsystem: testing
tags: [collision-check, kettle-testkit, exposed-core, kotlinx-serialization-json, jackson-module-kotlin, moshi-kotlin, feature-parity, gate-evidence]

# Dependency graph
requires:
  - phase: 90-sweep-wave-1-json-reflective-construction
    provides: "90-01..90-05's shared reflectiveTargetFixture, the four real-library proof tests, and their five evidence files -- all merged to master before this closing plan ran"
provides:
  - "JsonReflectiveLibrariesCollisionTest.kt: a real cross-library namespace-collision check across exposed-core, kotlinx-serialization-json, and jackson-module-kotlin's derived jars (moshi-kotlin excluded -- it has no derived jar), measuring ZERO duplicate .class/.tasty entries, ZERO shared $package facade packages, and a successful combined -Werror compile + real JVM run"
  - "90-GATE-EVIDENCE.md: the phase's closing evidence -- four library verdicts copied byte-for-byte, the collision result, a clean module-scoped gate (311 tests/0 failures/0 errors/1 pre-existing skip), and a zero-engine-fix confirmation across all 15 phase commits"
  - "6 new Known-gap bullets in docs/FEATURE_PARITY.md: exposed-core's Table-subclassing and ComparisonOp-upcast compile failures, kotlinx-serialization-json's Json.Default collision and JsonObject.get delegation gap, jackson-module-kotlin's reified-generics family (named against a real library for the first time), and moshi-kotlin's whole-jar derivation abort (flagged as a generic risk)"
  - "COMMUNITY-03/04/05/06 ticked Complete in REQUIREMENTS.md with their real measured verdicts (PARTIAL/PARTIAL/BLOCKED/PARTIAL)"
affects: [91-sweep-wave-2-collections-logging-html-koin, 92-sweep-wave-3-coroutines-datetime, 93-closing-disclosure-collision-blanket-gate]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A flat cross-library collision-check test class with its own file-private jar-selection/entry-inspection helpers, deriving several libraries' jars in one method and comparing their raw zip entries/tasty-facade directories for overlap before attempting any combined compile"
    - "Artifact-identity de-duplication for a union sibling classpath (strip the trailing -<version>.jar suffix via a non-greedy first-hyphen-before-a-digit regex), so multiple pinned releases of the same transitive sibling (three different kotlin-reflect versions here) collapse to one chosen version instead of shadowing each other on one classpath"
    - "When a library's own derivation aborts with an IllegalStateException before returning any report, catch it in the collision check too and assert the identical measured message, rather than silently excluding that library -- confirms the abort is stable and not something the shared classpath triggered"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonReflectiveLibrariesCollisionTest.kt
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-GATE-EVIDENCE.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-VALIDATION.md

key-decisions:
  - "moshi-kotlin cannot participate in the jar-entry/facade-directory collision comparison at all, because DerivedJarAssembler.assemble throws IllegalStateException before ever returning a derived jar for it (the same pre-existing whole-jar abort pinned in 90-05) -- the collision test catches and re-asserts that identical exception rather than silently skipping moshi-kotlin out of the check, and the combined Scala consumer uses only the three libraries that do have a derived jar and at least one already-passing call."
  - "The union sibling classpath's three competing kotlin-reflect releases (exposed-core pins 2.3.20, jackson-module-kotlin pins 2.1.21, moshi-kotlin pins 1.8.21) collapse to one chosen version (2.3.20, the highest) via a general artifact-identity de-duplication helper, not a special case -- measured to work correctly at runtime: jackson-module-kotlin's own jacksonObjectMapper() facade still applies the Kotlin constructor default correctly when run against exposed-core's newer kotlin-reflect, so no taxonomy-4 sibling-version-choice failure needed recording."
  - "All four libraries' real, measured verdicts (3x PARTIAL, 1x BLOCKED) are recorded exactly as landed in 90-01..90-05 -- none rounded up to FULL PASS and none understated -- per this milestone's binding scope override forbidding inline fixes for any gap found in Phases 90-92."
  - "The jackson-module-kotlin reified-generics family bullet is a genuinely NEW addition to docs/FEATURE_PARITY.md's Known-gaps list (checked first: the existing reified-type-parameter mention at line 222 lives in a different table describing the general mechanism, not a Known-gap bullet naming a specific real library) -- added rather than treated as a duplicate."

patterns-established:
  - "A phase-closing collision check that measures real zip-entry/tasty-facade overlap directly (not merely 'no compile error'), so a theoretical collision risk is confirmed absent rather than assumed absent from a clean compile alone."

requirements-completed: [COMMUNITY-03, COMMUNITY-04, COMMUNITY-05, COMMUNITY-06]

# Metrics
duration: ~90min
completed: 2026-10-19
---

# Phase 90 Plan 06: Closing -- Cross-Library Collision Check, Gate Evidence & Known-Gap Disclosure Summary

**Confirmed zero package-namespace collision across the three wave-1 libraries that derive (exposed-core,
kotlinx-serialization-json, jackson-module-kotlin), reproduced moshi-kotlin's pre-existing whole-jar abort
identically, ran a clean 311-test module gate with zero engine fixes anywhere in the phase, disclosed 6 new
Known gaps in `docs/FEATURE_PARITY.md`, and ticked COMMUNITY-03..06 Complete with their real, unrounded
verdicts (3x PARTIAL, 1x BLOCKED).**

## Performance

- **Duration:** ~90 min of active tool-calling (including two real Gradle runs: the collision test itself,
  ~24s, and the full module-scoped gate, ~4 min)
- **Started:** 2026-10-19T19:30:00Z (approx.)
- **Completed:** 2026-10-19T20:20:12Z
- **Tasks:** 3/3 completed
- **Files modified:** 2 created, 5 modified

## Accomplishments

- Wrote `JsonReflectiveLibrariesCollisionTest.kt` and ran it for real: derived exposed-core,
  kotlinx-serialization-json, and jackson-module-kotlin into three separate jars, found **zero** duplicate
  `.class`/`.tasty` entries and **zero** Scala packages receiving a `$package` facade from more than one
  jar across those three, then compiled one already-passing call per library (`QueryBuilder`'s
  receiver-lambda append, a default-configured `Json` + `ListSerializer(Int)` round trip, and
  `jacksonObjectMapper()` applying a Kotlin constructor default) on one shared, de-duplicated classpath
  under `-Werror` with zero Dotty "Toplevel definition" package-merge errors, and executed it on a real JVM
  for the exact expected result `"users.id|[1,2,3]|5"`. PASSED on the first real run
  (`BUILD SUCCESSFUL`, `tests="1" failures="0" errors="0"`).
- moshi-kotlin's `DerivedJarAssembler.assemble` reproduced the identical, pre-existing
  `IllegalStateException: ... RuntimeBackingPass would silently no-op` whole-jar abort inside this check
  too -- confirmed stable and not triggered or altered by the shared classpath, and correctly excluded from
  the entry/facade comparison since there is no moshi-kotlin derived jar to compare.
- Computed the phase base (`0a8a5aff569334741801c7d81a7d1fc780b44303`) and confirmed, across all 15 of this
  phase's own commits, zero changes under `*/src/main/*` and exactly one pre-authorized `*.gradle.kts`
  change (90-01's own `reflectiveTargetFixture` source set) -- no Kettle engine fix landed anywhere in this
  phase's diff, per the milestone's binding scope override.
- Ran the real module-scoped gate (`./gradlew :kettle-testkit:test --rerun --console=plain`): `BUILD
  SUCCESSFUL in 3m 52s`, 311 tests / 0 failures / 0 errors / 1 pre-existing skip. Both of this project's own
  standing-baseline flaky clusters (`DataObjectFixtureTest`, `RequestBodyFixtureTest`) ran clean this time,
  so no failure attribution or base-reproduction step was needed.
- Wrote `90-GATE-EVIDENCE.md`, aggregating all four libraries' verdicts (copied byte-for-byte, re-verified
  with `grep -F` against each source evidence file), the fixture's `COMPATIBLE` verdict, the scope notes
  (exposed-core's delegated-property DSL, jackson's reified family, no serialization compiler plugin,
  headline-jar-only siblings), the collision check result (`COLLISION-CHECK: ZERO COLLISION`), the module
  gate, and the zero-engine-fix proof, ending in `PHASE90-GATE: PASS`.
- Added 6 new Known-gap bullets to `docs/FEATURE_PARITY.md`: exposed-core's `Table`-subclassing self-type
  completion failure and its separate `ComparisonOp`/`OpBoolean` bad-symbolic-reference upcast failure;
  kotlinx-serialization-json's `Json.Default` name collision and `JsonObject.get` interface-delegation gap;
  jackson-module-kotlin's entire reified-generics family (named against a real, popular library for the
  first time, though the general `REIFIED_TYPE_PARAMETER` mechanism was already documented elsewhere);
  moshi-kotlin's whole-jar derivation abort, flagged as a generic risk for any future plain-class-only
  candidate, not a moshi-specific defect.
- Ticked COMMUNITY-03/04/05/06 Complete in `REQUIREMENTS.md` with each library's real measured verdict
  appended inline, and set each traceability row to `Complete (<VERDICT>)`; hand-edited `ROADMAP.md`'s
  Phase 90 checkbox, all six plan checkboxes, and the Progress row (`6/6 | Complete | 2026-10-19`);
  prepended a new `STATE.md` status entry summarizing the close, with the previous Phase 89 status moved
  under `Previously:`; finalized `90-VALIDATION.md` (status: complete, `nyquist_compliant`/
  `wave_0_complete` both true, all 13 Per-Task Verification Map rows flipped to green, a new `## Scope
  Decision` section, all six Sign-Off checkboxes ticked, `**Approval:** approved 2026-10-19`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Cross-library namespace collision check across the four derived jars** - `078f7581` (test)
2. **Task 2: Module gate with failure attribution, zero-engine-fix check, and 90-GATE-EVIDENCE.md** - `3a8049c1` (docs)
3. **Task 3a: Disclose Known gaps in FEATURE_PARITY.md** - `056d7f2a` (docs)
3. **Task 3b: Hand-close REQUIREMENTS/ROADMAP/STATE/VALIDATION bookkeeping** - `5c627967` (docs)

Per the plan's own Task 3 instructions, step 1 (the `docs/FEATURE_PARITY.md` disclosure) was committed
separately from steps 2-5 (the REQUIREMENTS/ROADMAP/STATE/VALIDATION bookkeeping), matching the plan's own
explicit "commit explicitly" instruction for the FEATURE_PARITY.md change before the final bookkeeping
commit.

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonReflectiveLibrariesCollisionTest.kt` -
  Flat collision-check class: file-private jar-selection/entry-inspection helpers, one `@Test` method that
  derives three libraries, compares raw zip entries and `$package`-facade directories across them, pins
  moshi-kotlin's measured whole-jar abort, de-duplicates the union sibling classpath by artifact identity,
  and compiles+runs one already-passing call per library on one shared classpath.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-GATE-EVIDENCE.md` - Phase base, the
  four libraries' evidence rows and verdict lines, the fixture verdict, scope notes, the cross-library
  collision result, the attributed module gate, the zero-engine-fix proof, and `PHASE90-GATE: PASS`.
- `docs/FEATURE_PARITY.md` - 6 new Known-gap bullets (2 exposed-core, 2 kotlinx-serialization-json, 1
  jackson-module-kotlin, 1 moshi-kotlin).
- `.planning/REQUIREMENTS.md` - COMMUNITY-03/04/05/06 ticked Complete with measured verdicts; traceability
  table updated.
- `.planning/ROADMAP.md` - Phase 90 checkbox, 6 plan checkboxes, Progress row set to `6/6 | Complete`.
- `.planning/STATE.md` - New status entry for Phase 90's close; prior status preserved under `Previously:`.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-VALIDATION.md` - Finalized: complete
  status, all rows green, Scope Decision section, Sign-Off approved.

## Decisions Made

- moshi-kotlin's own derivation abort is re-measured and re-asserted inside the collision check itself
  (not merely cited from 90-05), confirming the abort is stable under a different, shared-classpath context
  and is not itself a new collision-flavored failure mode.
- The union sibling classpath's kotlin-reflect version conflict (three pinned releases across the four
  libraries) is resolved generically by artifact-identity de-duplication rather than a hardcoded special
  case, and the chosen highest version (`2.3.20`) was measured to work correctly for jackson-module-kotlin's
  own reflective construction at runtime -- no taxonomy-4 scope note was needed because nothing failed.
- All four verdicts are recorded exactly as the five prior plans measured them (PARTIAL, PARTIAL, PARTIAL,
  BLOCKED) -- the closing plan's own job is accurate aggregation and disclosure, not re-judgment or
  rounding.

## Deviations from Plan

None - plan executed exactly as written. The one real judgment call (how to handle moshi-kotlin inside a
collision check when it has no derived jar at all) was explicitly anticipated by the plan's own gap-pinning
instruction ("If any of these fails, apply the gap-pinning approach... pin the exact measured outcome...
and record it — do not fix, do not silence a facade"), and was resolved exactly that way: pinned, not
silenced, not treated as a new finding.

## Issues Encountered

None - both real Gradle runs (the collision test and the full module-scoped gate) passed on their first
attempt with no debugging needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 90 is now CLOSED: 6/6 plans, COMMUNITY-03/04/05/06 all Complete with honest, measured verdicts.
- Phases 91 (Sweep Wave 2) and 92 (Sweep Wave 3) are both mutually independent of Phase 90 and of each
  other, depending only on the already-closed Phase 89 -- either can start next without waiting on this
  plan's own output.
- No blockers. The shared `reflectiveTargetFixture` (90-01) and all four real-library proof tests remain
  untouched by this closing plan; this plan's own new test file (`JsonReflectiveLibrariesCollisionTest.kt`)
  is fully isolated from them (read-only consumer of their jar-selection system properties).
- Six new Known-gap bullets in `docs/FEATURE_PARITY.md` are available for Phase 93's own closing-disclosure
  aggregation pass, each citing its own evidence test class path for a future dedicated fix milestone.

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/JsonReflectiveLibrariesCollisionTest.kt
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-GATE-EVIDENCE.md
- FOUND: docs/FEATURE_PARITY.md
- FOUND: .planning/REQUIREMENTS.md
- FOUND: .planning/ROADMAP.md
- FOUND: .planning/STATE.md
- FOUND: .planning/phases/90-sweep-wave-1-json-reflective-construction/90-VALIDATION.md
- FOUND commit: 078f7581
- FOUND commit: 3a8049c1
- FOUND commit: 056d7f2a
- FOUND commit: 5c627967
