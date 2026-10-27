---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 04
subsystem: testing
tags: [exposed-core, real-library-consumer-proof, scala3-dsl, tasty]

# Dependency graph
requires:
  - phase: 97-03
    provides: "Fix 1 (refusal-propagation registry) and Fix 2 (internal nested CLASS/INTERFACE admission), both landed in KotlinToScala3Mapper.kt"
provides:
  - "ExposedCoreRealLibraryConsumerProofTest's three former pinned-gap tests flipped to real value
    assertions against a fresh, cache-cleared derivation of the real, unmodified exposed-core:1.6.0 jar"
  - "End-to-end confirmation that Fix 1 and Fix 2 interact cleanly: all 5 tests in the class pass together
    in one compile unit, exercising Table subclassing, ComparisonOp upcasting, and the + operator overload
    side by side"
affects: ["97-05 (docs/requirements closure)"]

# Tech tracking
tech-stack:
  added: []
  patterns: []

key-files:
  created: []
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt

key-decisions:
  - "Also de-staled the shared usersTableScala helper's own KDoc comment (it referenced 'see the pinned gap
    below', which no longer exists) and renamed each flipped test to drop its negative '-- pinned gap'
    framing, matching the project's own 'no stale framing after a flip' convention."

requirements-completed: []

# Metrics
duration: 9min
completed: 2026-10-22
---

# Phase 97 Plan 04: Flip exposed-core pinned-gap tests to real value assertions Summary

**Three former pinned-gap tests in `ExposedCoreRealLibraryConsumerProofTest` now assert real measured
values (`"users|id|50"`, `"EqOp|true|5"`, `"PlusOp|true"`) against a fresh, cache-cleared derivation of the
real, unmodified `exposed-core:1.6.0` jar, proving both of Phase 97's mapper fixes work together on the
exact real-library call shapes that were pinned as gaps.**

## Performance

- **Duration:** ~9 min
- **Started:** 2026-10-22T19:33:26Z
- **Completed:** 2026-10-22T19:37:30Z (edits+verification); SUMMARY/commit shortly after
- **Tasks:** 1 completed
- **Files modified:** 1

## Accomplishments
- Confirmed the pre-flip baseline on HEAD `e71b82d0` (97-03's fix landed, tests not yet flipped): a fresh,
  cache-cleared run of the class showed all three tripwires already FAILING (not passing) -- because the
  real compile now succeeds under `-Werror`, so `assertTrue(!result.success, ...)` itself fails. This is
  direct, independent confirmation that both mapper fixes already close the real-library gap, before any
  test edit was made.
- Flipped all three pinned-gap tests to real value assertions, each copying the existing 4th test's
  `ConsumerJarOracle.run(...)` call shape verbatim (no new invocation pattern introduced):
  - `a Scala object extending the real Table compiles and resolves tableName, Column name and
    VarCharColumnType colLength` -- measured `"users|id|50"`.
  - `the real top-level eq builds an EqOp and upcasting to ComparisonOp compiles` -- measured
    `"EqOp|true|5"`.
  - `the real plus operator overload builds a PlusOp on the Table subclass` -- measured `"PlusOp|true"`.
- Re-ran the whole class fresh with `~/.kettle/consumer-cache` cleared again: all 5 tests GREEN in one
  compile unit (`BUILD SUCCESSFUL`), confirming zero interaction regression between Fix 1 (refusal
  propagation) and Fix 2 (internal nested CLASS/INTERFACE admission) when both call shapes -- `Table`
  subclassing and `ComparisonOp`/`PlusOp` operator overloads -- are exercised together.
- Left `derive()`, `usersTableScala`, the forbidden-declarations tripwire test, and the `QueryBuilder` test
  byte-identical except for one stale-comment cleanup (see Decisions Made).

## Task Commits

Each task was committed atomically:

1. **Task 1: Flip all three pinned-gap tests to real value assertions, fresh cache-cleared derivation** -
   `c8029b5c` (test)

**Plan metadata:** (this commit, below)

## Evidence: Real Compiler/JVM Output

All three flipped probes compiled under `-Werror` (`result.success=true`, confirmed 4 occurrences of
`result.success=true` in the fresh run's JUnit XML -- one per probe plus the pre-existing `QueryBuilder`
probe) and returned exactly the value each KDoc had named:

| Probe | Returned value (real JVM) | Expected (KDoc-named) | Assertion message |
| --- | --- | --- | --- |
| `TableProbe` | `users\|id\|50` | `"users\|id\|50"` | `Table.tableName\|Column.name\|VarCharColumnType.colLength` |
| `EqProbe` | `EqOp\|true\|5` | `"EqOp\|true\|5"` | `eq's runtime class\|ComparisonOp.expr1 identity\|QueryParameter.value` |
| `PlusProbe` | `PlusOp\|true` | `"PlusOp\|true"` | `+'s runtime class\|CustomOperator.expr1 identity` |
| `ReceiverProbe` (unchanged, 4th test) | `users.id` | `"users.id"` | `QueryBuilder.invoke receiver-lambda append` (unchanged, verified still passing) |

Extracted directly from `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.ExposedCoreRealLibraryConsumerProofTest.xml`
(`<system-out>` println lines):
```
EXPOSED-CORE-E2E-1: users|id|50
EXPOSED-CORE-E2E-2: EqOp|true|5
EXPOSED-CORE-E2E-3: PlusOp|true
EXPOSED-CORE-E2E-4: users.id
```
JUnit XML summary: `tests="5" skipped="0" failures="0" errors="0"`.

**Baseline (pre-edit) failure evidence**, from the same class's fresh run on 97-03's HEAD before this
plan's edit, confirming the fix already flips the compile result (not just a cache artifact):
```
org.opentest4j.AssertionFailedError: expected the pinned gap to still reproduce (compile should FAIL);
if it now succeeds the gap is fixed -- restore the three value assertions instead of this tripwire
==> expected: <true> but was: <false>
```
(All three tripwire tests failed this way, independently, before any edit -- `result.success` was already
`true` on 97-03's HEAD.)

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` -
  Three pinned-gap tests flipped to real value assertions; stale "pinned gap" KDoc framing removed
  throughout (including the shared `usersTableScala` helper's comment); no other test, helper, or
  `*/src/main/*` file touched.

## Decisions Made
- Also cleaned the shared `usersTableScala` helper's own KDoc comment, which referenced "see the pinned gap
  below" -- a dangling reference once all three gaps below it were fixed. This is the same file the plan's
  task scoped for editing, not scope creep into another file.

## Deviations from Plan
None - plan executed exactly as written. All three probes compiled and returned the exact value their own
KDoc had already named; no probe required a second auto-fix attempt or a STOP-and-report.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Both EXPOSED-01 and EXPOSED-02 are now proven end-to-end against the real, unmodified
  `exposed-core:1.6.0` jar, with zero interaction regression demonstrated in one compile unit.
- 97-05 can now close the phase's docs/requirements bookkeeping (`docs/FEATURE_PARITY.md`,
  `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`), none of which this plan
  touched per its own `requirements: []` frontmatter and scope guard.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*

## Self-Check: PASSED
- FOUND: .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-04-SUMMARY.md
- FOUND commit: c8029b5c
