---
phase: 138-fixture-02a-new-compiler-plugin-derive-fixture-infra
plan: 03
status: complete
requirements: [FIXTURE-02a]
tags: [fixtures, compiler-plugin, arrow-core, shared-helper]
key-files:
  created:
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/ctordefault-* (12 folders)
    - kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/arrow-either-* (5 folders)
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ConstructorDefaultAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowEitherAcceptanceTest.kt
completed: 2026-11-10
---

# 138-03 ConstructorDefault and ArrowEither migration

## Result

- `ConstructorDefaultAcceptanceTest` (8 migrated `@Test` methods) became 12 fixture folders, one per Scala
  consumer call site (the plan said 8 folders; four methods compile two consumers each, so call sites, not
  methods, were counted). The class keeps only the TASTY-structure test (no `DefaultConstructorMarker`, no int
  mask), which has no Scala consumer. Unused helpers, constants and imports were removed.
- `ArrowEitherAcceptanceTest` (4 migrated methods) became 5 folders, all `arrowCore=true` with no `.kt` file.
  The class keeps 3 `@Test` methods.
- Folders: `ctordefault-{trailing-omit, full-arity-regression, nontrailing-omit-positional,
  nontrailing-omit-named, data-class-new, new-companion-apply-gap, secondary-ctor-refused, sibling-unaffected,
  two-nonadjacent-nontrailing-omit-named, two-nonadjacent-nontrailing-omit-positional,
  nontrailing-and-trailing-omit, nontrailing-and-trailing-full-arity}` and `arrow-either-{right, left,
  exhaustive-match, variance-widen, variance-narrow}`. Every `expected.check` was derived from the observed run
  output (`PLACEHOLDER` first).

## Commits

- `132b2a86` ConstructorDefault: 12 fixture folders plus reduced Kotlin class (49 files).
- `e2863208` ArrowEither: 5 fixture folders plus reduced Kotlin class (16 files).

Neither Kotlin file was dirty in the main tree; changes were copied from the detached worktree and checked
byte-identical (`diff -r` / `cmp`).

## Newly proven

- Shared-helper convention generalizes: the old shared `fixture()`/`run()` helpers map to one folder per call site.
- `arrowCore=true` reads the cached singleton. Measured from test-results XML: the first arrow folder to run
  took 40.6 s (the one-time derivation); the other four took 0.45 s, 0.74 s, 0.78 s, 1.99 s. Cost does not scale
  per folder.
- `expect=compile-error` with default `-Werror` options (`new-companion-apply-gap`, diagnostic "missing argument
  for parameter y of method apply in object Point") and with blank options (`variance-narrow`).
- `crash` and `runtime-error` remain unproven by any committed fixture.

## Verification (detached worktree, Scala 3.9.0, counts from build/test-results XML)

`:kettle-compiler-plugin:test --continue --rerun`: 671 cases, 525 PASS, 146 FAIL.
Cumulative against the frozen BEFORE baseline (666 = 517 PASS / 149 FAIL): 22 cases removed (6 ActualDeclarationKind,
2 DataClassUnapply, 2 JvmStatic, 8 ConstructorDefault, 4 ArrowEither), 27 added (all PASS: 10 from earlier plans
plus 17 here), 0 outcome changes among the remaining cases.
Arithmetic: 517 - 19 PASS removed + 27 = 525; 149 - 3 FAIL removed = 146. The 3 removed FAILs
(`ArrowEither` exhaustive-match, `ArrowEither` variance, `ConstructorDefault` data-class-new/apply-gap) were
baseline `[E018]` failures from IntelliJ-collapsed embedded Scala; their fixture replacements are real `.scala`
files and PASS. `PluginDeriveFixtureFactoryTest` now reports 27 dynamic cases. `ConstructorDefaultAcceptanceTest`
reports 1 test, `ArrowEitherAcceptanceTest` 3.

## Deviations from Plan

**1. [Count] 12 + 5 folders instead of 8 + 5.** Call-site counting split the multi-consumer methods
(nontrailing positional/named, data-class new vs. apply gap, two-nonadjacent named/positional, tail omit vs.
full arity).

**2. [Disclosed exclusions beyond the research list] Two ArrowEither runtime-conditional tests stay as Kotlin
tests.** `a match missing the Left case is genuinely diagnosed` (branches on live
`ArrowEmittedClasspath.warningsMentioning("Either")` and returns early) and `a curated Either member is
reachable, or its gap is diagnosed` (branches on `compiled.success`). A static `expect=` cannot express either.
The discovery test `what kettle emitted for arrow Either` (no Scala compile) also stays. Line numbers cited in the
plan (178, 264, 62) refer to the pre-edit file.

**3. [Disclosed coverage loss] Emit-time asserts no longer run for the 8 ConstructorDefault sites.** The old
`run()` helper asserted `kettleWarnings.isEmpty()` and zero `runtimeBacking.skipped` before compiling the
consumer; the data-class site asserted both too. The `secondary-ctor-refused` site additionally asserted exactly one
Kettle warning naming `Labeled`, located in `Labeled.kt`, carrying the `[default argument; tracked as FIDELITY-01]`
suffix, and zero runtime-backing skips. The fixture now proves only that the primary constructor still compiles and
executes (`x:2`); the refusal-warning contract is no longer asserted anywhere. This is the most significant loss in
this plan; 138-05 should decide on optional emit-time assertions or one residual Kotlin test.

**4. [Behavioural change] `arrow-either-variance-widen` now also executes.** The original only asserted
compile success; the fixture contract invokes the entry point (`w.toString` = `Either.Right(7)`). Stricter, not looser.

**5. [Minor] Residual `DefaultConstructorMarker` test fixture trimmed** to the `Sized`/`Middle` classes it
inspects (dropped unused `Point`, `Sibling`).

No auth gates. Foreign dirty/staged paths seen (`buildSrc/settings.gradle.kts`, kettle-testkit `ScalaVersion*.kt`,
`ClassFactsAssertions*.kt`, a phase-142 scan script) were not touched or committed.

## Known Stubs

None.

## 138-04 readiness

Nothing here blocks 138-04.

## Self-Check: PASSED

Commits `132b2a86` and `e2863208` exist; fixture folders and both Kotlin files in the main tree are byte-identical
to the worktree versions that ran green; counts come from the test-results XML of the full-module run.
