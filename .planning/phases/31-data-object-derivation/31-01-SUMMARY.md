---
phase: 31-data-object-derivation
plan: 01
subsystem: testing
tags: [data-object, kotlin, sealed, derived-jar, kettle-testkit, http4k, tasty, dotc, TastyPrinter, regression-fixture]

# Dependency graph
requires:
  - phase: 31 (research)
    provides: HIGH-confidence root cause (KotlinDecls.kt:404/:408) + the two downstream blockers + the three real `data object` fixture shapes + the http4kProbe dependency list
  - phase: 30 (30-01)
    provides: the corruptFixture / okhttpProbe / DerivedTastyInspector / CorruptEvidence / CorruptedClassfileFixtureTest precedent this plan mirrors verbatim
provides:
  - dataObjectFixture Gradle source set (kettle.dataobj.*) — a plain-kotlinc twelfth fixture carrying a bare `data object`, a `sealed interface` with a TOP-LEVEL-SIBLING `data object` case, and a `sealed class` with `data object` cases nested in the class body (http4k's real BodyMode shape)
  - http4kProbe resolvable configuration (real org.http4k:http4k-core:6.58.0.0 + kotlin-stdlib), injected as kettle.http4kJvm.files — 31-02's only build-config dependency
  - DataObjectEvidence — Phase 31's own per-matrix-leg evidence recorder (kettle.dataObjectEvidence.dir)
  - DerivedTastyLoadSweep — whole-jar real-dotc-TastyPrinter load sweep for 31-05's SC3 gate
  - DataObjectFixtureTest — DATAOBJ-01's synthetic regression bar (RED by design until 31-03 + 31-04)
affects: [31-02 (Http4kConsumerProofTest), 31-03 (kettle-model require relaxation), 31-04 (kettle-mapper nested-sealed-child route), 31-05 (fun <R:OUT> refuse + whole-jar sweep), 31-06 (closing)]

# Tech tracking
tech-stack:
  added:
    - "org.http4k:http4k-core:6.58.0.0 as a kettle-testkit http4kProbe resolve-only dependency (never built)"
  patterns:
    - "synthetic fixture (dataObjectFixture) + real triggering library (http4kProbe) pairing — the same CorruptedClassfileFixtureTest + OkHttpConsumerProofTest pairing Phase 30 established"
    - "twelfth parallel plain-kotlinc fixture source set with its own package (kettle.dataobj), never editing a prior fixture set"
    - "per-matrix-leg evidence file naming <baseName>-scala-<ScalaOracle.scalaVersion>.txt, scoped to the phase's own evidence/ dir"
    - "isolated-URLClassLoader reflective dotc reader (DerivedTastyLoadSweep) — same isolation ScalaOracle itself uses"

key-files:
  created:
    - kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/BareSingleton.kt
    - kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/Shape2.kt
    - kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/Body2.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectEvidence.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt
    - .planning/phases/31-data-object-derivation/evidence/31-01-fixture-javap.txt
    - .planning/phases/31-data-object-derivation/evidence/31-01-fixture-bare-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-01-fixture-sealed-sibling-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-01-fixture-nested-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-01-fixture-shape-guard-scala-3.8.4.txt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts

key-decisions:
  - "No src/main touched in any module — this wave is scaffolding/test-infra only; the require relaxation is 31-03's, the nested-sealed route 31-04's."
  - "DataObjectFixtureTest lands RED for whichever `data object` the extractor reaches first (BareSingleton), not necessarily `Mem` — the plan explicitly anticipated this; the require message + KotlinDecls.kt:404 frame are the invariant."
  - "The shape guard records its evidence directly via DataObjectEvidence.record (not deriveRecording) so it stays GREEN while derivation aborts."
  - "DerivedTastyLoadSweep resolves TastyPrinter's static `main(String[])` forwarder first, with a module-object fallback accepted for the 3.3.8 leg; a genuine inability to reach any real dotc reader throws IllegalStateException."

patterns-established:
  - "Pattern: dataObjectFixture as the phase's synthetic half; Http4kConsumerProofTest (31-02) as the real half — neither substitutes for the other"
  - "Pattern: DataObjectFixtureTest shape-guard (GREEN before AND after every fix) vs. derive-guards (RED until 31-03/31-04)"

requirements-completed: []

# Metrics
duration: ~45min
completed: 2026-09-09
---

# Phase 31 Plan 01: Data Object Derivation Wave-0 Scaffolding (A) Summary

**A plain-kotlinc `dataObjectFixture` source set (kettle.dataobj: bare `data object`, sealed-interface top-level-sibling `data object`, sealed-class-body-nested `data object` = http4k's BodyMode shape) proven by real `javap` to be genuine `data object` bytecode, plus `http4kProbe` / `DataObjectEvidence` / `DerivedTastyLoadSweep`, driving `DataObjectFixtureTest` to the documented Wave-0 RED — real `DerivedJarAssembler` aborts the whole jar at `KotlinDecls.kt:404` with `IllegalArgumentException: BareSingleton is a data class but has no primary-constructor parameters`.**

## Performance

- **Duration:** ~45 min
- **Started:** 2026-09-09T23:25Z (approx)
- **Completed:** 2026-09-09T00:10Z (approx)
- **Tasks:** 3
- **Files modified:** 13 (2 build scripts, 3 fixture sources, 3 test sources, 5 evidence files)

## Accomplishments

- `dataObjectFixture` source set builds a real plain-kotlinc jar; `javap -p` proves all three probed classes
  (`BareSingleton`, `Dot`, `Body2$Mem`) carry the exact `data object` bytecode signature — see verbatim below.
- `http4kProbe` resolves real `org.http4k:http4k-core:6.58.0.0` → `http4k-core-6.58.0.0.jar`,
  `kotlin-stdlib-2.4.0.jar`, `annotations-13.0.jar` (matches 31-RESEARCH.md § Standard Stack exactly).
  31-02 never needs to touch `kettle-testkit/build.gradle.kts`.
- `DataObjectEvidence` (twin of Phase 30's `CorruptEvidence`, `kettle.dataObjectEvidence.dir`) and
  `DerivedTastyLoadSweep` (reflective real-dotc `TastyPrinter` whole-jar sweep) compile clean.
- `DataObjectFixtureTest` lands the documented Wave-0 RED: shape-guard PASSES, the three derive-guards FAIL
  with exactly the root-caused `IllegalArgumentException` at `KotlinDecls.kt:404`.
- Zero `src/main` changes in any module; Phase 30's fixtures, tooling and evidence untouched; no requirement ticked.

## Task Commits

1. **Task 1: dataObjectFixture source set + http4kProbe configuration + evidence dir, wired in both modules** — `696f5b7` (chore)
2. **Task 2: DataObjectEvidence + DerivedTastyLoadSweep — the phase's shared test-scope tooling** — `2ea33f6` (test)
3. **Task 3: DataObjectFixtureTest — DATAOBJ-01's synthetic bar, landing RED on KotlinDecls.kt:404** — `0ac8d21` (test)

**Plan metadata:** _this commit_ (docs: complete plan)

## Files Created/Modified

- `kettle-testkit/build.gradle.kts` — `dataObjectFixture` SourceSet + `dataObjectFixtureJar` +
  `dataObjectFixtureElements` consumable config; `http4kProbe` resolvable config
  (`org.http4k:http4k-core:6.58.0.0` + `kotlin("stdlib")`); `"dataObjectFixtureImplementation"(kotlin("stdlib"))`;
  `inputs.files` for both; three new `-D` properties `kettle.dataObjectFixture.jar` /
  `kettle.http4kJvm.files` / `kettle.dataObjectEvidence.dir`. Phase 30's `kettle.corruptEvidence.dir`
  untouched (`grep -c` == 1).
- `kettle-metadata-frontend/build.gradle.kts` — `dataObjectFixture` resolvable, non-consumable,
  non-transitive configuration consuming `:kettle-testkit:dataObjectFixtureElements`; `add(...)` dependency;
  `inputs.files(dataObjectFixture)` + `-Dkettle.dataObjectFixture.jar=${dataObjectFixture.asPath}`.
- `kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/BareSingleton.kt` — bare `data object` (SC1),
  KDoc names the criterion, no `dev.kettle` dependency.
- `kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/Shape2.kt` — `sealed interface Shape2` +
  top-level-sibling `data object Dot` + `data class Line(val length: Int)` (SC2-sibling); KDoc states the
  cases are TOP-LEVEL SIBLINGS and that this shape works with the 31-03 model fix alone.
- `kettle-testkit/src/dataObjectFixture/kotlin/kettle/dataobj/Body2.kt` — `sealed class Body2 { data object Mem; data object Str }`
  (SC2/SC3, the GAP); KDoc states it deliberately reproduces `org.http4k.core.BodyMode`'s nested-in-class-body
  shape, NOT closed by the model fix alone.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectEvidence.kt` — `internal object`,
  `DIR_PROPERTY = "kettle.dataObjectEvidence.dir"`, writes `<dir>/<baseName>-scala-<version>.txt`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt` — `internal object`,
  `sweep(jar, tmp): List<TastyLoadFailure>` (require non-empty entry set), `readerDescription`, isolated
  `URLClassLoader` over `ScalaOracle.classpathEntries`, `ByteArrayOutputStream`-captured `TastyPrinter.main`.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DataObjectFixtureTest.kt` — 4 `@Test`,
  `deriveRecording` records then rethrows, 3× `ConsumerJarOracle.run`, 0× `assertRoundTrips`.
- 5 evidence files under `.planning/phases/31-data-object-derivation/evidence/`.

## Verbatim evidence (per the plan's `<output>` block)

### `javap` proof the fixture is genuine `data object` bytecode (Scala/JVM leg-independent, from `./gradlew :kettle-testkit:dataObjectFixtureJar` + `javap -p`)

```
public final class kettle.dataobj.BareSingleton {
  public static final kettle.dataobj.BareSingleton INSTANCE;
  private kettle.dataobj.BareSingleton();
  public final java.lang.String greet();
  public java.lang.String toString();
  public int hashCode();
  public boolean equals(java.lang.Object);
  static {};
}

public final class kettle.dataobj.Dot implements kettle.dataobj.Shape2 {
  public static final kettle.dataobj.Dot INSTANCE;
  private kettle.dataobj.Dot();
  public java.lang.String toString();
  public int hashCode();
  public boolean equals(java.lang.Object);
  static {};
}

public final class kettle.dataobj.Body2$Mem extends kettle.dataobj.Body2 {
  public static final kettle.dataobj.Body2$Mem INSTANCE;
  private kettle.dataobj.Body2$Mem();
  public java.lang.String toString();
  public int hashCode();
  public boolean equals(java.lang.Object);
  static {};
}
```

All three: `static final INSTANCE` + `private <init>()` + `static {}` + synthesised `equals`/`hashCode`/`toString`,
NO `component1()`, NO `copy(...)` — the exact signature 31-RESEARCH.md § "State of the Art" recorded from real
`org.http4k.core.BodyMode$Memory`/`$Stream`. Full dump: `evidence/31-01-fixture-javap.txt`.

### Resolved `http4kProbe` file list

```
http4k-core-6.58.0.0.jar
kotlin-stdlib-2.4.0.jar
annotations-13.0.jar
```

(from `./gradlew :kettle-testkit:dependencies --configuration http4kProbe`:
`org.http4k:http4k-core:6.58.0.0` → `org.jetbrains.kotlin:kotlin-stdlib:2.4.0` → `org.jetbrains:annotations:13.0`.)

### `DataObjectFixtureTest` on Scala 3.8.4 — `4 tests completed, 3 failed`

- **PASSED:** `the dataObjectFixture jar really carries data object bytecode`
- **FAILED:** `a bare data object derives and executes as a Scala 3 singleton` (DataObjectFixtureTest.kt:162)
- **FAILED:** `a data object case of a sealed interface participates in an exhaustive match` (DataObjectFixtureTest.kt:207)
- **FAILED:** `a data object nested in a sealed class body participates in an exhaustive match` (DataObjectFixtureTest.kt:260)

All three failures, identical exception and stack frame (`deriveRecording` records the full trace to the
per-leg evidence file BEFORE rethrowing):

```
java.lang.IllegalArgumentException: BareSingleton is a data class but has no primary-constructor parameters; Kotlin requires a data class primary constructor to have at least one parameter
    at dev.kettle.model.intermediate.KClassDecl.<init>(KotlinDecls.kt:404)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass(MetadataClassExtractor.kt:250)
    at dev.kettle.metadata.MetadataClassExtractor.extractClass$default(MetadataClassExtractor.kt:77)
    at dev.kettle.metadata.MetadataModuleExtractor.extract(MetadataModuleExtractor.kt:100)
    at dev.kettle.metadata.MetadataModuleExtractor$Companion.extractFrom(MetadataModuleExtractor.kt:216)
    at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:77)
```

The whole jar aborts at EXTRACTION, before mapping — exactly matching 31-RESEARCH.md § Summary. It fires on
`BareSingleton` (the first `data object` the extractor reaches), not `Mem` — the plan explicitly anticipated
"or the equivalent for whichever `data object` the extractor reaches first". 31-03's 2-line `kettle-model`
`require` relaxation turns `bare` + `sealed sibling` green; `nested sealed` stays red for the second,
independent `kettle-mapper` reason until 31-04.

### `DerivedTastyLoadSweep.readerDescription` resolved on this matrix leg

```
dotty.tools.dotc.core.tasty.TastyPrinter.main(String[]) [static forwarder] on scala 3.8.4
```

Confirmed against `scala3-compiler_3-3.8.4.jar`: `dotty.tools.dotc.core.tasty.TastyPrinter` carries
`public static void main(java.lang.String[]);` (and `public java.lang.String showContents();`). The
module-object fallback (`TastyPrinter$.main`) is wired for the 3.3.8 leg; a genuine inability to reach any
real dotc TASTY reader throws `IllegalStateException` naming the Scala version. `DerivedTastyLoadSweep` is
not exercised by any test in this plan — 31-05's SC3 gate consumes it.

## Decisions Made

- No `src/main` change anywhere — scaffolding-only wave, as the plan's `<constraints>` mandate.
- Shape guard records evidence directly (not via `deriveRecording`) so it is GREEN while the three
  derive-guards are RED.
- `DerivedTastyLoadSweep` primary = `TastyPrinter` static `main` forwarder; module-object fallback accepted
  for 3.3.8; genuine reader-unreachability throws (never a silent structural fallback).

## Deviations from Plan

**None — plan executed exactly as written.** Every acceptance-criteria command passed. Two cosmetic notes,
neither a code/behaviour deviation:

1. The plan's Task 1 `<automated>` verify uses `test "$(... | wc -l)" = "0"`; BSD/macOS `wc -l` left-pads its
   output, so the literal command needs `| tr -d ' '` to compare. The underlying semantic check (zero
   `src/main` lines changed) passes. All acceptance-criteria greps and the RED signature match verbatim.
2. Task 3's expected pre-fix exception names `BareSingleton`, not `Mem` — the plan's `<behavior>` text
   already allowed "the equivalent for whichever `data object` the extractor reaches first"; the invariant
   (`is a data class but has no primary-constructor parameters` + `KotlinDecls.kt:404`) holds exactly.

## Issues Encountered

- A stray shell backtick in the first Task-3 commit message triggered command substitution under zsh,
  mangling one line of the commit body. Fixed with `git commit --amend -F -` (heredoc) before the plan
  completed — final Task-3 commit is `0ac8d21`.

## Next Phase Readiness

- **31-02** (`Http4kConsumerProofTest`): `http4kProbe` / `kettle.http4kJvm.files`, `DerivedTastyInspector`,
  `DataObjectEvidence`, `DerivedTastyLoadSweep` all in place — no `build.gradle.kts` edits needed.
- **31-03** (the fix, `kettle-model/src/main` only): `DataObjectFixtureTest`'s `bare` + `sealed sibling`
  guards encode the target end-state — after the 2-line `require` relaxation they must compile `-Werror`
  and execute to `"hi from BareSingleton"` / `"dot|line(3)"`.
- **31-04** (`kettle-mapper` nested-sealed-child route): the `nested sealed` guard + its explicit
  `mapperUnsupported` assertion (no `NESTED_CLASS` / `SEALED_HIERARCHY_NOT_EMITTABLE` naming `kettle.dataobj.*`)
  encode that end-state.
- No blockers.

---
*Phase: 31-data-object-derivation*
*Completed: 2026-09-09*

## Self-Check: PASSED

- All 8 created files (3 fixture sources, 3 test sources, `31-01-fixture-javap.txt`, `31-01-SUMMARY.md`)
  plus the 4 per-leg evidence files present on disk.
- All 3 task commits (`696f5b7`, `2ea33f6`, `0ac8d21`) present in git history.
- `git diff --stat` over all nine modules' `src/main` — empty.
- `.planning/REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` — unchanged (no early tick; DATAOBJ unticked count == 2).
- Phase 30 fixtures (`corruptFixture`, `CorruptEvidence.kt`, `DerivedTastyInspector.kt`) — byte-unchanged.
