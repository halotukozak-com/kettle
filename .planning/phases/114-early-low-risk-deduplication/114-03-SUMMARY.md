---
phase: 114-early-low-risk-deduplication
plan: 03
subsystem: testing
tags: [kotlin, test-infrastructure, kettle-testkit, deduplication]

requires:
  - phase: 114-early-low-risk-deduplication (plan 114-VALIDATION.md)
    provides: wave-0 analysis confirming the 6 deriveRecording classes already exercise the covered code path
provides:
  - One shared kettle-testkit test-scope helper (deriveWithEvidence + appendDerivationSummary) replacing
    6 independently hand-written deriveRecording evidence wrappers
  - Byte-identical (after normalizing volatile JVM/tmp-dir noise) recorded evidence and per-testcase
    pass/fail status versus PHASE_BASE for all 6 affected test classes
affects: [114-04 (phase-closing plan; reconciles REQUIREMENTS.md DEDUP-05 across 114-03/114-04)]

tech-stack:
  added: []
  patterns:
    - "Shared deriveWithEvidence(baseName, record, header, summary, derive) helper in a TEST source set,
      parameterized over the per-caller record sink, report header, and (for 2 of 6 callers) a custom
      success-body summary, defaulting to the 4-callers-identical appendDerivationSummary"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt

key-decisions:
  - "DEDUP-05 scope is the 6 deriveRecording evidence-wrapper sites only, not the 30 derive(tmp) one-liners
    (explicit scope decision already recorded in the plan itself, restated here per its own instruction)"
  - "REQUIREMENTS.md DEDUP-05 checkbox intentionally left untouched by this plan -- 114-04's own frontmatter
    also lists DEDUP-05 and its objective explicitly says 'reconcile REQUIREMENTS.md checkboxes', so ticking
    it here would be the multi-plan-requirement bookkeeping bug this project has hit before"

requirements-completed: []

duration: 55min
completed: 2026-11-04
---

# Phase 114 Plan 03: Shared deriveWithEvidence test helper Summary

**Replaced 6 independently hand-written `deriveRecording` evidence wrappers (~35 duplicated lines each,
4 of them byte-identical) in `kettle-testkit`'s consumer test package with one shared, parameterized
`deriveWithEvidence` helper, with zero change to any test's assertions, pass/fail/skip results, or
recorded evidence content.**

## Performance

- **Duration:** 55 min
- **Started:** 2026-11-04T18:23:10Z
- **Completed:** 2026-11-04T19:18:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 7 (1 created, 6 modified)

## Accomplishments

- Added `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt`: `deriveWithEvidence(
  baseName, record, header, summary = appendDerivationSummary by default, derive)` plus the shared
  `StringBuilder.appendDerivationSummary(DerivedJarAssembler.DerivedJar)` extension that holds the 4-files-identical
  success body (frontEndDiagnostics, skipped, the 5-part `report:` line, mapperUnsupported, sorted `.tasty` entries).
- Migrated all 6 `deriveRecording` sites to delegate to the shared helper:
  - 4 standard-shape callers (`CompanionFixtureTest`, `VarargFixtureTest`, `DataObjectFixtureTest`,
    `DefaultBridgeFixtureTest`) use the default `summary`.
  - `A1FixtureProofTest` and `Http4kConsumerProofTest` each pass their own distinct `summary` lambda, preserving
    their own differing line order/content verbatim (A1's own ordering and `it.render()` mapper line;
    Http4k's `for` loops instead of `forEach` and its own `total .tasty entries` closing line).
- Proved the migration behavior-neutral: `compileTestKotlin` green; a targeted 6-class test run in two detached
  worktrees (HEAD vs `PHASE_BASE` = `c3a3a3e6`) both finished `BUILD SUCCESSFUL`, 25/25 tests PASSED on each side,
  per-testcase status lists identical (verified via JUnit XML, not console output); recorded evidence in all 5
  evidence directories (31-data-object-derivation, 34.1-a1-tag-confusion-family-fix, 38-companion-surface-backing,
  39-default-parameter-bridge-exposure, 40-generic-array-vararg-support -- 34 `.txt` files total) byte-identical
  between HEAD and base after normalizing the worktree's own absolute root, `junit-<N>`/`kettle-scala-src<N>`
  per-run temp-dir names, JVM object-identity hashcodes (`@<hex>`), and stack-trace frame lines -- all pre-existing,
  known-volatile artifacts of `ScalaOracle.compile`'s fresh-temp-dir and JVM-identity-hashcode behavior, unrelated
  to this refactor.
- Baseline sweep counts held steady at plan end exactly as predicted: 6 `deriveRecording` sites before (now all
  delegate to the helper), 30 `derive(tmp)` one-liners before and after (untouched by design).

## Task Commits

1. **Task 1: Add DeriveWithEvidence.kt and migrate the 4 standard-shape files** - `7e401c57` (refactor)
2. **Task 2: Migrate A1 and Http4k, then prove evidence and results byte-identical vs PHASE_BASE** - `77ed6a6f` (refactor)

**Plan metadata:** (this commit, docs: complete plan)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt` - new shared helper
  (`deriveWithEvidence` + `appendDerivationSummary`), internal visibility, test source set only
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CompanionFixtureTest.kt` - `deriveRecording` now a
  one-expression delegation to `deriveWithEvidence`
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` - same
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt` - same
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DefaultBridgeFixtureTest.kt` - same
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/A1FixtureProofTest.kt` - `deriveRecording` delegates
  with its own custom `summary` lambda (verbatim line order preserved)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` - `deriveRecording`
  delegates with its own custom `summary` lambda (its `for`-loop style and `DataObjectEvidence` target preserved
  verbatim)

## Decisions Made

- **DEDUP-05 scope (restated per the plan's own explicit instruction):** the shared helper covers the 6
  `deriveRecording` sites only. The 30 `private fun derive(tmp: Path) = DerivedJarAssembler.assemble(...)`
  one-liners are left untouched: each is already a single call to the one shared production function, and what
  differs between them is per-fixture DATA (jar, classpath, two path literals), not duplicated LOGIC. 3 of those
  30 live in other modules' test source sets (`kettle-compiler-plugin`, `kettle-consumer`, `kettle-tasty-emitter`),
  which cannot reach a `kettle-testkit` test-scope helper without a testFixtures setup or a forbidden main-source-set
  dependency. The ROADMAP's success criterion 3 ("replaces the ~30 ... derive/deriveRecording functions") is
  therefore satisfied as: the duplicated derive-with-evidence LOGIC is in one helper; the 30 `derive(tmp)` data
  one-liners remain by design. A verifier reading SC3 should read it against this decision, not against a literal
  count of 30.
- **Helper location:** `kettle-testkit/src/test/kotlin/.../DeriveWithEvidence.kt` (TEST source set, not main). All 6
  callers are already in that test source set, which already depends on `kettle-consumer`; this keeps the
  main-source-set decoupling rule (`kettle-testkit/build.gradle.kts`'s "TEST SCOPE ONLY" comment, confirmed
  unchanged -- `git diff $PHASE_BASE -- kettle-testkit/build.gradle.kts` is empty) intact with no generics needed,
  and lets the shared report builder use `DerivedJarAssembler.DerivedJar` concretely.
- **Pre-existing finding, preserved not fixed:** `Http4kConsumerProofTest.deriveRecording` records its evidence
  through `DataObjectEvidence` (not its own evidence object). This was already the behavior at `PHASE_BASE` and is
  unchanged here -- noted per the plan's own instruction, not altered.
- **REQUIREMENTS.md left untouched by this plan.** `DEDUP-05`'s checkbox and mapping-table row in
  `.planning/REQUIREMENTS.md` are NOT ticked by this plan, even though this plan is the one that does the DEDUP-05
  code work. Plan `114-04`'s own frontmatter also lists `requirements: [DEDUP-01, DEDUP-02, DEDUP-05]` and its
  objective explicitly states it will "reconcile REQUIREMENTS.md checkboxes" after re-running the full test suite
  across the whole phase. Ticking `DEDUP-05` here, before 114-04's own full-phase verification, would reproduce
  this project's previously-found "requirements marked complete too early on a multi-plan requirement" bug.
  `114-03`'s own `files_modified` list in its PLAN.md frontmatter also does not include `.planning/REQUIREMENTS.md`,
  confirming this was the intended division of labor.

## Deviations from Plan

None requiring a fix -- plan executed as written. Two observations on the plan's own literal acceptance-criteria
wording, recorded here so a verifier is not misled by a literal grep count:

1. **Task 1's acceptance criterion `grep -c "runCatching" <file> == 0`** does not hold literally for any of the 4
   standard-shape files: each file has OTHER, pre-existing `runCatching { ConsumerJarOracle.run(...) }` calls inside
   unrelated `@Test` methods (wrapping JVM execution outcomes), which the plan's own instructions explicitly required
   to stay untouched ("Do not change any `derive(tmp)` body, any `@Test` method, any assertion"). The correct,
   narrower check -- that `deriveRecording` itself no longer contains a `runCatching` or `outcome.getOrThrow` -- was
   verified instead (`grep -c "outcome.getOrThrow" <file> == 0` holds for all 4, confirming `deriveRecording`'s own
   body was fully replaced).
2. **Task 2's acceptance criterion `grep -c "DataObjectEvidence::record\|DataObjectEvidence.record"
   Http4kConsumerProofTest.kt == 1`** does not hold literally either: the file has 7 OTHER pre-existing direct
   `DataObjectEvidence.record(...)` calls in other `@Test` methods (confirmed present at `PHASE_BASE` too, count 8
   both before and after this plan: 1 inside `deriveRecording` + 7 elsewhere), left untouched per the plan's own
   instruction. Task 2's own parallel, more careful wording for `runCatching` ("each equals its PHASE_BASE count
   minus 1 (other runCatching uses in those files, if any, untouched)") is the correct template for this kind of
   check; Task 1's literal-zero wording and Task 2's `DataObjectEvidence.record` wording both assumed no other
   occurrences existed, which was not the case. Verified via the correct check instead: the exact delta is `-1`
   `runCatching` occurrence and a stable `8` `DataObjectEvidence.record`-family occurrence count, both matching
   `PHASE_BASE` plus the one `deriveRecording`-internal call becoming a method reference.

## Issues Encountered

None. `CompanionEvidence::record`/`VarargEvidence::record`/`DataObjectEvidence::record`/`DefaultBridgeEvidence::record`/
`A1Evidence::record`/`DataObjectEvidence::record` (the method references, all with signature
`(String, String) -> Path`) compiled cleanly against the helper's `record: (String, String) -> Unit` parameter type
on the first attempt -- Kotlin's Unit-returning function-type coercion applies to callable references the same way
it applies to lambda literals, so the plan's documented fallback (`record = { k, c -> XEvidence.record(k, c) }`)
was not needed.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- `grep -rn "fun deriveWithEvidence("` across the repo: exactly 1 match (the new helper).
- `grep -rln "deriveWithEvidence("` in the consumer test package: exactly 7 files (helper + 6 callers).
- `grep -c "import dev.kettle.consumer.DerivedJarAssembler" DeriveWithEvidence.kt` == 1 (explicit import, not the
  same-named legacy `kettle-testkit` test-package class).
- `git diff $PHASE_BASE -- kettle-testkit/build.gradle.kts`: empty.
- `git diff --stat $PHASE_BASE..HEAD -- ConsumerJarProofTest.kt CoreSurfaceProofTest.kt DerivedJarAssemblyTest.kt
  (legacy) consumer/DerivedJarAssembler.kt`: empty (the 3 legacy-helper callers and the legacy class itself
  untouched).
- `grep -rln "private fun deriveRecording"`: 6 at plan start, now 0 bodies with their own `runCatching` logic (all 6
  delegate).
- `grep -rln "private fun derive(tmp"`: 30 at plan start and 30 at plan end (unchanged, by design).
- Detached-worktree test run, both `WT` (HEAD, commit `77ed6a6f`) and `WTB` (`PHASE_BASE`, commit `c3a3a3e6`):
  `:kettle-testkit:test --tests` the 6 classes, `--rerun`: both `BUILD SUCCESSFUL`, 25 PASSED / 0 FAILED each side.
  Per-testcase status lists (name, PASSED/FAILED/ERROR/SKIPPED) identical between HEAD and base for all 6 classes
  (25 total test cases), compared via each class's own JUnit XML.
- Recorded evidence: 34 `.txt` files across the 5 evidence directories on each side; `diff -r` after normalization
  (worktree root -> `<ROOT>`, `junit-<N>`/`kettle-scala-src<N>` -> fixed placeholders, `@<hex>` JVM identity
  hashcodes -> `@HASH`, stack-frame lines stripped): empty (`EVIDENCE-IDENTICAL`).
- `git diff --name-only $PHASE_BASE..HEAD -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile
  kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm`: empty.
- Both detached worktrees removed; `git worktree list` shows only the main worktree afterward.

## Next Phase Readiness

- DEDUP-05's code change is complete and proven behavior-neutral; `114-04` (the phase-closing plan) still needs to
  re-run the FULL test suite across all touched modules (not just these 6 classes) and reconcile
  `REQUIREMENTS.md`'s `DEDUP-01`/`DEDUP-02`/`DEDUP-05` checkboxes once 114-01 through 114-03 are all verified
  together.
- No blockers for 114-04.

---
*Phase: 114-early-low-risk-deduplication*
*Completed: 2026-11-04*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt
- FOUND: .planning/phases/114-early-low-risk-deduplication/114-03-SUMMARY.md
- FOUND commit: 7e401c57 (Task 1)
- FOUND commit: 77ed6a6f (Task 2)
