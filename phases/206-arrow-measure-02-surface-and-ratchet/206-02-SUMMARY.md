---
phase: 206-arrow-measure-02-surface-and-ratchet
plan: 02
subsystem: testkit
tags: [runtime-smoke, scala-caller, classtag, arrow, measurement]
requirements: [ARROW-02]
key-files:
  created:
    - kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/DerivedSurfaceSmoke.kt
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/DerivedSurfaceSmokeTest.kt
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/ReifiedClassTagSmokeTest.kt
    - kettle-testkit/src/surfaceFixture/kotlin/kettle/smoke/*.kt (7 fixture files)
  modified:
    - kettle-testkit/src/main/kotlin/halotukozak/kettle/testkit/DerivedSurfaceScalac.kt (quoteScalaName shared)
    - kettle-testkit/src/test/kotlin/halotukozak/kettle/testkit/consumer/ClassTagVariantScan.kt (signatures())
status: complete-pending-merge
---

# Phase 206 Plan 02: DerivedSurfaceSmoke Summary

PR https://github.com/halotukozak-com/kettle/pull/181 (branch `test/derived-surface-runtime-smoke`, open, not merged). Commits: 5823bdcbe (RED), 826ba0fa6 (helper), then the ClassTag test commit.

## What was built

- `DerivedSurfaceSmoke.representatives(jar, classpath)`: every package of a `.tasty` entry maps to its representative or null. Rule: facade/top-level function, then object function, then constructor of a public concrete non-generic top-level class; ties by member id. Ineligible: type parameters, context parameters, inline, overloaded name with same-shape sibling, any parameter outside the table. Parameter types are read from tasty-query (dealiased class full name, wildcard args via upper bound), so the table is by class name: scala.Int/Long/Boolean/Unit, java.lang.String, java.util.List/Set/Map (also kotlin.collections.*), scala.FunctionN and kotlin.jvm.functions.FunctionN via constant lambda whose result is itself in the table.
- `DerivedSurfaceSmoke.run(jar, classpath, workDir, runtimeClasspath, representatives, timeout)`: one generated `object SmokeMain` with one method per package (each catching Throwable), compiled `-Werror`; compile errors are attributed to a package by line and that package alone is `CompileFailed` (recompile without it); the rest run on an isolated loader. Sealed `Outcome`: Ok, Threw, Linkage (LinkageError or ClassCastException; an ExceptionInInitializerError is unwrapped to its cause, so a static initializer that throws is Threw), CompileFailed, NoCandidate. `SmokeReport.runtimeFailures` = Linkage, `scalacFailures` = CompileFailed. 5 minute default time-bound; a timeout is `Threw("timeout")` for all packages of the module.
- Fixture packages `kettle.smoke.{facade,objects,classes,lambda,throwing,linkage,none}` added to the existing surface fixture (all members referenceable, so the whole-surface scalac test still passes).

## Measured (fixture, local)

8 packages: Ok=6 (facade.addInts, objects.Tools.label, classes.Ledger ctor, lambda.applyAll with lambda + empty List/Set/Map, linkage.viaHelper, kettle.surface shout), NoCandidate=1 (kettle.smoke.none: only Counter-typed parameters), Threw=1 (throwing.failFast -> java.lang.IllegalStateException). With Helper.class removed from the run classpath: kettle.smoke.linkage -> Linkage(java.lang.NoClassDefFoundError), counted as a runtime failure. A deliberately wrong call is `CompileFailed("E008 Not Found Error")` for that package alone.

## The ClassTag variants

The fix commits (7bef58591 test, dfd6cd128 fix) name four refused variants at arrow-core 2.2.3: Either.catch, Raise.catch (two forms), Raise.recover. Since then the try/catch replay lets them be emitted. On the pinned 2.3.0 census jar five ClassTag variants are emitted (plus two Map.filterIsInstance variants, out of scope here); all five are in `ReifiedClassTagSmokeTest`, each called from a Scala caller on a real JVM with the executed value asserted:

1. `EitherKt$package$.catch(Either, Function2, ClassTag)` -> `arrow.core.catch[String, IllegalStateException, Int](left)(...)`, value `Either.Right(7)`.
2. `RaiseKt$package$.catch(Function0, Function1, ClassTag)` -> handled / fine / non-matching exception rethrown.
3. `RaiseKt$package$.catch(Function0, Function1, Function1, ClassTag)` (transform + handler).
4. `RaiseKt$package$.catch(Function1, Function2, ClassTag)` (curried Raise-block form, not in the fix commit's list; run through `arrow.core.raise.either`).
5. `RaiseKt$package$.recover(Function1, Function1, Function1, ClassTag)`.

All five pass; none throws, so no finding. A variant that is not emitted skips its test with a `refused:` reason (JUnit assumption), never fails.

## Deviations

- [Rule 3] Plan said to run against the commit before the fix only if the fix tests do not already show the throw; the fix commit's own test (7bef58591, "expose ... variants") shows it, so no pre-fix worktree was built.
- [Rule 1] Calling the curried Raise.catch form with a null Raise failed with a Kotlin parameter null check; the test uses `arrow.core.raise.either` to supply a real Raise.
- Overloaded names with same-shape siblings are ineligible rather than guessed (a package consisting only of them is NoCandidate).
- `quoteScalaName` was extracted (internal) from DerivedSurfaceScalac to share it.
- RED for the ClassTag tests is not meaningful (behaviour already fixed); RED for the helper was `Unresolved reference 'DerivedSurfaceSmoke'`.

## Not verified

- The timeout path (`Threw("timeout")`) has no test (a spinning fixture would burn a thread for the rest of the JVM).
- The helper has only run on the fixture, not on a full derived arrow-core jar (wiring into a measurement run is for a later plan: `representatives` + `run`).
- kotlin.collections.* and kotlin.Unit table names are untested guesses (the fixture's Kotlin List/Set/Map and function types derived to java.util.* and kotlin.jvm.functions.* names).

## Self-Check: PASSED
