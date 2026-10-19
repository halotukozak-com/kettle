---
phase: 90-sweep-wave-1-json-reflective-construction
plan: 02
subsystem: testing
tags: [exposed-core, scala3, dsl, tasty, derivation, consumer-proof]

# Dependency graph
requires: []
provides:
  - "Real, unmodified exposed-core-1.6.0.jar derived through the production DerivedJarAssembler and gated
    per call site against the derivation report (ExposedCoreRealLibraryConsumerProofTest.kt)"
  - "Two new, previously-undisclosed real Kettle engine gaps, each pinned as a tripwire per the milestone's
    scope override: (1) ANY Scala subclass of the derived Table fails to compile (dangling self-type
    reference to the unrepresentable nested UuidVersion enum); (2) upcasting an Op<Boolean> result to
    ComparisonOp fails to compile (dangling symbolic reference to Op.OpBoolean's own type parameter)"
  - "90-EVIDENCE-exposed-core.md: measured call shapes, verbatim derivation report, call-site gate,
    9-row smoke table, both gaps' mechanism hypotheses, the template-shaped evidence row, and the
    delegated-property DSL scope note"
affects: [90-06-closing, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Flat real-library consumer-proof class following the AtomicfuRealLibraryConsumerProofTest/
      SerializationCoreRealLibraryConsumerProofTest shape: exact-filename headline-jar selection, a
      derive(tmp) helper printing the full report before any assertion, per-method @TempDir"
    - "Gap-pinning as a dedicated @Test method per blocked probe: assertFalse(result.success) plus
      assertTrue(result.output.contains(<exact measured fragment>)), with a KDoc 'when this tripwire
      fails, the gap is fixed: restore <exact value assertion>' note -- no engine change, no @Disabled"

key-files:
  created:
    - .planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-exposed-core.md
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt

key-decisions:
  - "Measured, not guessed, the real derived facade name for Kotlin top-level functions: OpBuilderKt's real
    JVM host class name is NOT what the derived Scala-facing declaration is called -- the derivation report
    confirms the derived facade is org/jetbrains/exposed/v1/core/OpBuilder$package$, matching the plan's own
    prediction, used in both the Task 1 gate's forbidden-declaration list and the evidence file."
  - "Root-caused the Table-subclassing compile failure before pinning it narrowly: three throwaway probes
    (bare empty-bodied object, class-based subclass, column-accessing object), each reverted from the final
    file, confirmed the gap is universal to ANY Scala subclass of the derived Table, not specific to the
    originally-planned tableName call site -- so all 3 of that probe's planned assertions are pinned, not
    just 1."
  - "Re-confirmed both pinned gaps' exact failure text with an ISOLATED --tests re-run per probe (one method
    per Gradle invocation), not just within the combined multi-method run, after observing that error
    messages for the same root cause can differ depending on which other test methods ran earlier in the
    same JVM -- the isolated re-run is what the evidence file and the tripwire assertions both cite."
  - "exposed-core's own default-argument-forwarder scaling-rule assertion (the defaultArgs category) could
    not be measured at all: the Table subclass that would exercise Kettle's default-argument forwarders
    for integer/varchar never compiles, for reasons unrelated to default-argument omission itself. Recorded
    in evidence as an explicit consequence of gap #1, not a separate finding."

patterns-established: []

requirements-completed: [COMMUNITY-06]

# Metrics
duration: ~90min
completed: 2026-10-19
---

# Phase 90 Plan 02: exposed-core Real-Library Consumer Proof Summary

**Real exposed-core-1.6.0.jar derives cleanly through the production pipeline, but two previously-undisclosed
derivation defects block Scala from subclassing the real `Table` or upcasting to `ComparisonOp` at all --
only the `QueryBuilder` receiver-lambda DSL call genuinely passes; verdict PARTIAL (1/9 assertions), both
gaps pinned as tripwires per the milestone's scope override.**

## Performance

- **Duration:** ~90 min
- **Completed:** 2026-10-19
- **Tasks:** 2/2 completed
- **Files modified:** 1 (`ExposedCoreRealLibraryConsumerProofTest.kt`); 1 created
  (`90-EVIDENCE-exposed-core.md`)

## Accomplishments

- Derived the real, unmodified `exposed-core-1.6.0.jar` exactly once through the production
  `DerivedJarAssembler` (headline jar only; every sibling classpath-only) and gated 16 call sites Task 2's
  probes would need (`Table`, `Column`, `VarCharColumnType`, the real top-level `eq`/`plus` facade,
  `ComparisonOp`, `QueryParameter`, `QueryBuilder`) against the printed skip/refuse report by each entry's
  own declaration name -- all 16 confirmed absent from both `skipped` and `mapperUnsupported`.
- Wrote four Scala consumer probes (Table/columns with default arguments omitted, the real top-level `eq`,
  the real `+` operator, the `QueryBuilder` receiver-lambda DSL) and measured every one of them with a real
  `scalac -Werror` compile and real JVM execution against the derived jar.
- Found and root-caused TWO real, previously-undisclosed Kettle engine gaps while measuring: (1) declaring
  ANY Scala subclass of the real derived `Table` -- `object` or `class`, with or without member access --
  fails to compile with `Cannot resolve reference to type ... UuidVersion` (the Scala 3 compiler's own
  self-type completion for `Table`, forced by subclassing it at all, dangles on `Table.kt`'s own nested,
  not-representable `UuidVersion` enum); (2) upcasting a real `Op<Boolean>` result to `ComparisonOp` fails
  with a distinct `Bad symbolic reference ... OpBoolean/T` error sourced from `ComparisonOp.tasty` itself.
  Both are stable, isolated-re-run-confirmed, genuine derivation defects, not test-authoring mistakes.
- Per the milestone's explicit, user-confirmed scope override (binding for Phases 90-92, restated verbatim
  in this plan's own objective), neither gap was fixed. Each is pinned as a named tripwire assertion
  (`assertFalse(result.success)` + the exact measured error fragment), with a KDoc note stating the exact
  value assertion to restore when the gap is fixed.
- Only the `QueryBuilder` receiver-lambda probe -- the one probe that needs no `Table` subclass at all --
  genuinely compiles and executes, returning the expected `"users.id"` on a real JVM.
- Recorded the full per-plan-template evidence (`measured call shapes`, verbatim `derivation report`,
  `call-site gate`, 9-row `smoke results` table, `gaps found` with taxonomy/mechanism per gap, the §10
  `evidence row`, and the delegated-property DSL scope note) in `90-EVIDENCE-exposed-core.md`, ending with
  `EXPOSED-CORE-VERDICT: PARTIAL`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create the flat exposed-core proof class, derive the real jar, and gate the smoke call sites
   against the report** - `12c42fbe` (test)
2. **Task 2: Value-asserted Scala smoke tests for Table/columns, eq, the + operator, and the QueryBuilder
   receiver lambda; record the verdict** - `2451dc8a` (test)

**Plan metadata:** this SUMMARY's own commit (docs: complete plan) -- to follow, per this worktree's
parallel-isolation instructions, which defer all shared STATE.md/ROADMAP.md bookkeeping to the coordinator.

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` -
  flat real-library consumer-proof class: one gate test (Task 1) plus four smoke-test methods (Task 2),
  three of which are pinned-gap tripwires and one of which (the `QueryBuilder` receiver lambda) is a real,
  passing value assertion.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-exposed-core.md` - measured
  `javap` call shapes, the verbatim derivation report, the call-site gate table, the 9-row smoke-results
  table, both gaps' mechanism hypotheses, the §10 evidence row, the delegated-property DSL scope note, and
  the final `EXPOSED-CORE-VERDICT: PARTIAL` line.

## Decisions Made

- Used the measured derived facade name (`OpBuilder$package$`, confirmed from the actual derivation report)
  rather than the real JVM host class name (`OpBuilderKt`) for the Task 1 gate's forbidden-declaration list
  and the evidence file, per the plan's own instruction to measure rather than guess.
- Isolated the Table-subclassing compile failure's true scope with three throwaway root-cause probes (bare
  object, class-based subclass, column-accessing object) before pinning -- all three reverted from the
  final file once the universal nature of the gap was confirmed, per `kettle-test-authoring`'s "root-cause
  probes are reverted before the real fix" discipline (here, before the real *pin*, since no fix is in
  scope for this milestone).
- Re-measured both gaps' exact error text with an isolated `--tests` re-run per probe (not merely within
  the combined run), after observing the reported error differs depending on which other test methods in
  the same class ran earlier in the same JVM process for the identical root cause -- the isolated,
  order-independent text is what both the evidence file and the tripwire assertions cite.
- Consolidated the originally-planned 3-assertion Table probe and a separately-drafted single-assertion
  `tableName`-only pinned test into one pinned-gap test, since root-causing showed the whole probe (not
  just the `tableName` call site) is blocked by the identical mechanism.

## Deviations from Plan

### Auto-fixed Issues (test-code-only; no engine change, per the milestone's scope override)

**1. [Exception under the milestone's Rule-1/Rule-3 scope override] Two real Kettle engine gaps found while
value-asserting the Scala probes -- disclosed and pinned, not fixed**
- **Found during:** Task 2
- **Issue:** (a) Any Scala subclass of the real derived `org.jetbrains.exposed.v1.core.Table` fails to
  compile (`Cannot resolve reference to type ... UuidVersion`); (b) upcasting to `ComparisonOp` fails to
  compile (`Bad symbolic reference ... OpBoolean/T ... ComparisonOp.tasty`).
- **Action taken:** Per the milestone's explicit scope override (quoted verbatim in this plan's objective
  and restated in the executor prompt), neither gap was fixed inline. Both are pinned as named tripwire
  `@Test` methods asserting the exact measured compile failure, with a KDoc note naming the exact value
  assertion to restore once fixed. Recorded in `90-EVIDENCE-exposed-core.md`'s `## Gaps found` section with
  taxonomy category, mechanism hypothesis, and verbatim compiler output for a future dedicated fix
  milestone; plan 90-06 owns writing the corresponding `docs/FEATURE_PARITY.md` row.
- **Files modified:** `ExposedCoreRealLibraryConsumerProofTest.kt`, `90-EVIDENCE-exposed-core.md`
- **Verification:** Both tripwires pass (reproducing the pinned failure) on an isolated `--tests` re-run per
  probe; the whole test class is green (`BUILD SUCCESSFUL`, 5 tests, 0 failures, 0 errors).
- **Committed in:** `2451dc8a` (Task 2 commit)

---

**Total deviations:** 1 disclosed-not-fixed finding (2 related sub-gaps), governed entirely by the
milestone's own scope override -- no Rule 1/2/3 auto-fix of any production/engine code occurred, and none
was permitted to.
**Impact on plan:** Forces the plan's own verdict to PARTIAL rather than FULL PASS, exactly as the
gap-pinning policy requires. No scope creep: zero changes under `*/src/main/*`, `*.gradle.kts`, or `docs/`.

## Issues Encountered

- The same root-cause compile error text differed depending on which other `@Test` methods in the class had
  already run in the same JVM process (observed: `EqProbe`'s own isolated failure is a distinct
  `ComparisonOp`/`OpBoolean` bad-symbolic-reference error, not the `UuidVersion` error the other two
  `Table`-subclassing probes show, even though all three declare the identical `object Users extends
  Table("users")`). Resolved by re-measuring every pinned gap's exact text with a one-method-per-Gradle-
  invocation isolated re-run, and citing only that isolated text in both the tripwire assertions and the
  evidence file.
- `grep -cF 'assertEquals('` on the final test file is 4, not literally ≥9, because three of those matches
  are inside KDoc "restore this assertion when fixed" example text, not live code -- the literal
  `assertEquals` count is 1 (the one genuinely passing probe) plus 8 pinned-gap assertions (3+3+2 across the
  three pinned tests), totaling the plan's own required 9 planned assertions. This is recorded here because
  a bare textual grep for `assertEquals(` cannot distinguish KDoc from code; the evidence file's 9-row smoke
  table is the authoritative accounting.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `90-EVIDENCE-exposed-core.md` is ready for plan 90-06 to fold into `docs/FEATURE_PARITY.md`'s Known-gaps
  table: two new rows are needed (Table-subclassing self-type completion; ComparisonOp/OpBoolean bad
  symbolic reference), both taxonomy category 2, both exposed-core-specific but potentially affecting any
  other swept library whose own class hierarchy nests an unrepresentable enum or references a nested marker
  interface's own type parameter the same way -- worth a quick grep-based check in Phases 91/92 if either
  pattern recurs.
- No blockers for this plan's own scope. `ExposedCoreRealLibraryConsumerProofTest.kt` is fully isolated from
  90-01's `reflectiveTargetFixture` work (confirmed: zero reference to it anywhere in this file) and from
  any shared `kettle-testkit/build.gradle.kts` edit (this plan touched none).
- This worktree's coordinator owns merging this plan's two commits back into the main integration branch
  and applying all shared `STATE.md`/`ROADMAP.md`/`REQUIREMENTS.md` bookkeeping centrally, per the
  parallel-isolation and critical-tooling-override instructions this plan's executor was given.

---
*Phase: 90-sweep-wave-1-json-reflective-construction*
*Completed: 2026-10-19*

## Self-Check: PASSED

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt` exists
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-exposed-core.md` exists
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-02-SUMMARY.md` exists
- Commit `12c42fbe` found in `git log --oneline --all`
- Commit `2451dc8a` found in `git log --oneline --all`
