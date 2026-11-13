---
phase: 02-tasty-emitter-core
plan: 01
subsystem: tasty-emitter-test-harness
tags: [tasty, scala3, gradle, testkit, ground-truth]

requires:
  - kettle-testkit ScalaOracle/TastyInspector/ConsumerFixtures (Phase 1, plans 01-02/01-03/01-04)
provides:
  - kettle-tasty-emitter scalaOracle Gradle wiring (test harness reuse of kettle-testkit)
  - TastyDump (test-source read-side TASTY parser/rebuilder)
  - JavaClassStub (test-source companion-.class generator)
  - TastyGroundTruthTest (four permanent regression facts about TASTY's byte format)
  - QualifiedRef / MinimalClassDef (phase-scoped minimal tree model, main source set)
affects:
  - kettle-tasty-emitter/build.gradle.kts
  - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt

tech-stack:
  added: []
  patterns:
    - "Test-harness reuse: kettle-tasty-emitter's test source set depends on kettle-testkit instead of re-implementing ScalaOracle/TastyInspector"
    - "TastyDump.retainSections(): rebuild a truncated .tasty keeping only chosen sections, for empirically testing scalac's tolerance of missing Positions/Comments/Attributes"
    - "Explicit dotc ConsoleReporter construction (bypassing scala.Console) to reliably capture compiler diagnostic text in ScalaOracle.compile"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/JavaClassStub.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/QualifiedRef.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt
  modified:
    - kettle-tasty-emitter/build.gradle.kts
    - kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt

decisions:
  - "tasty-query moved from testImplementation to implementation in kettle-tasty-emitter: EMIT-02 makes stdlib symbol lookup production behaviour, not test-only tooling"
  - "ScalaOracle.compile now constructs its own dotty.tools.dotc.reporting.ConsoleReporter with an explicit PrintWriter instead of relying on the default reporter (which sources from scala.Console, whose DynamicVariable caches the real System.out/err before compile()'s redirect ever takes effect) — result.output was always empty before this fix"
  - "The plan's 'a bare .tasty is invisible without a companion .class' fact is scalac-version-dependent, not universal: true on 3.3.8 (LTS floor), false on 3.8.4 (which natively resolves a lone .tasty with no companion class at all). The emitter still always ships a companion .class because 3.3.8 requires it."
  - "scalac 3.8.4 emits a 4th TASTY section, 'Attributes', after Comments — absent on 3.3.8. TastyGroundTruthTest's section-list assertion is now version-conditional."

metrics:
  duration_minutes: 25
  completed: 2026-08-01
---

# Phase 2 Plan 1: TASTY Emitter Core Test Harness and Ground Truth Summary

Wired `kettle-tasty-emitter`'s test harness onto Phase 1's `kettle-testkit`, captured four empirical facts about the
real TASTY byte format as permanent regression tests (discovering along the way that two of those four "facts" are
actually Scala-3-version-dependent rather than universal), and locked the phase's minimal tree model (`QualifiedRef` +
`MinimalClassDef`) that plans 02-02 through 02-04 pickle from.

## What Was Built

**Task 1 — Gradle wiring.** Replaced `kettle-tasty-emitter/build.gradle.kts` to mirror `kettle-testkit`'s `scalaOracle`
resolvable configuration and test-JVM system properties (`kettle.scalaOracle.classpath`/`.version`), added
`testImplementation(project(":kettle-testkit"))`, and moved `tasty-query` from `testImplementation` to `implementation`
(EMIT-02 makes stdlib symbol lookup production code). Confirmed both matrix legs resolve the right compiler:
`scala3-compiler_3:3.3.8` (LTS, transitively pulling `scala-library:2.13.18` since 3.3.8's own stdlib is
`scala3-library_3`) and `scala3-compiler_3:3.8.4` (default leg). Confirmed the environment note:
`org.scala-lang:scala-library:3.8.4` (3658-class real stdlib) appears transitively via the empty
`scala3-library_3:3.8.4` shim in the default leg's resolved `scalaOracle` configuration, exactly as predicted.

**Task 2 — Ground-truth facts (TDD).** Wrote `TastyGroundTruthTest` first (RED — failed to compile, `TastyDump`/
`JavaClassStub` unresolved), then implemented `TastyDump` (a read-side instrument over `dotty.tools.tasty.TastyReader`/
`TastyHeaderUnpickler` that decodes header/name-table/sections and can rebuild a truncated `.tasty` via
`retainSections`) and `JavaClassStub` (an in-process `javax.tools` companion-`.class` generator with no TASTY attribute)
to make it GREEN. Four facts are now permanent tests, verified on both matrix legs:

1. scalac stamps its own TASTY minor version (major 28, minor 3 on 3.3.8 / minor 8 on 3.8.4) — the evidence behind
   EMIT-03's hardcoded target.
2. Section layout starts `ASTs`, `Positions`, `Comments`, with name-table index 0 = `"ASTs"` on both legs — but see the
   Attributes-section deviation below.
3. An ASTs-only `.tasty` next to a `javac`-produced companion `.class` compiles clean under `-Werror` on both legs.
4. Companion-`.class` requirement for a bare `.tasty` is version-dependent — see deviation below.

Reference sample (`class Foo` in `package kettle.ref`, 3.3.8 leg, this run): total file 381 bytes, `ASTs` section 48
bytes, `Positions` section 28 bytes, `Comments` section 0 bytes. Decoded name table:
`[ASTs, kettle, ref, kettle.ref, Foo, <init>, java, lang, java.lang, Object, java.lang.Object, <init>[Signed():java.lang.Object], Unit, scala, SourceFile, annotation, scala.annotation, internal, scala.annotation.internal, scala.annotation.internal.SourceFile, String, java.lang.String, <init>[Signed(java.lang.String):scala.annotation.internal.SourceFile], <absolute temp source path>, Positions, Comments]`.
(Total byte count and the embedded source-path name entry are sensitive to the absolute temp-directory path length used
at compile time — plan 02-04 should treat the section byte lengths as illustrative reference, not a byte-exact fixture,
unless it pins the source path.)

**Task 3 — Minimal tree model.** Added `QualifiedRef` (dotted name split into package/simple name, with `ANY`/`ANY_REF`/
`OBJECT`/`PRODUCT`/`UNIT` constants) and `MinimalClassDef` (package, simple name, parents, plus derived `tastyPath`/
`classPath`) in `src/main`, format-agnostic per `02-CONTEXT.md`'s Deferred Ideas (no `dotty` imports).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `ScalaOracle.compile`'s `result.output` was always empty**

- **Found during:** Task 2, while confirming the "no companion class" test asserts on
  `result.output.contains("is not a member of")`
- **Issue:** `Driver.process(args)`'s default reporter is built from `scala.Console.out`/`err`. `Console`'s
  `DynamicVariable` snapshots the real `java.lang.System.out`/`err` the first time `Console` is class-initialized in the
  isolated `URLClassLoader` — which happens during `Driver` class loading/construction, before `compile()`'s own
  `System.setOut`/`setErr` redirect takes effect. Every previous test in `kettle-testkit` only asserted on
  `result.success`/`errorCount`, never on `result.output` content for a failing compile, so this was never observed.
- **Fix:** `compile()` now calls the explicit `process(String[], Reporter, CompilerCallback)` overload with an
  explicitly-constructed `dotty.tools.dotc.reporting.ConsoleReporter(reader, writer, writer)`, where `writer` wraps the
  captured `ByteArrayOutputStream` directly — bypassing `Console` entirely.
- **Verified:** a broken-source compile now returns the real `"-- [E007] Type Mismatch Error..."` text; all pre-existing
  `kettle-testkit` tests (`RealCompilerRoundTripTest`, `ScalaOracleSmokeTest`, `TastyQueryReadBackTest`) still pass on
  both matrix legs.
- **Files modified:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`
- **Commit:** `9a30e08`

### Corrected Assumptions (test-level, not a Rule 4 architectural change)

**2. Two of the plan's four "universal" ground-truth facts turned out to be scalac-version-dependent**

- **Found during:** Task 2, running both matrix legs (mandatory per this task's acceptance criteria) instead of just one
- **Section list:** 3.3.8 emits exactly `[ASTs, Positions, Comments]`; 3.8.4 additionally emits a trailing
  `"Attributes"` section not present in the plan's byte-level reference sample. `TastyGroundTruthTest`'s section-list
  assertion is now version-conditional.
- **Companion-`.class` requirement:** on 3.3.8, a bare `.tasty` with no companion `.class` is invisible to scalac
  (`"is not a member of"`) — confirms the plan's claim for the LTS floor. On 3.8.4, scalac **natively resolves a lone
  `.tasty` with no companion `.class` at all** (verified with both a stripped ASTs-only file and the full unstripped
  file) — a capability added to the compiler after the 3.3.8 LTS was cut. This does **not** change the emitter's design:
  the project still targets 3.3.8, which requires a companion `.class`, so the emitter continues to always ship one.
  Only the "true on every compiler" framing of the fact was wrong.
- **Fix:** Both assertions in `TastyGroundTruthTest` are now branched on `ScalaOracle.scalaVersion`, encoding the true
  empirical behavior per leg instead of one universal claim.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt`
- **Commit:** `e9d6af0`

**Implication for later plans:** 02-02/02-04 (byte-level TASTY assembly) should be aware the "Attributes" section exists
on newer scalac output but is not required reading/writing surface for the emitter's own hardcoded target version
(EMIT-03 fixes a single minor version regardless of which Scala 3 leg runs the test suite).

## Verification

- `./gradlew :kettle-tasty-emitter:test` (3.8.4 leg) — BUILD SUCCESSFUL, 4/4 `TastyGroundTruthTest` tests passing
- `./gradlew :kettle-tasty-emitter:test -PscalaTestVersion=3.3.8` (LTS leg) — BUILD SUCCESSFUL, 4/4 passing
- `./gradlew build --continue` — BUILD SUCCESSFUL across all modules
- `./gradlew :kettle-model:check` — BUILD SUCCESSFUL (purity guard unaffected)
- `./gradlew :kettle-testkit:test` on both legs — all pre-existing tests (`RealCompilerRoundTripTest`,
  `ScalaOracleSmokeTest`, `TastyQueryReadBackTest`) still pass after the `ScalaOracle.compile` fix

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/build.gradle.kts
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/JavaClassStub.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyGroundTruthTest.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/QualifiedRef.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt
- FOUND: kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt (modified)
- Commits found in `git log --oneline --all`: 0a4847d, 6b5dad6, 9a30e08, f1bcd8e, e9d6af0, 4aaf7f0
