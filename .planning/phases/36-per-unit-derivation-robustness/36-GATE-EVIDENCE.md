# Phase 36 Gate Evidence — Per-Unit Derivation Robustness

**Measured:** 2026-09-12 · **Requirements:** ROBUST-01
**Tools:** Gradle 9.6.1, Java 21, kctfork 0.13.0 (in-process kotlinc), real kotlin-stdlib off the test classpath
**Execution discipline:** every Gradle invocation run strictly sequentially, never concurrently against this checkout

This is Phase 36's designated closing-plan gate (36-02), backing all four of ROADMAP.md "### Phase 36"'s
success criteria and the one — and only one — requirement tick of this phase, **ROBUST-01**. Every quoted
line below comes from a committed file under
`.planning/phases/36-per-unit-derivation-robustness/evidence/`, never a SUMMARY's paraphrase.

**Ground-truth before implementation.** 36-RESEARCH.md enumerated all three real throw mechanisms beneath
`Scala3TastyEmitter().writeTo(...)` — `require`/`requireNotNull` → `IllegalArgumentException`, `error(...)` →
`IllegalStateException`, and `StdlibResolutionException` which extends `RuntimeException` DIRECTLY — BEFORE
any fix was written, and that measurement is what set the catch type at `RuntimeException` rather than a
narrower pair (36-RESEARCH.md Pitfall 1). 36-01 Task 2 then recorded the RED whole-jar abort BEFORE 36-01
Task 3 wrote the fix.

---

## SC1 — a unit whose derivation throws is caught per-unit and recorded as a located skip

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A unit whose derivation throws is caught per-unit and recorded as a
located skip in the derivation log, never an aborted whole-jar failure."

**(a) The RED stack line, from `evidence/36-01-red-before-fix.txt`** — BEFORE the fix, the same
synthetic-metadata fixture threw straight out of `assemble(...)`, aborting the whole test invocation:

```
java.lang.IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it
	at dev.kettle.emitter.pickle.Scala3TreePickler.typeRef(Scala3TreePickler.kt:1146)
	...
	at dev.kettle.consumer.DerivedJarAssembler.assembleFromModule(DerivedJarAssembler.kt:128)
	at dev.kettle.consumer.DerivedJarAssembler.assemble(DerivedJarAssembler.kt:78)
```

3 of 4 `PerUnitEmissionRobustnessTest` cases FAILED with this exact exception, because at that point
`assemble(...)` had no per-unit isolation — one unit's throw took down the whole call.

**(b) The GREEN skip message, from `evidence/36-01-green-after-fix.txt`** — after the fix, the identical
throw is caught and surfaces as a located skip instead of propagating:

```
kettle: kettle.robustness.LensInjector emission failed (IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it); unit skipped from the derived jar
```

**(c) The production `catch` block itself, from `evidence/36-02-frozen-boundary.txt`'s committed diff**
(`kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`):

```kotlin
val emissionFailures = mutableListOf<String>()
for (unit in mapped.units) {
    try {
        Scala3TastyEmitter().writeTo(
            unit.unit,
            work,
            createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)),
        )
    } catch (e: RuntimeException) {
        emissionFailures +=
            "kettle: ${unit.unit.packageName}.${unit.unit.rootName} emission failed " +
                "(${e::class.simpleName}: ${e.message}); unit skipped from the derived jar"
    }
}
```

The `try` is opened and closed **PER ITERATION**, inside the `for` loop — not around the whole loop. This is
36-CONTEXT.md's own locked "Failure granularity" decision ("Catch around each
`Scala3TastyEmitter().writeTo(...)` call (one unit = one unopened `try`), not around the whole `for` loop —
the goal is exactly 'one throwing unit doesn't take down its neighbors,' so the catch boundary must be
per-iteration"). `catch (e: RuntimeException)` — never `catch (e: Throwable)` — so `Error`-class problems
(`OutOfMemoryError`/`StackOverflowError`) deliberately stay UNCAUGHT, per the same 36-CONTEXT.md decision
("Don't catch bare `Throwable`/swallow `OutOfMemoryError`-class problems").

---

## SC2 — every other unit in the same module still derives successfully

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Every other unit in the same module still derives successfully into the
completed jar despite the one throwing unit."

`PerUnitEmissionRobustnessTest`'s `the other units still derive into the completed jar despite the throwing
unit` test PASSED — confirmed by the real JUnit XML result captured this closing plan,
`evidence/36-02-per-unit-test-results.xml`:

```xml
<testsuite name="dev.kettle.consumer.PerUnitEmissionRobustnessTest" tests="4" skipped="0" failures="0" errors="0" ...>
  <testcase name="the other units still derive into the completed jar despite the throwing unit(Path)" classname="dev.kettle.consumer.PerUnitEmissionRobustnessTest" time="6.089"/>
  <testcase name="the in-process fixture jar compiles and carries all four units(Path)" classname="dev.kettle.consumer.PerUnitEmissionRobustnessTest" time="0.861"/>
  <testcase name="the emission-failure skip message names the unit and the causing exception(Path)" classname="dev.kettle.consumer.PerUnitEmissionRobustnessTest" time="1.221"/>
  <testcase name="a throwing unit is recorded as a located skip instead of aborting the whole jar(Path)" classname="dev.kettle.consumer.PerUnitEmissionRobustnessTest" time="0.725"/>
</testsuite>
```

4/4 PASS, 0 failures, 0 errors — this same class was also included in the full, green
`:kettle-consumer:check` run captured in `evidence/36-02-gate-kettle-consumer.txt` (`BUILD SUCCESSFUL`, all
24 actionable tasks freshly executed via `--rerun-tasks`, including `:kettle-consumer:test`).

That test's own assertions (`kettle-consumer/src/test/kotlin/dev/kettle/consumer/
PerUnitEmissionRobustnessTest.kt`) name the three surviving derived entries explicitly:

```kotlin
assertTrue(out.contains("kettle/robustness/GoodOne.tasty"), "GoodOne lost its .tasty: $out")
assertTrue(out.contains("kettle/robustness/GoodTwo.tasty"), "GoodTwo lost its .tasty: $out")
assertTrue(out.contains("kettle/robustness/GoodThree.tasty"), "GoodThree lost its .tasty: $out")
assertFalse(out.contains("kettle/robustness/LensInjector.tasty"), "the skipped unit must not have emitted a .tasty")
assertTrue(out.contains("kettle/robustness/GoodOne.class"), "derived jar dropped an input .class entry")
assertTrue(out.contains("kettle/robustness/LensInjector.class"), "the skipped unit's ORIGINAL .class must still ship")
```

`GoodOne.tasty`, `GoodTwo.tasty`, and `GoodThree.tasty` all derive into the completed jar despite
`LensInjector` throwing during emission; `LensInjector.tasty` is correctly absent (the skip), while
`LensInjector.class` — COPY-FIRST's guarantee — still ships, because only the `.tasty` pickling step failed,
never the original class-copy step. No input `.class` entry is lost anywhere in the jar.

---

## SC3 — a regression fixture demonstrates all other units plus exactly one documented skip

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A regression fixture with a deliberately throwing unit demonstrates the
assembled jar contains all other units plus exactly one documented skip."

The fixture is REAL, not a mock: `kettle-consumer/src/test/kotlin/dev/kettle/consumer/
PerUnitEmissionRobustnessTest.kt`'s `compileFixtureJar` compiles Kotlin source in-process via real kotlinc
(kctfork 0.13.0, `compilerPluginRegistrars = emptyList()` — no Kettle compiler plugin involved at all,
proving the isolation fix works against an arbitrary, unrelated jar), zips the result into a real plain jar,
and feeds it to the REAL public `DerivedJarAssembler.assemble(...)` entry point (never the private
`assembleFromModule`).

The `assertEquals(1, result.skipped.size, ...)` assertion and its passing result — from
`evidence/36-02-per-unit-test-results.xml`, the `a throwing unit is recorded as a located skip instead of
aborting the whole jar` test case, PASSED (`time="0.725"`), backed by the test's own source assertion:

```kotlin
val result = derive(tmp) // if this THROWS, ROBUST-01 is not implemented -- that is the RED signal
assertTrue(Files.exists(result.jar), "expected assembly to complete and produce a derived jar at ${result.jar}")
assertEquals(1, result.skipped.size, "expected exactly one located skip, got: ${result.skipped}")
```

**Staleness fact, recorded explicitly per 36-01-SUMMARY.md and this plan's own instruction:** the fixture's
deliberately-throwing unit is a SYNTHETIC trigger — a forged `@kotlin.Metadata` dangling type-parameter-id
bound on `LensInjector.inject`'s type parameter `R` — not the still-open LENS-01 Kotlin-source bug itself.
36-01's own research measured that every real `LensInjector`-shaped Kotlin source is already refused
upstream by `kettle-mapper`'s Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` guard before ever reaching the
emitter, so LENS-01 is no longer reachable at `DerivedJarAssembler`'s emission-time catch site from any real,
kotlinc-compilable source today. The synthetic trigger reaches the IDENTICAL real throw site
(`Scala3TreePickler.typeRef`'s `requireNotNull(owner)`) and the IDENTICAL `IllegalArgumentException` shape
LENS-01 itself would exercise. **Phase 37 fixes LENS-01** (ROADMAP Phase 37, `LENS-01`/`FBOUND-01`); once
that lands, this exact synthetic trigger could plausibly also become mapper-refused (the STALENESS MARKER in
`PerUnitEmissionRobustnessTest`'s own KDoc says as much), at which point this fixture's
`skipped.isNotEmpty()` assertions will FAIL LOUDLY by design — the correct signal to pick a new synthetic
trigger, never to delete the assertions. **Phase 37 must RE-POINT the trigger, not delete the coverage.**

---

## SC4 — the full `kettle-consumer` test suite (and any consuming module) passes with zero regressions

## Verdict: PASS

**ROADMAP criterion (verbatim):** "The full `kettle-consumer` test suite (and any consuming module) passes
with zero regressions."

**`:kettle-consumer:check`**, from `evidence/36-02-gate-kettle-consumer.txt` (`--rerun-tasks`, forcing every
task to execute fresh — zero cached no-op hazard):

```
> Task :kettle-consumer:checkConsumerPurity
...
> Task :kettle-consumer:test
> Task :kettle-consumer:check

BUILD SUCCESSFUL in 24s
24 actionable tasks: 24 executed
```

`check` depends on `checkConsumerPurity` (`kettle-consumer/build.gradle.kts:162-164`), so this single
invocation also re-confirms DELIVER-03's purity gate survives the new kctfork/kotlin-metadata-jvm/asm
test-scope dependencies 36-01 added — `checkConsumerPurity` ran and the build still succeeded, so none of
those three new test-only artifacts trip the denylist.

**`:kettle-testkit:test`** — the one consuming module with a real, compile-time
`testImplementation(project(":kettle-consumer"))` source dependency (`kettle-testkit/build.gradle.kts:636`,
36-RESEARCH.md's own measured "Consuming Modules" survey) — from `evidence/36-02-gate-kettle-testkit.txt`:

```
BUILD SUCCESSFUL in 2m 3s
49 actionable tasks: 1 executed, 48 up-to-date
```

223 `PASSED` lines, 0 `FAILED` lines in that same file.

**Measured consuming-module scope (36-RESEARCH.md "Consuming Modules" table):** `kettle-gradle-plugin`
resolves `kettle-consumer` only as a runtime TOOL artifact; `kettle-sbt-plugin` carries the coordinate as a
`ModuleID` VALUE via `kettle-consumer-support`; `kettle-mill-plugin` references the coordinate in `build.mill`
only; `kettle-consumer-support` has no dependency on `kettle-consumer` at all. None of the three are in scope
for "zero regressions" because this fix changes no public API or POM shape — only `kettle-testkit` has a real
source-level dependency, and it is green above.

Zero regressions: both required suites green, both run as separate, strictly sequential Gradle invocations
(never concurrently against this checkout).

---

## Frozen boundary

From `evidence/36-02-frozen-boundary.txt` — the empty-diff engine-module check:

```
=== engine modules that MUST be byte-for-byte untouched ===
(empty above == frozen boundary honored)
```

`git status --porcelain --untracked-files=all -- kettle-tasty-emitter kettle-mapper kettle-model
kettle-metadata-frontend kettle-compiler-plugin` produced zero lines — all five modules are byte-for-byte
untouched. The same file's committed change set (measured against `1ec3880`, the commit immediately
preceding 36-01's first commit `db00993`) shows exactly one production file changed:

```
kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
```

(plus `kettle-consumer/build.gradle.kts` — test-scope-only dependency additions — and
`kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt`, the regression test
itself; both are `kettle-consumer`-internal, matching ROADMAP Phase 36's own frozen-boundary expectation of
`kettle-consumer` (`DerivedJarAssembler`) exactly).

---

## Evidence index

| Evidence file | What it proves |
|---|---|
| `evidence/36-01-red-before-fix.txt` | RED: the synthetic-metadata fixture's `IllegalArgumentException` propagating out of `assemble(...)` before the fix (SC1) |
| `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` | preserved original four-shape LENS-01 measurement, superseded by the synthetic re-scope (SC3 staleness context) |
| `evidence/36-01-green-after-fix.txt` | GREEN: the real, observed skip message after the fix (SC1) |
| `evidence/36-02-gate-kettle-consumer.txt` | `./gradlew :kettle-consumer:check --rerun-tasks`, BUILD SUCCESSFUL, 24/24 fresh (SC2, SC4) |
| `evidence/36-02-gate-kettle-testkit.txt` | `./gradlew :kettle-testkit:test`, BUILD SUCCESSFUL, 223 PASSED / 0 FAILED (SC4) |
| `evidence/36-02-per-unit-test-results.xml` | real JUnit XML for `PerUnitEmissionRobustnessTest`, 4/4 PASS (SC2, SC3) |
| `evidence/36-02-frozen-boundary.txt` | git-measured proof only `kettle-consumer` changed; the production diff itself (SC1, frozen boundary) |

---

## Summary

- **SC1 — per-unit catch, located skip, never a whole-jar abort — PASS.** RED
  (`evidence/36-01-red-before-fix.txt`) → GREEN (`evidence/36-01-green-after-fix.txt`) → the real
  `catch (e: RuntimeException)` block, opened and closed per-iteration, `Error`-class problems deliberately
  uncaught.
- **SC2 — every other unit still derives — PASS.** `GoodOne.tasty`/`GoodTwo.tasty`/`GoodThree.tasty` all
  present, `LensInjector.tasty` correctly absent, `LensInjector.class` still ships (COPY-FIRST), 4/4 test
  PASS in `evidence/36-02-per-unit-test-results.xml`.
- **SC3 — regression fixture proves N good + 1 documented skip — PASS.** Real in-process-kotlinc fixture,
  real `assemble(...)` call, `skipped.size == 1` asserted and passing. Staleness explicitly recorded: the
  trigger is a synthetic stand-in for the still-open LENS-01 bug; Phase 37 fixes LENS-01 and must RE-POINT
  this trigger, never delete the `skipped.isNotEmpty()` coverage.
- **SC4 — full suite, zero regressions — PASS.** `:kettle-consumer:check` (24/24 fresh, includes
  `checkConsumerPurity`) and `:kettle-testkit:test` (223/223, 0 failures) both green, run strictly
  sequentially, never concurrently.
- **Frozen boundary — held.** Only `kettle-consumer` changed (`DerivedJarAssembler.kt` in `src/main`, plus
  `build.gradle.kts` and the new test class); all five engine modules
  (`kettle-tasty-emitter`/`kettle-mapper`/`kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin`)
  byte-for-byte untouched.
- **ROBUST-01 is the ONLY requirement ID Phase 36 ticks** — see the `REQUIREMENTS.md` edit in this plan's
  Task 2.
