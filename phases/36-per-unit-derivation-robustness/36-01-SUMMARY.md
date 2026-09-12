---
phase: 36-per-unit-derivation-robustness
plan: 01
subsystem: derivation-pipeline
tags: [kotlin, kctfork, kotlin-metadata-jvm, asm, junit5, tasty-emitter, robustness]

# Dependency graph
requires: []
provides:
  - "kctfork wired into kettle-consumer's test source set (test-scope only, checkConsumerPurity still green)"
  - "an in-process fixture-jar compilation harness (compileFixtureJar) that also forges one compiled unit's own @kotlin.Metadata annotation to inject a synthetic, dangling type-parameter-id bound"
  - "DerivedJarAssembler.assembleFromModule's step-4 emit loop isolates each unit's emission failure per-unit instead of aborting the whole assemble() call"
  - "a reusable 'synthetic metadata fault injection' regression-fixture technique (kotlin-metadata-jvm read/mutate/write over an ASM-read/rewritten AnnotationNode) for any future phase that needs a real, still-emission-time-reachable RuntimeException trigger once every currently-known engine gap is mapper-refused"
affects: [36-02, 37]

# Tech tracking
tech-stack:
  added: [kotlin-metadata-jvm (test-scope, kettle-consumer), asm + asm-tree (test-scope, kettle-consumer)]
  patterns:
    - "kctfork bare-kotlinc (compilerPluginRegistrars = emptyList()) in-process compile -> per-class @kotlin.Metadata forge (KotlinClassMetadata.readStrict -> mutate KmClass -> .write()) -> zip -> real DerivedJarAssembler.assemble() fixture pattern"
    - "per-unit try/catch(RuntimeException) around a single Scala3TastyEmitter().writeTo(...) call, with failures concatenated (never merged) into the existing skipped: List<String> channel at the DerivedJar(...) construction site"

key-files:
  created:
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix-v1-lens01-superseded.txt
  modified:
    - kettle-consumer/build.gradle.kts
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
    - kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt
    - .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-green-after-fix.txt

key-decisions:
  - "Added an ExperimentalCompilerApi opt-in to kettle-consumer/build.gradle.kts (Task 1, Rule 3 auto-fix, prior session): kctfork's KotlinCompilation properties require it, mirroring kettle-compiler-plugin's own existing opt-in."
  - "Re-scoped Task 2's fixture trigger from a real LENS-01-shaped Kotlin source (measured, prior session, to be intercepted upstream by kettle-mapper's own Phase 31 ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse before ever reaching the emitter) to a SYNTHETIC fault-injection trigger, per 36-CONTEXT.md's own explicitly-sanctioned fallback. Further research this session (reading kettle-mapper's full unrepresentableConstruct/mapTypeParam coverage) confirmed every OTHER currently-open v1.5 engine gap (FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01) is likewise either mapper-refused or degrades to a non-crashing shape -- no natural, currently-open construct throws at DerivedJarAssembler's emission-time catch site today. This is a scope decision explicitly delegated to this executor in the resume instructions ('this is an implementation detail, use your judgment')."
  - "The synthetic trigger forges LensInjector.inject's own compiled @kotlin.Metadata annotation (via kotlin-metadata-jvm's KotlinClassMetadata.readStrict/KmClass/.write(), over an ASM-read/rewritten AnnotationNode -- the exact recipe kettle-metadata-frontend's own MetadataReader.kt/MetadataFixtures.kt already use) to give type parameter R a DANGLING upper bound: KmClassifier.TypeParameter(999), an id no real scope declares. This is genuinely malformed TEST-authored fixture DATA, not a hook into any src/main file, and it reaches the EXACT SAME real throw site (Scala3TreePickler.typeRef's requireNotNull(owner)) and EXACT SAME IllegalArgumentException shape the original LENS-01-based fixture was designed around -- verified empirically (RED run reproduced 'type-parameter reference 'T999' has no enclosing class to qualify it' verbatim)."
  - "kotlin-metadata-jvm + asm + asm-tree added as testImplementation-only dependencies to kettle-consumer/build.gradle.kts: both are already implementation-scoped transitive deps of kettle-metadata-frontend, but implementation scope does not leak to a consumer's compile classpath, so a direct test-scope dependency was required (Rule 3 -- blocking, not architectural: no new production dependency, no denylist interaction, checkConsumerPurity still green)."

requirements-completed: []

# Metrics
duration: 130min
completed: 2026-09-12
---

# Phase 36 Plan 01: Per-Unit Derivation Robustness Summary

**Per-unit `try/catch(RuntimeException)` around `Scala3TastyEmitter().writeTo(...)` in `DerivedJarAssembler`'s emit loop, proven against a real in-process-compiled fixture jar whose one broken unit is manufactured via a forged `@kotlin.Metadata` annotation (a dangling type-parameter-id bound) rather than a natural Kotlin source shape.**

## Performance

- **Duration:** ~130 min total across two sessions (~55 min prior session: Task 1 done, Task 2 blocked; ~75 min this session: Task 2 re-scoped to GREEN, Task 3 completed)
- **Started:** 2026-09-12T17:20:00Z (prior session, approx)
- **Completed:** 2026-09-12T18:10:00Z (approx, this session)
- **Tasks:** 3 of 3 completed
- **Files modified:** 5 (`build.gradle.kts`, the test class, `DerivedJarAssembler.kt`, 2 evidence files) + 1 evidence file preserved/renamed

## Status: COMPLETE

All three tasks are done. `ROBUST-01`'s per-unit isolation fix is implemented and proven against a real,
unmodified `DerivedJarAssembler.assemble(...)` call. Per this plan's own objective, `ROBUST-01` is **not**
ticked in `.planning/REQUIREMENTS.md` here -- that remains plan 36-02's job.

## Accomplishments

- `kettle-consumer/build.gradle.kts`: `testImplementation(libs.kctfork.core)`, `testImplementation(libs.kotlin.metadata.jvm)`, `testImplementation(libs.asm)`, `testImplementation(libs.asm.tree)`, `maxHeapSize = "4g"` on `tasks.test`, and the `ExperimentalCompilerApi` opt-in. `checkConsumerPurity` still passes.
- `PerUnitEmissionRobustnessTest.kt`: a working `compileFixtureJar(tmp)` harness (bare kotlinc via kctfork, no Kettle plugin) that compiles three good classes plus a `LensInjector<IN, OUT>` class with an ordinary, fully-representable generic method `fun <R> inject(...)`, then POST-COMPILATION forges `LensInjector.class`'s own `@kotlin.Metadata` annotation so `R`'s upper bound becomes a dangling `KmClassifier.TypeParameter(999)` reference. Four `@Test` methods drive the REAL `DerivedJarAssembler.assemble(...)` (never the private `assembleFromModule`) and assert all of ROBUST-01's success criteria.
- `DerivedJarAssembler.kt`: the step-4 emit loop now wraps each unit's `Scala3TastyEmitter().writeTo(...)` call in its own `try { } catch (e: RuntimeException) { }`, collecting `"kettle: <pkg>.<root> emission failed (<ExceptionType>: <message>); unit skipped from the derived jar"` into a local `emissionFailures` list, concatenated (`emissionFailures + report.runtimeBacking.skipped`) at the `DerivedJar(...)` construction site. `kettle-tasty-emitter`/`kettle-mapper`/`kettle-model`/`kettle-metadata-frontend` are byte-for-byte unchanged (verified via `git status --porcelain` against all four).
- Full `kettle-consumer` suite (7 test classes, including the new one) green; `kettle-testkit:test` (the one module with a real compile-time dependency on `kettle-consumer`) re-run with zero regressions.

## How the RED->GREEN fixture actually works (read this before touching the test again)

The ORIGINAL plan's fixture trigger was `LensInjector`, a minimized reproduction of `org.http4k.lens.LensInjector`'s
real LENS-01 shape (a method type parameter whose bound references an enclosing class type parameter). The
PRIOR session measured FOUR real Kotlin-source variants of this shape and found all four are refused
upstream by `kettle-mapper`'s own Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` guard
(`KotlinToScala3Mapper.kt:1620-1644`) before ever reaching `Scala3TastyEmitter().writeTo(...)` -- LENS-01 is
no longer reachable at this catch site from any real, kotlinc-compilable source (see
`evidence/36-01-red-before-fix-v1-lens01-superseded.txt` for the full four-shape measurement).

This session extended that research: `Scala3TypeMapping.unrepresentableConstruct` (`HIGHER_KINDED_TYPE`),
`KotlinToScala3Mapper.mapTypeParam` (`FBOUNDED_METHOD_TYPE_PARAMETER`, `CLASS_LEVEL_APPLIED_FBOUND`,
`ENCLOSING_CLASS_TYPE_PARAM_BOUND`), and every other `require`/`requireNotNull`/`error` in
`Scala3TreePickler.kt` were traced end-to-end. Every user-source-constructible throw condition already has a
matching, tested mapper-level refuse; every OTHER currently-open v1.5 engine gap (FBOUND-01, COMPANION-01/02,
DEFAULTBRIDGE-01, VARARG-01) is documented as either mapper-refused or degrading to a non-crashing,
merely-uncallable emitted shape. **No natural, currently-open construct throws at `DerivedJarAssembler`'s
emission-time catch site today.**

Per `36-CONTEXT.md`'s own explicitly-sanctioned fallback ("...OR a synthetic fault-injection point if
research finds no clean natural trigger"), the fixture now forges `LensInjector.inject`'s own COMPILED
`@kotlin.Metadata` annotation directly:

1. `kotlinc` (via kctfork) compiles an entirely ordinary `class LensInjector<IN, OUT> { fun <R> inject(value: R, target: IN): IN = target }` -- `R` carries no bound in source at all, so this compiles and would map/emit cleanly as-is.
2. `injectDanglingTypeParameterBound` (test-only, in `PerUnitEmissionRobustnessTest.kt`) reads `LensInjector.class`'s bytes, extracts its real `@kotlin.Metadata` annotation via ASM (the exact recipe `kettle-metadata-frontend`'s own `MetadataReader.kt`/`MetadataFixtures.kt` already use), decodes it with the real `kotlin-metadata-jvm` library (`KotlinClassMetadata.readStrict`), overwrites `R`'s `upperBounds` with a single `KmType` whose classifier is `KmClassifier.TypeParameter(999)` -- an id no real scope (neither `inject`'s own type parameters nor `LensInjector`'s class-level ones) declares -- re-encodes via the real `.write()`, and patches the annotation's `k`/`mv`/`d1`/`d2`/`xi` values in place with `ClassWriter(0)`.
3. This corrupted `.class` is zipped into the fixture jar in place of the clean one; `GoodOne`/`GoodTwo`/`GoodThree` are untouched.
4. Fed through the REAL, unmodified `DerivedJarAssembler.assemble(...)`: `kettle-metadata-frontend`'s real `MetadataTypeMapper.typeParameterRef` degrades the unresolvable id `999` gracefully into a `KTypeRef.typeParameter("T999")` placeholder (its own documented behavior -- never throws). `kettle-mapper`'s real refuses (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER`, `HIGHER_KINDED_TYPE`) never match `"T999"` against any real enclosing-class or method type-parameter name, so it maps cleanly into `mapped.units`. It then reaches the REAL, unmodified `Scala3TreePickler.typeRef`'s `requireNotNull(owner)` guard -- because the placeholder is a type-parameter reference that is neither `inject`'s own (`methodTypeParamLabels`) nor qualifiable by an enclosing class (`owner` is deliberately `null` in this self-aware bound-pickling context) -- and throws.

Empirically measured (verbatim, both RED and GREEN runs, this session):
```
java.lang.IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it
```
and, after the Task 3 fix, the exact skip message:
```
kettle: kettle.robustness.LensInjector emission failed (IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it); unit skipped from the derived jar
```

This keeps the "real `assemble()` call -> real throw -> real catch" bar (no mock, no bypass of the private
`assembleFromModule`, zero `src/main` changes to `kettle-tasty-emitter`/`kettle-mapper`/`kettle-model`/
`kettle-metadata-frontend`), reaches the EXACT same throw site and exception shape LENS-01 itself would have
exercised, and is fully reproducible regardless of any future engine-gap lifecycle (unlike a natural-gap
fixture, which Phase 37 or any later engine-hardening phase would silently invalidate). The test class's own
KDoc carries a STALENESS MARKER: if a future phase teaches the metadata frontend or mapper to also refuse a
dangling type-parameter-id bound, this fixture's `skipped.isNotEmpty()` assertions will fail loudly, which is
the correct signal to pick a new synthetic trigger.

## Task Commits

1. **Task 1: Wire kctfork into kettle-consumer's test source set and build the in-process fixture-jar harness** - `db00993` (test, prior session)
2. **Task 2 (BLOCKED investigation, prior session, superseded)** - `10feb48` (docs)
3. **Task 2 (RE-SCOPED RED -- synthetic metadata fault injection)** - `f0ee759` (test)
4. **Task 3 (GREEN -- per-unit try/catch fix)** - `5c4b0c6` (feat)

## Files Created/Modified

- `kettle-consumer/build.gradle.kts` - `testImplementation(libs.kctfork.core)`, `testImplementation(libs.kotlin.metadata.jvm)`, `testImplementation(libs.asm)`, `testImplementation(libs.asm.tree)`, `maxHeapSize = "4g"`, `ExperimentalCompilerApi` opt-in
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` - fixture-jar harness + synthetic `@kotlin.Metadata` fault injection + 4 `@Test` methods covering all of ROBUST-01's success criteria
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` - per-unit `try/catch(RuntimeException)` in the step-4 emit loop, `emissionFailures` concatenated into `DerivedJar.skipped`, widened KDoc
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` - the CURRENT, re-scoped RED measurement (gradle console + JUnit XML, `IllegalArgumentException: type-parameter reference 'T999' has no enclosing class to qualify it`)
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix-v1-lens01-superseded.txt` - the ORIGINAL four-shape LENS-01 measurement, preserved verbatim for history
- `.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-green-after-fix.txt` - full `kettle-consumer` suite GREEN + the observed skip message quoted verbatim

## Decisions Made

See `key-decisions` in frontmatter. Summary: (1) the fixture trigger was re-scoped from a natural-but-no-longer-reachable
LENS-01 Kotlin source to a synthetic `@kotlin.Metadata` fault injection, a scope decision explicitly delegated
to this executor by the resume instructions, exercised only after confirming (by reading every relevant
mapper/emitter throw site) that no natural currently-open trigger exists; (2) two new test-scope dependencies
(`kotlin-metadata-jvm`, `asm`/`asm-tree`) were added to `kettle-consumer/build.gradle.kts` as a Rule-3 blocking
fix, since both are only `implementation`-scoped transitive deps of `kettle-metadata-frontend` and do not leak
to a consumer's compile classpath.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added ExperimentalCompilerApi opt-in to kettle-consumer/build.gradle.kts**
- **Found during:** Task 1 (prior session)
- **Issue:** kctfork's `KotlinCompilation` properties are `@ExperimentalCompilerApi`; without the opt-in, `compileTestKotlin` fails with a real compile error.
- **Fix:** Added the same opt-in `kettle-compiler-plugin/build.gradle.kts` already carries.
- **Files modified:** `kettle-consumer/build.gradle.kts`
- **Committed in:** `db00993`

**2. [Rule 3 - Blocking] Added kotlin-metadata-jvm/asm/asm-tree as testImplementation dependencies**
- **Found during:** Task 2 (this session, re-scope)
- **Issue:** The synthetic metadata-fault-injection fixture needs `kotlin.metadata.jvm.KotlinClassMetadata` and ASM's `ClassReader`/`ClassWriter`/`ClassNode`/`AnnotationNode`, both only `implementation`-scoped transitive dependencies of `kettle-metadata-frontend` -- not visible on `kettle-consumer`'s test compile classpath without a direct dependency.
- **Fix:** Added `testImplementation(libs.kotlin.metadata.jvm)`, `testImplementation(libs.asm)`, `testImplementation(libs.asm.tree)`.
- **Files modified:** `kettle-consumer/build.gradle.kts`
- **Verification:** `./gradlew :kettle-consumer:test` compiles and passes; `./gradlew :kettle-consumer:checkConsumerPurity` still green (neither artifact matches the `gradle-*` denylist).
- **Committed in:** `f0ee759`

---

**Total deviations:** 2 auto-fixed (both Rule 3 -- blocking build-config fixes, no architectural changes, no denylist interaction)
**Impact on plan:** Necessary and minimal. The fixture TRIGGER itself changed (a scope decision, documented above and in `key-decisions`), but the plan's core deliverable -- a per-unit `try/catch(RuntimeException)` isolating one unit's emission failure -- is implemented exactly as originally specified in `36-01-PLAN.md` Task 3, unmodified.

## Issues Encountered

The BLOCKER documented in the prior session's SUMMARY (LENS-01 no longer reachable at emission time) is now
fully resolved via the re-scoped synthetic trigger described above. No other issues.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

**Ready for 36-02.** `ROBUST-01`'s per-unit isolation fix is implemented, proven against a real fixture and
the real production pipeline, and the full `kettle-consumer` + `kettle-testkit` suites are green with zero
regressions. `.planning/REQUIREMENTS.md` is untouched (`git status --porcelain .planning/REQUIREMENTS.md`
returns nothing) -- plan 36-02 is the one that ticks `ROBUST-01`.

The `injectDanglingTypeParameterBound` technique (forge a compiled unit's own `@kotlin.Metadata` annotation
via `kotlin-metadata-jvm`'s read/mutate/write round trip) is a reusable pattern for any future phase that
needs a real, still-emission-time-reachable `RuntimeException` trigger once a natural one has been closed off
by mapper-level hardening -- worth citing in `36-RESEARCH.md`-successor documents for Phases 37-41 if a
similar need arises there.

---
*Phase: 36-per-unit-derivation-robustness*
*Completed: 2026-09-12*

## Self-Check: PASSED

- FOUND: kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt
- FOUND: kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt (catch (e: RuntimeException) present)
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix-v1-lens01-superseded.txt
- FOUND: .planning/phases/36-per-unit-derivation-robustness/evidence/36-01-green-after-fix.txt
- FOUND: commit db00993 (Task 1)
- FOUND: commit f0ee759 (Task 2 re-scoped RED)
- FOUND: commit 5c4b0c6 (Task 3 GREEN)
