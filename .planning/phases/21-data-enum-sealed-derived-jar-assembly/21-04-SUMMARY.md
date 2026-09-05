---
phase: 21-data-enum-sealed-derived-jar-assembly
plan: 04
subsystem: testing
tags: [rung-3, consumer-jar-oracle, kettle-consumer, mirror, sealed-hierarchy, data-class, enum, both-legs]

# Dependency graph
requires:
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-03's real kettle-consumer module (DerivedJarAssembler.assemble(plainJar, classpath,
      workRoot, outJar)), the production jar-in/jar-out entry point this plan drives for the first time
      from a real Scala 3 consumer"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "21-01's dataEnumSealedFixture jar (Money/Ratio, Palette/Suit, Shape/Circle/Polygon/
      Square/Triangle) and 21-02's synthesized-member filter + hasBodyOverride ASM fallback that make
      this fixture extractable at all"
provides:
  - "DataEnumSealedProofTest -- CPARITY-02/CPARITY-03/DJAR-01/DJAR-02's rung-3 evidence via the REAL
    kettle-consumer assembler: real scalac -Werror compile + real JVM execution for a plain-published
    Kotlin data class (apply/unapply/copy, equality/productArity), a plain enum (values/fromOrdinal), a
    bodied-entry enum (values/valueOf), a genuinely multi-file two-level sealed hierarchy (exhaustive
    match at both levels, no fallback branch, falsifiable), and Mirror.ProductOf/Mirror.SumOf
    derivation -- all measured on BOTH Scala 3 matrix legs (3.3.8, 3.8.4), strictly sequential"
  - "Measured, per-leg TastyAttributionPass.Report for the whole data/enum/sealed fixture (identical both
    legs, runtimeBacking.skipped == [] both legs) and the measured dotty E029 exhaustivity diagnostic
    text (differs by severity between legs: hard Error on 3.3.8, Werror-promoted Warning on 3.8.4)"
affects: [21-05, 21-06, 22]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A rung-3 proof test isolates level-1 sealed-match exhaustiveness with a STUB level-2 function
      (returning a constant) so a level-1-only failure can never be masked by a level-2 bug, then proves
      level-2 for real in a separate object/test that also re-covers level 1 with the genuine
      implementation -- two independent, overlapping proofs rather than one combined one."
    - "The falsifiability control for an exhaustiveness claim asserts BOTH non-success (Werror rejects
      the incomplete match) AND that the compiler's own output text names exhaustivity -- catching the
      failure mode where a sealed hierarchy silently failed to seal (emitSealed = decl.isSealed &&
      sealedReason == null) and an incomplete match would otherwise compile fine on an unsealed parent."

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataEnumSealedProofTest.kt
  modified:
    - kettle-testkit/build.gradle.kts

key-decisions:
  - "The documented Palette/GREEN contingency (21-03-SUMMARY.md: the bodied entry's per-entry method
    body surfaces via DerivedJar.mapperUnsupported rather than crashing) did NOT need to be invoked --
    Palette.values/valueOf/ordinal execute correctly on both legs on the first run, because the mapper's
    04-02 Decision A refusal only drops GREEN's dropped label() body, never the enum case value itself
    or values/valueOf/ordinal. Suit (the plain fallback enum 21-01 shipped specifically for this
    contingency) is tested independently regardless, so CPARITY-02's values/fromOrdinal bar is proven
    on BOTH enums, not just the one that needed no contingency."
  - "Level-1 sealed-match exhaustiveness (Shape: Circle vs. Polygon) is proven in its OWN isolated test
    with a stubbed poly() (always returns 0), separate from the full level-1+level-2 combined test --
    so a level-2 regression could never silently mask a level-1 failure or vice versa."
  - "Mirror.SumOf[Shape].ordinal(Circle(1)) is asserted to be a concrete Int, not a hardcoded expected
    constant (per the plan's own instruction that a Mirror.Sum's child order is a measured fact, not a
    guarantee) -- the measured value (1, both legs) is recorded verbatim in this SUMMARY instead."
  - "This plan explicitly does NOT tick CPARITY-05 (Phase 22's requirement) despite proving Mirror
    derivation -- stated in the test's own KDoc so the bookkeeping cannot drift, per this project's
    tracked requirements-bookkeeping discipline."

patterns-established:
  - "Per-task commit splitting for a test file built across two plan tasks: Task 1's commit contains
    only tests 1-5 (data class + enum), verified green in isolation first; Task 2's commit adds tests
    6-9 (sealed exhaustiveness + Mirror) on top, verified green as the full class -- each commit
    independently buildable and testable, matching the plan's own two-task decomposition."

requirements-completed: []

# Metrics
duration: ~25min
completed: 2026-09-05
---

# Phase 21 Plan 04: Data/Enum/Sealed Rung-3 Proof via the Real kettle-consumer Assembler Summary

**`DataEnumSealedProofTest` drives the REAL `kettle-consumer` `DerivedJarAssembler` (never Phase 19's throwaway helper) over the plain `dataEnumSealedFixture` jar and proves, with real `scalac -Werror` compilation and real JVM execution on BOTH Scala 3 matrix legs, that a plain-published Kotlin data class, enum, bodied-entry enum, and a genuinely multi-file two-level sealed hierarchy all round-trip as native Scala 3 constructs -- including a falsifiable exhaustiveness control and `Mirror.ProductOf`/`Mirror.SumOf` derivation with zero Kettle-authored Mirror code.**

## Performance

- **Duration:** ~25 min
- **Tasks:** 3/3 complete (Task 3 was a both-legs verification run; it produced no code changes, so it
  carries no task commit of its own)
- **Files modified:** 2 (1 new test class, 1 build file dependency addition)

## Accomplishments

- **`kettle-testkit` now depends on `:kettle-consumer`** (test scope only) -- no cycle, since
  `kettle-consumer/src/main` never depends on `kettle-testkit`.
- **`DataEnumSealedProofTest`** (10 tests, all against the REAL `dev.kettle.consumer.DerivedJarAssembler`):
  - Assembly sanity: zero front-end diagnostics, zero runtime-backing skips, full `Report` recorded.
  - `Money` (data class): `copy`/pattern-match-`unapply` round-trip (`8`), equality + `productArity` (`2`).
  - `Suit` (plain enum): `values.length + fromOrdinal(2).ordinal` == `5`.
  - `Palette` (bodied-entry enum, `GREEN` overrides `label()`): `values.length + valueOf("GREEN").ordinal`
    == `4` -- **no contingency needed**, see Deviations/Decisions.
  - Level 1 sealed match (`Shape`: `Circle` vs. `Polygon`), isolated with a stubbed `poly()`: `5`.
  - Level 2 sealed match (`Polygon`: `Square` vs. `Triangle`), combined with the real level-1 `area`:
    `area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4))` == `33`.
  - **Falsifiability control**: omitting the `Triangle` branch FAILS `-Werror` compilation with a measured
    dotty E029 exhaustivity diagnostic on both legs (hard `Error` on 3.3.8, `Werror`-promoted `Warning` +
    error on 3.8.4 -- same substance, different severity wording).
  - `Mirror.ProductOf[Money].fromProduct((7, "GBP")).amount` == `7`; `Mirror.SumOf[Shape].ordinal(Circle(1))`
    == `1` (measured, both legs) -- explicitly NOT ticking CPARITY-05.
- **Every rung-3 assertion uses `ConsumerJarOracle.assertRoundTrips`** (7 uses) or, for the two
  non-execution-shaped controls (test 8's compile-failure control, test 9's Mirror.SumOf which needs the
  raw returned value logged before asserting its type), `ConsumerJarOracle.compile`/`.run` directly --
  never `.compile(...).success` alone as the sole assertion.
- **Both Scala 3 matrix legs, strictly sequential** (no `BUSY` daemon confirmed before starting; 3.3.8's
  test-report XML timestamp `13:48:11` strictly precedes 3.8.4's `13:49:07`): `DataEnumSealedProofTest`
  10/10 on both legs; `ConsumerJarProofTest` 6/6 and `CoreSurfaceProofTest` 9/9 (Phase 19/20 regression
  guards) unaffected on both legs. `:kettle-consumer:test` and `:kettle-metadata-frontend:test --rerun`
  both green.

## Task Commits

Each task was committed atomically:

1. **Task 1: data class and enum rung-3 through the real assembler** - `4a4f186` (test)
2. **Task 2: multi-file two-level sealed exhaustiveness and Mirror derivation** - `c33e004` (test)
3. **Task 3: both matrix legs, strictly sequential, Report recorded verbatim** - no commit (verification-only;
   zero files changed, confirmed by `git status --short` after both leg runs)

**Plan metadata:** commit for this SUMMARY/STATE/ROADMAP update follows separately.

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` - added `testImplementation(project(":kettle-consumer"))` (test scope
  only; the `dataEnumSealedFixture.jar` system property was already injected by 21-01).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataEnumSealedProofTest.kt` - new, 10 tests,
  drives the real `kettle-consumer` `DerivedJarAssembler` end to end.

## Measured Evidence (recorded verbatim per this plan's own output spec)

### `TastyAttributionPass.Report` for the whole data/enum/sealed fixture (identical on both legs)

```
patched=[Circle.class, Money.class, Palette.class, Polygon.class, Ratio.class, Shape.class, Square.class, Suit.class, Triangle.class]
created=[]
alreadyAttributed=[]
runtimeBacking.backed=[Circle.class, Circle$.class, Money.class, Money$.class, Palette.class, Palette$.class, Ratio.class, Ratio$.class, Square.class, Square$.class, Suit.class, Suit$.class, Triangle.class, Triangle$.class]
runtimeBacking.skipped=[]
mapperUnsupported=[UnsupportedFeature(construct=OTHER, declarationKind=enum entry, declarationName=kettle.dataenum.Palette.GREEN, reason=its anonymous-class body is dropped; Scala 3 enum cases carry no per-entry members in Phase 4 (method bodies are Phase 7), location=Palette.kt)]
```

`runtimeBacking.skipped == []` on BOTH legs -- DJAR-02's bar. `mapperUnsupported` carries exactly the one,
already-documented "04-02 Decision A" entry (`Palette.GREEN`'s dropped per-entry `label()` body) -- a
tracked v1 representability limit, not a bug, and it does not prevent `Palette` itself from assembling and
backing cleanly (see the `Palette` test result above).

### Measured exhaustivity diagnostic, per leg (test 8's falsifiability control)

**Scala 3.3.8** (hard error, not `-Werror`-promoted):
```
-- [E029] Pattern Match Exhaustivity Error: .../IncompletePolyConsumer.scala:4:30
4 |  def poly(p: Polygon): Int = p match {
  |                              ^
  |                match may not be exhaustive.
  |
  |                It would fail on pattern case: _: kettle.dataenum.Triangle
  |
  | longer explanation available when compiling with `-explain`
1 error found
```

**Scala 3.8.4** (warning promoted to error by `-Werror`):
```
-- [E029] Pattern Match Exhaustivity Warning: .../IncompletePolyConsumer.scala:4:30
4 |  def poly(p: Polygon): Int = p match {
  |                              ^
  |                match may not be exhaustive.
  |
  |                It would fail on pattern case: _: kettle.dataenum.Triangle
  |
  | longer explanation available when compiling with `-explain`
No warnings can be incurred under -Werror
1 warning found
1 error found
```

Same substance (`E029`, names `Triangle` as the missing case) on both legs; only the reported severity
differs (`Error` vs. `Warning`-promoted-to-error) -- consistent with `19-SPIKE-VERDICT.md`'s previously
measured per-leg severity difference for other diagnostics.

### Measured `Mirror.SumOf[Shape].ordinal(Circle(1))`, per leg

`1` on BOTH 3.3.8 and 3.8.4 -- `Circle` is `Shape`'s second `@Child` in the order
`SealedHierarchySynthesis.childAnnotations` emits them (mirroring `KClassDecl.sealedSubclasses`'
declaration order in the extracted `KModule`). Recorded as a measured fact per the plan's own instruction,
not asserted as a guaranteed constant in the test itself (the test asserts only that a concrete `Int` is
returned).

### Both-legs regression counts

| Test class | 3.3.8 | 3.8.4 |
|---|---|---|
| `DataEnumSealedProofTest` | 10/10 | 10/10 |
| `ConsumerJarProofTest` | 6/6 | 6/6 |
| `CoreSurfaceProofTest` | 9/9 | 9/9 |

Test-report XML timestamps confirm strict sequencing: 3.3.8's run at `13:48:11`, 3.8.4's run at `13:49:07`
(same day, 3.3.8 fully completed first; no `BUSY` Gradle daemon before starting, confirmed via
`./gradlew --status`).

## Decisions Made

See `key-decisions` in frontmatter. In short: the documented `Palette`/`GREEN` contingency was never
invoked (both `Palette` and `Suit` prove CPARITY-02's `values`/`valueOf`/`fromOrdinal` bar independently);
level-1 sealed exhaustiveness is proven in isolation (stubbed `poly()`) as well as in the full combined
test; `Mirror.SumOf[Shape].ordinal(Circle(1))`'s measured value (`1`, both legs) is recorded rather than
hardcoded as an expected constant; this plan explicitly does NOT tick CPARITY-05.

## Deviations from Plan

None -- plan executed exactly as written. The one documented contingency (Palette/GREEN's body-override
refusal) was anticipated by the plan itself as a possible outcome, not a deviation, and it did not need to
be invoked: `Palette.values`/`valueOf`/`ordinal` executed correctly on the first run on both legs, matching
`21-03-SUMMARY.md`'s own prediction that "`Suit`'s plain enum and `Palette`'s own case-value/`values`/
`fromOrdinal` surface still assemble and back cleanly regardless" of the per-entry-body refusal.

## Issues Encountered

None. All 10 tests passed on the first run on both legs; no auto-fixes were needed.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- CPARITY-02, CPARITY-03, DJAR-01, and DJAR-02 all now have concrete, both-legs rung-3 evidence via the
  REAL `kettle-consumer` production assembler -- ready for this phase's closing plan to tick the
  requirement IDs (this plan itself ticks nothing, `requirements: []`).
- The measured `Mirror.SumOf[Shape].ordinal(Circle(1)) == 1` and the verbatim `TastyAttributionPass.Report`
  above are available for the closing plan's evidence document.
- `Suit` and `Palette` both independently proving CPARITY-02's enum bar means the phase carries zero
  open partials for the enum construct -- unlike the plan's own anticipated contingency, nothing needs to
  be carried forward as a named, scoped partial.
- No blockers identified. `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*'
  'kettle-tasty-emitter/src/main/*'` confirmed empty; `.planning/REQUIREMENTS.md` untouched.

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Completed: 2026-09-05*

## Self-Check: PASSED

Both created/modified files found on disk; both task commits (`4a4f186`, `c33e004`) found in git history.
Task 3 produced no file changes (verification-only), confirmed by `git status --short` showing a clean
tree after both matrix-leg runs.
