---
phase: 21-data-enum-sealed-derived-jar-assembly
plan: 05
subsystem: testing
tags: [negative-controls, sealed-refusal, substitution, kettle-consumer, kettle-testkit, both-legs]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-03's real kettle-consumer DerivedJarAssembler.assemble(plainJar, classpath, workRoot,
      outJar) -- both negative controls in this plan drive it directly"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-04's rung-3 proof (the positive/happy-path evidence this plan's negative controls
      contrast against) and its derived(tmp) helper shape, reused verbatim for Control B/C/D"
  - phase: 19-consumer-side-feasibility-spike
    provides: "19-SPIKE-VERDICT.md section 1's MEASURED 'original jar first on the classpath' control --
      this plan re-confirms it with the REAL production assembler, not the Phase 19 throwaway helper"
provides:
  - "SealedRefusalTest -- CPARITY-03 / criterion 3's cross-class refuse-to-seal negative control: a
    genuinely MISSING sealed-subclass .class entry is skipped with a located front-end diagnostic (a
    MEASURED double-report, not the plan's assumed single one), the mapper refuses
    SEALED_HIERARCHY_NOT_EMITTABLE naming the hierarchy level that lost a child, no dangling @Child is
    emitted, the refusal does NOT cascade up the two-level hierarchy, and the real production assembler
    surfaces the refusal via mapperUnsupported without aborting the whole assembly"
  - "DerivedJarSubstitutionTest -- criterion 4's substitution proof with the real assembler, both legs:
    the original jar alone fails, the derived jar alone succeeds, original-first fails identically, and
    derived-first succeeds AND executes even with the original transitively present"
affects: [22]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A negative control whose plan-time behavioral assumption turns out wrong on first measurement is
      corrected in the test itself (not papered over, not escalated) when the actual measured behavior
      still satisfies the plan's higher-level truths -- e.g. this plan's Task 1 assumed a hard-throwing
      assembler and a single front-end diagnostic; both were measured to differ (a non-throwing,
      mapperUnsupported-surfacing assembler per 21-03's own deliberate design, and a double-reported
      diagnostic from two independent resolution attempts at the same missing classifier), and both are
      recorded verbatim in the test and this SUMMARY rather than adjusted for."
    - "A plain Kotlin data class's copy() is visible to a Scala 3 consumer via ordinary Java interop even
      WITHOUT a derived jar, but with erased, non-named parameters (x$0, x$1) -- so a consumer using
      copy(amount = 5) fails not because copy is invisible, but because the named-argument binding fails.
      This is the measured failure shape Control A/C's compiler text actually shows, sharper than 'no
      apply/copy surface at all'."

key-files:
  created:
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarSubstitutionTest.kt

key-decisions:
  - "Task 1's front-end diagnostic assertion was corrected from the plan's assumed 'exactly one' to the
    MEASURED 'exactly two' diagnostics naming Square, both for the same root cause: toKSealedSubclass's
    own explicit skip ('unresolved sealed subclass on the classpath') plus an independent re-resolution of
    the same missing classifier when building its KTypeRef via MetadataTypeMapper.classifierRef
    ('unresolved classifier on the classpath'). Recorded as a measured finding, not fixed -- it is a
    diagnostic-verbosity redundancy, not a dangling-@Child bug, and fixing it would touch
    kettle-metadata-frontend/src/main outside this plan's zero-production-code boundary."
  - "Task 1's assembler-behavior assertion was corrected from the plan's assumed assertThrows(...) (the
    Phase 19/20 throwaway helper's hard check(mapped.unsupported.isEmpty())) to the MEASURED
    non-throwing behavior: 21-03 deliberately removed that hard check from the real production
    DerivedJarAssembler (its own key-decision, 'a production caller ... must surface, never abort on, a
    non-fatal mapper refusal'). The test now asserts assemble() succeeds and surfaces the refusal via
    DerivedJar.mapperUnsupported -- consistent with the plan's own higher-level truth ('non-fatal to the
    rest of the module') even though it contradicts the plan's task-level assertThrows expectation."
  - "MEASURED (not assumed): the sealed-refusal does NOT cascade from Polygon (level 2, the level that
    directly lost its child Square) up to Shape (level 1) -- Shape stays sealed. Recorded verbatim rather
    than assumed in either direction, per the plan's own explicit instruction."
  - "DerivedJarSubstitutionTest reuses Money (the same fixture class 21-04 already proved apply/unapply/
    copy on) rather than introducing a new fixture construct -- the substitution proof only needs ANY
    construct with a native Scala 3 surface absent from the plain jar, and reusing Money keeps this plan's
    footprint to zero new fixture data."

requirements-completed: []

# Metrics
duration: ~25min
completed: 2026-09-05
---

# Phase 21 Plan 05: Sealed Refusal + Derived-Jar Substitution Negative Controls Summary

**Two negative-control test classes prove criterion 3's refuse-to-seal clause (a genuinely missing sealed-subclass `.class` entry degrades to an unsealed parent with a located diagnostic, never a dangling `@Child`, and never cascades) and criterion 4's substitution clause (the derived jar wins only by classpath substitution, never prepending) against the REAL `kettle-consumer` production assembler, with zero new production code and two measured findings that corrected the plan's own task-level assumptions.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 2/2 complete
- **Files modified:** 2 (both new test classes)

## Accomplishments

- **`SealedRefusalTest`** (`kettle-consumer/src/test`, 5 tests) builds a byte-for-byte COPY of the
  `dataEnumSealedFixture` jar with exactly `kettle/dataenum/Square.class` omitted (the original fixture jar
  is never touched), and proves the whole shipped composition end to end:
  - Front end: the missing entry is skipped with a located diagnostic, and every other class (`Money`,
    `Palette`, `Suit`, `Shape`, `Circle`, `Polygon`, `Triangle`) still extracts -- skip-with-warning, never
    abort.
  - Mapper: exactly one `SEALED_HIERARCHY_NOT_EMITTABLE` refusal, naming `Polygon` (the level that directly
    lost a child).
  - No dangling `@Child`: `Polygon`'s emitted `Scala3ClassDef` has `isSealed == false` and zero annotations;
    no mapped unit references `Square`.
  - **Measured, not assumed, cascade direction**: `Shape` (level 1) stays sealed even though `Polygon`
    (level 2, its direct child) is demoted to unsealed -- the refusal does NOT cascade upward.
  - The real production `DerivedJarAssembler.assemble()` on this input: does NOT throw (measured
    correction from the plan's assumption, see Deviations) -- it succeeds and surfaces the refusal via
    `mapperUnsupported`.
- **`DerivedJarSubstitutionTest`** (`kettle-testkit/src/test`, 4 tests) re-confirms
  `19-SPIKE-VERDICT.md`'s original-jar-first control with the REAL `kettle-consumer` assembler, both Scala
  3 matrix legs, strictly sequential:
  - Control A (the flip): the original plain fixture jar alone FAILS `-Werror` compilation.
  - Control B (substitution): the derived jar alone compiles and EXECUTES to `5`.
  - Control C (order matters): `[original, derived]` with original FIRST fails identically to Control A.
  - Control D (derived-first coexistence): `[derived, original]` compiles AND real JVM execution (explicit
    classpath order `[outDir, derivedJar, originalJar, kotlinStdlibJar]`) returns `5`.
- Both matrix legs strictly sequential, confirmed by on-disk test-report XML timestamps: 3.3.8 at
  `12:00:31.995Z`, 3.8.4 at `12:01:04.701Z` (no `BUSY` daemon before starting).
- Zero production code changed anywhere (`git status --porcelain` on `kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer` `src/main` all empty).
- Full regression suite green: `./gradlew :kettle-consumer:test --rerun` and
  `:kettle-testkit:test --tests "*DataEnumSealedProofTest*" --rerun -PscalaTestVersion=3.3.8` both green,
  no regression from either new control.

## Task Commits

Each task was committed atomically:

1. **Task 1: SealedRefusalTest -- a missing subclass refuses to seal** - `7aed765` (test)
2. **Task 2: DerivedJarSubstitutionTest -- the derived jar wins by substitution, both legs** - `c381465` (test)

**Plan metadata:** commit for this SUMMARY/STATE/ROADMAP update follows separately.

## Files Created/Modified

- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt` - new, 5 tests, the
  cross-class sealed-refusal negative control.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarSubstitutionTest.kt` - new, 4
  tests, the substitution-vs-prepending negative control, both matrix legs.

## Measured Evidence (recorded verbatim per this plan's own output spec)

### `UnsupportedFeature.render()` for the missing-Square control (verbatim)

```
sealed class kettle.dataenum.Polygon: its subclass kettle.dataenum.Square cannot itself be mapped to Scala 3 (no public top-level declaration named kettle.dataenum.Square was found in this module); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at Shape.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
```

### Cascade direction (measured)

`Shape.isSealed = true` after mapping the mutilated jar -- the refusal does **NOT** cascade from `Polygon`
(level 2, the level that directly lost its child `Square`) up to `Shape` (level 1). `Shape`'s own
`sealedChildMappingFailureReason` check for its child `Polygon` looks `Polygon` up successfully (only
`Polygon`'s own child is missing, `Polygon` itself fully extracted, public, with fully representable
supertypes/ctor params) and finds no reason to refuse -- the check is about whether the CHILD maps cleanly,
not whether the child's own sealed status held.

### Both legs' verbatim compiler error text, Controls A and C (identical wording both legs, this run)

**Scala 3.3.8** (both Control A and Control C):
```
-- Error: .../MoneySubstitutionConsumer.scala:4:47
4 |  def run(): Int = Money(3, "EUR").copy(amount = 5).amount
  |                                        ^^^^^^^^^^
  |method copy in class Money: (x$0: Int, x$1: String): kettle.dataenum.Money does not have a parameter amount
1 error found
```

**Scala 3.8.4** (both Control A and Control C, byte-identical wording to 3.3.8 this run):
```
-- Error: .../MoneySubstitutionConsumer.scala:4:47
4 |  def run(): Int = Money(3, "EUR").copy(amount = 5).amount
  |                                        ^^^^^^^^^^
  |method copy in class Money: (x$0: Int, x$1: String): kettle.dataenum.Money does not have a parameter amount
1 error found
```

Unlike `19-SPIKE-VERDICT.md`'s previously measured per-leg severity divergences for other diagnostics, this
particular failure mode (a plain Kotlin `copy()`'s erased, non-named Java parameters rejecting a Scala
named-argument call) reads identically on both legs.

### Front-end diagnostic double-report (measured, Task 1)

The plan assumed exactly ONE diagnostic naming the missing `Square`; the measured reality is TWO, both
non-fatal, both from the same root cause:

```
MetadataDiagnostic(subject=kettle/dataenum/Square, reason=unresolved sealed subclass on the classpath, location=Shape.kt)
MetadataDiagnostic(subject=kettle/dataenum/Square, reason=unresolved classifier on the classpath, location=Shape.kt)
```

The first comes from `MetadataClassExtractor.toKSealedSubclass`'s own explicit
`diagnostics.skip(className, "unresolved sealed subclass on the classpath", location)`. The second comes
from that same call's immediately-following `types.toKTypeRef(...)`, which independently re-resolves the
identical missing classifier through `MetadataTypeMapper.classifierRef` and reports its own generic
"unresolved classifier on the classpath". Not a bug (no dangling `@Child` results either way, confirmed by
this plan's own third test) -- a diagnostic-verbosity redundancy, out of scope to fix here (would touch
`kettle-metadata-frontend/src/main`, outside this plan's zero-production-code boundary).

## Decisions Made

See `key-decisions` in frontmatter. In short: two of this plan's own task-level assumptions were measured
to be wrong and corrected in the test rather than papered over -- the front end double-reports the missing
subclass (not once), and the real production assembler does not throw on this input (21-03 deliberately
removed that hard check). Both corrections are consistent with the plan's own higher-level truths (skip
with warning, never abort; non-fatal to the rest of the module) even though they contradict the plan's
literal task-body text. The cascade direction (`Shape` stays sealed, `Polygon` does not) is recorded as a
measured fact per the plan's own explicit "do not assume a direction" instruction.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - stale test assumption] Front-end diagnostic count corrected from assumed 1 to measured 2**
- **Found during:** Task 1, first test run.
- **Issue:** The plan's own behavior text asserted "diagnostics contains exactly ONE entry naming ...
  Square". The measured, real front-end behavior produces TWO diagnostics for the same missing entry (see
  Measured Evidence above) -- a double-resolution redundancy already present in the shipped, unchanged
  `MetadataClassExtractor`/`MetadataTypeMapperImpl` composition, not introduced by this plan.
- **Fix:** Updated the test assertion to match the measured count (2) and both distinct reason strings,
  with a KDoc comment explaining the root cause. No production code touched.
- **Files modified:** `kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt` only.
- **Verification:** Test passes; `git status --porcelain` on all `src/main` trees confirmed empty.
- **Committed in:** `7aed765` (Task 1 commit).

**2. [Rule 1 - stale test assumption] Assembler behavior corrected from assumed assertThrows to measured non-throwing surfacing**
- **Found during:** Task 1, first test run (before the fix, the test as originally written referenced
  behavior that no longer exists in the promoted production code).
- **Issue:** The plan's read_first/behavior text assumed the promoted `DerivedJarAssembler` still carries
  the Phase 19/20 throwaway helper's hard `check(mapped.unsupported.isEmpty())` and would throw loudly on
  this input. `21-03-SUMMARY.md`'s own key-decision (read as part of this plan's mandatory context) already
  documents that this hard check was DELIBERATELY REMOVED from the real production assembler, replaced with
  the `DerivedJar.mapperUnsupported` surfacing channel -- a decision this plan's own truths ("non-fatal to
  the rest of the module") already anticipate and require.
- **Fix:** Rewrote the test to assert the actual, correct production behavior: `assemble()` succeeds
  (never throws) and surfaces the `SEALED_HIERARCHY_NOT_EMITTABLE` refusal via `mapperUnsupported`. This is
  NOT a dangling-`@Child` leak (the sibling test in the same file already proves `Polygon` emits unsealed),
  so per the plan's own escalation rule, this is recorded as a measured finding, not escalated as blocking.
- **Files modified:** `kettle-consumer/src/test/kotlin/dev/kettle/consumer/SealedRefusalTest.kt` only.
- **Verification:** Test passes; the real assembler's own `git status --porcelain` on `src/main` confirmed
  empty (zero production code changed).
- **Committed in:** `7aed765` (Task 1 commit).

---

**Total deviations:** 2, both Rule 1 (stale plan-text assumptions corrected against measured, real shipped
behavior; neither required any production code change).
**Impact on plan:** No scope creep. Both corrections are confined to the new test file itself, keep this
plan's "zero production code" boundary intact, and are consistent with the plan's own stated higher-level
truths even though they diverge from its literal task-body wording.

## Issues Encountered

None beyond the two deviations above, both resolved within Task 1's own first test run, before its commit.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Criterion 3's refuse-to-seal clause and criterion 4's substitution clause both now have concrete,
  falsifiable negative-control evidence against the REAL `kettle-consumer` production assembler -- ready
  for this phase's closing plan (21-06) to assemble the full gate evidence and tick CPARITY-03/DJAR-01/
  DJAR-02/DJAR-03 (this plan itself ticks nothing, `requirements: []`).
- The front-end's double-diagnostic redundancy for a missing sealed subclass (Measured Evidence above) is
  a minor, non-blocking, named finding available for a future cleanup pass -- not a Phase 21 blocker, not
  a dangling-`@Child` risk, and out of scope for the "zero production code" boundary this plan operated
  under.
- No blockers identified. `git status --porcelain` confirmed clean on all `src/main` trees;
  `.planning/REQUIREMENTS.md` untouched.

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Completed: 2026-09-05*

## Self-Check: PASSED

Both created test files found on disk; both task commits (`7aed765`, `c381465`) found in git history.
