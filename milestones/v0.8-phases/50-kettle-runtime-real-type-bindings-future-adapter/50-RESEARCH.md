# Phase 50: kettle-runtime — Real Type Bindings & Future Adapter - Research

**Researched:** 2026-09-24
**Domain:** First-ever Scala 3 Gradle module in an otherwise all-Kotlin multi-module repo; real Kotlin CPS
(`Continuation`/`COROUTINE_SUSPENDED`) JVM interop from Scala 3; `scala.concurrent.Future`/`Promise` adapter
design; cross-language (Scala-main / Kotlin-test) JUnit5 testing.
**Confidence:** HIGH — every claim below is either (a) this session's own direct reading of this repo's real
build files/source, (b) this session's own live WebFetch of the current official Gradle documentation and
release notes, (c) this session's own live Context7 query against the official Scala documentation, or (d)
Phase 49's own committed, re-runnable, real-`javap`/ASM-measured verdict (`49-VERDICT.md`). No claim below
rests on unverified training-data recall of Gradle/Scala mechanics.

## User Constraints (from CONTEXT.md)

### Locked Decisions

**Double-`resumeWith` policy** (from `50-CONTEXT.md`, captured 2026-09-24): log a warning on the second
`resumeWith` call (visible, not silent — consistent with this project's established "never silent, always a
located diagnostic" convention), but do NOT let the second call crash or propagate an exception into the
Kotlin-side caller's thread — the illegal-double-resume condition must be caught internally and converted to
a log line, never surfaced to whatever Kotlin coroutine-machinery thread triggered it. This keeps the adapter
safe (never crashes a caller it doesn't own) while staying honest about the anomaly (never silently drops it
either).

> **Research finding that changes how this locked policy is *implemented*, not what it decides:** CONTEXT.md's
> own framing anticipates catching an `IllegalStateException` thrown by `Promise.complete`/`.success`/
> `.failure`. A live Context7 query against the official Scala documentation (`/scala/docs.scala-lang`,
> `_overviews/core/futures.md` and SIP-14) confirms `scala.concurrent.Promise` has a second family of
> completion methods — `tryComplete`/`trySuccess`/`tryFailure` — that complete the promise **only if not
> already completed** and **return a `Boolean`, never throwing**, specifically as the documented alternative
> to the throwing `success`/`failure`/`complete` family. Using `trySuccess`/`tryFailure` satisfies the locked
> policy with **zero `try`/`catch`**: check the returned `Boolean`; if `false`, log the warning. This is
> strictly simpler and more idiomatic than catching an exception, and is already what `.planning/research/
> STACK.md`'s own draft sketch used (see Code Examples below) — this research confirms that choice against
> the official docs rather than assuming it.

### Claude's Discretion
All other implementation choices are at Claude's discretion — pure infrastructure/library-design phase,
matching Phase 44-49's own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable
outcome. No end-user-facing behavior yet (no derived facade exists to call into `kettle-runtime` until Phase
51+). Specifically at Claude's discretion:
- The exact Gradle wiring for the FIRST Scala-source module in this repo (all 10 existing modules are
  Kotlin — this is a genuine precedent break per Phase 49's own research findings). No existing module to
  copy from; this research works out the wiring from scratch (see Standard Stack / Architecture Patterns).
- Public API naming/shape for `kettle-runtime`'s `Continuation[T]` binding and `Future` adapter (method
  names, whether it's a standalone function vs. extension method, package name — expected to follow the
  existing `dev.kettle.*` convention).
- Internal structure/organization of the module beyond what SUSPEND-06/07 require.

### Deferred Ideas (OUT OF SCOPE)
- Auto-generated `Future`-returning convenience wrapper per derived suspend method (SUSPENDFUTURE-01) and
  configurable `ExecutionContext`/executor (SUSPENDCTX-01) — both already tracked as v2/P2 requirements in
  REQUIREMENTS.md, not this phase's scope (this phase builds the manually-invoked adapter only).
- Full `kotlinx-coroutines` primitives, `Flow`, suspend-lambda-as-parameter, Scala-implementing-Kotlin-
  suspend-interface — already explicitly out of this milestone's scope, not re-deferred here.
- Publishing `kettle-runtime` to a real artifact repository for external consumption — no requirement in
  this phase asks for it; the module only needs to build and test cleanly inside this repo's own Gradle
  build (ROADMAP SC1: "builds cleanly as part of the repo's own build").

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-06 | A new `kettle-runtime` module provides `Continuation[T]` bound to the real `kotlin.coroutines.Continuation` interface and `COROUTINE_SUSPENDED` bound to the real `kotlin.coroutines.intrinsics` sentinel — real, callable JVM types, not reimplementations | Ground truth 2 (STACK.md, real `javap`-decompiled signatures) + Phase 49's `49-VERDICT.md` SC2 (the exact real accessor call form and its access-control asymmetry) give the exact, load-bearing facts; Code Examples below give a ready-to-use Scala 3 binding built directly on them |
| SUSPEND-07 | `kettle-runtime` provides a `Future`-based adapter that drives a raw CPS call to completion: correctly distinguishes "did not suspend" (real value) and "did suspend, resumed later" (`COROUTINE_SUSPENDED` sentinel, reference-identity check) paths, and correctly propagates failure on BOTH the synchronous-throw path and the `resumeWith(Result.failure(...))`-after-suspension path | Ground truth 2's `resumeWith(Object)` raw-erasure contract + `kotlin.Result$Failure`'s real shape; PITFALLS.md Pitfall 6 (the async-failure path is the one this project's own history says gets under-tested); Code Examples below give the full three-outcome adapter plus a real Kotlin suspend fixture to drive it against |

## Summary

`kettle-runtime` is architecturally simple (three small Scala 3 files: a `Continuation[T]` type alias, a
`CoroutineSuspended` sentinel binding, and a `FutureContinuation[T]` adapter) but is infrastructurally novel:
it is the first Scala-source Gradle module in a ten-module, all-Kotlin repo. This research resolves the two
real unknowns that matter for planning — **how to build it** and **how to test it** — using two pieces of
hard evidence this session gathered directly: (1) a live-fetched confirmation that Gradle's own built-in
`scala` plugin has shipped a `scalaVersion` extension property (introduced in Gradle 8.13; this repo runs
Gradle 9.6.1, well past that floor) that auto-resolves the full Scala 3 toolchain from a single version
string, no manual compiler-bridge wiring needed; and (2) this repo's own **already-proven, already-shipped**
precedent for driving a real Scala 3 compiler and a real pinned Kotlin compiler entirely from Kotlin/Gradle
code with zero sbt/Mill/external build tool involvement — `kettle-testkit`'s `ScalaOracle` (real
`dotty.tools.dotc.Driver`, isolated `URLClassLoader`, reflective invocation) and `kettle-compiler-plugin`'s
`kctfork`-based in-process kotlinc (`dev.zacsweers.kctfork:core`, already pinned in `libs.versions.toml`).

**Primary recommendation:** Apply Gradle's built-in `id("scala")` plugin to a new `kettle-runtime` module
with `scala { scalaVersion = kettleScalaLtsVersion }` (pin to the LTS floor `3.3.8`, matching Kettle's own
emitted-TASTY floor) for the hand-written `src/main/scala` sources; co-apply `org.jetbrains.kotlin.jvm`
*only* for `src/test/kotlin`, where JUnit5 tests use the already-pinned `kctfork:core` to compile a tiny,
self-contained, plain (no Kettle plugin attached) Kotlin `suspend fun` fixture in-process and drive
`kettle-runtime`'s own compiled Scala classes against it — proving all three real CPS outcomes with real
bytecode, entirely inside one module, with zero new external test-framework dependency and zero dependency on
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`.

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|---------------|
| Gradle built-in `scala` plugin (`id("scala")`) | bundled with Gradle 9.6.1 (this repo's pinned wrapper) | Compiles `kettle-runtime`'s hand-written `src/main/scala` | Gradle-native, zero extra plugin-portal dependency, and its `scalaVersion` extension property (incubating, shipped Gradle 8.13+) auto-resolves the entire Scala 3 toolchain from one version string — verified live against the current official Gradle user guide and the 8.13 release notes, not assumed |
| `org.scala-lang:scala3-library_3` | **3.3.8** (`kettleScalaLtsVersion`, `gradle.properties`) | Scala 3 standard library `kettle-runtime` links against (`Future`/`Promise`/`ExecutionContext`) | Pin to this repo's OWN existing LTS-floor property, not a new version string — matches `TastyVersionTarget`'s already-shipped decision to target TASTY 28.3-0 (the 3.3.8 floor), so a `kettle-runtime` jar compiled at the LTS floor stays usable by every Scala 3 consumer on either matrix leg (3.3.8 or 3.9.0) |
| `org.jetbrains.kotlin:kotlin-stdlib` | **2.4.0** (`kettleKotlinVersion`, `gradle.properties`) | `kettle-runtime`'s ONLY real production dependency — source of `kotlin.coroutines.Continuation`/`kotlin.coroutines.intrinsics.IntrinsicsKt` | Already the project's single Kotlin-version knob; reuse it exactly as every other module does (`(findProperty("kotlinVersion") as String?) ?: (findProperty("kettleKotlinVersion") as String?) ?: error(...)`) |

### Supporting (test-only)

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin.jvm` Gradle plugin | `kettleKotlinVersion` (settings.gradle.kts `pluginManagement`) | Co-applied to `kettle-runtime` for `src/test/kotlin` ONLY — the JUnit5 test driver files themselves | Every existing module already applies this identically; `kettle-runtime`'s `src/main/kotlin` stays empty (zero Kotlin production sources — the module's shipped jar is 100% Scala-compiled classes) |
| `dev.zacsweers.kctfork:core` (`libs.kctfork.core`) | 0.13.0 (already pinned) | Compiles a tiny, self-contained, PLAIN (no Kettle plugin attached) Kotlin `suspend fun` fixture **in-process, at test-run time**, from an inline source string | Already this repo's own established mechanism for real-kotlinc-driven tests (`kettle-compiler-plugin`'s `KettleCompilation.kt`); reuse the identical recipe minus the Kettle-specific `compilerPluginRegistrars`/`commandLineProcessors` (kettle-runtime's fixture needs PLAIN kotlinc, nothing Kettle-specific attached, mirroring kettle-testkit's own fixture philosophy: "NO dev.kettle here, ever") |
| `org.jetbrains.kotlin:kotlin-compiler` | `kettleKotlinVersion` | kctfork's in-process compile needs a real `kotlin-compiler` jar on the test classpath (`inheritClassPath = true` relies on it being resolvable) | `testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion")` — identical line already used by `kettle-compiler-plugin/build.gradle.kts` |
| `org.junit.jupiter:junit-jupiter` / `org.junit.platform:junit-platform-launcher` | 5.14.4 / 1.14.4 (`libs.junit.jupiter` / `libs.junit.platform.launcher`, already pinned) | This repo's universal test framework, applied unchanged | JUnit5 Jupiter's `@Test` discovery is pure-annotation/reflection based and has no Java-specific bytecode requirement Scala 3's compiler doesn't already satisfy (public class, public no-arg constructor for a parameterless test class) — no new test framework needed for Scala test classes either, if the module chooses to also write any `src/test/scala` tests (see Architecture Patterns) |

### Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|--------------|-------------|---------------------------|
| Gradle's built-in `scala` plugin + `scalaVersion` extension | A hand-rolled hybrid `ScalaCompile`/reflection task mirroring `ScalaOracle`'s raw `dotty.tools.dotc.Driver` invocation, used to compile `src/main/scala` as a real Gradle task (not just test fixtures) | Only if the `scala` plugin's `scalaVersion` incubating property is measured (Wave 0 spike) to NOT correctly resolve/link the Scala 3 toolchain in this repo's exact Gradle 9.6.1 + configuration-cache + Kotlin-multi-module setup — a real, plausible risk precisely because the property is still "incubating" and this is the first time this repo has ever compiled Scala *production* sources (as opposed to `ScalaOracle`'s in-process, test-only, fixture-string compilation). If it fails, `ScalaOracle`'s own pattern (resolve `scala3-compiler_3`+`scala3-library_3` as a plain resolvable configuration, invoke `dotty.tools.dotc.Driver` reflectively from a custom Gradle task, write `.class` output to a dir feeding a normal `Jar` task) is a proven fallback already exercised successfully in THIS exact repo for THIS exact Scala version pin |
| `kctfork` in-process compile for the Kotlin suspend fixture (inline source string, no separate Gradle sourceSet) | A separate Gradle `SourceSet` (mirroring `kettle-testkit`'s `toyFixture`/`coreFixture`/... pattern: real `.kt` files on disk, compiled by the ordinary Kotlin Gradle Plugin into a packaged fixture jar) | Only if the fixture needs to be reused across multiple test classes/modules, or needs IDE-navigable `.kt` files rather than inline strings — for Phase 50's narrow need (2-4 small suspend functions used by this module's own tests only), the inline-string/kctfork route is simpler, matches `kettle-compiler-plugin`'s own precedent exactly, and avoids adding a second Gradle sourceSet + Jar task + wiring to a brand-new module on its first day |
| Tests written in Kotlin (`src/test/kotlin`), calling both the compiled Scala main classes AND the kctfork-compiled Kotlin fixture reflectively | Tests written in Scala (`src/test/scala`), using JUnit5 directly against Scala test classes | Kotlin is recommended specifically because `kctfork`'s own configuration API (`KotlinCompilation().apply { ... }`) is an idiomatic Kotlin builder (named/default parameters, property-assignment DSL) — trivial to drive from Kotlin, needlessly awkward to drive from hand-written Scala (exactly the kind of Kotlin-API ergonomics friction Kettle itself exists to bridge for END USERS, not something to self-inflict on its own test suite). If a future phase wants Scala-native tests for `kettle-runtime`, JUnit5 does work fine from Scala 3 (no blocker), but Phase 50 doesn't need that trade-off |

**Installation (add to `settings.gradle.kts`'s `include(...)` block):**
```kotlin
include(
    "kettle-util",
    "kettle-model",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-metadata-frontend",
    "kettle-compiler-plugin",
    "kettle-consumer",
    "kettle-consumer-support",
    "kettle-gradle-plugin",
    "kettle-testkit",
    "kettle-runtime",   // NEW — first Scala-source module
)
```

**Version verification (this session, live):**
- `kettleScalaLtsVersion=3.3.8` / `kettleScalaLatestVersion=3.9.0` — read directly from this repo's own
  `gradle.properties` (2026-09-24), not assumed.
- `kettleKotlinVersion=2.4.0` — read directly from this repo's own `gradle.properties` (2026-09-24).
- `kctfork = "0.13.0"`, `junit = "5.14.4"`, `junitPlatform = "1.14.4"` — read directly from this repo's own
  `gradle/libs.versions.toml` (2026-09-24).
- Gradle `9.6.1` — read directly from `gradle/wrapper/gradle-wrapper.properties` and confirmed via
  `./gradlew --version` (2026-09-24) — well past the Gradle 8.13 floor the `scalaVersion` property needs
  (confirmed via live WebFetch of the official 8.13 release notes, 2026-09-24).

## Architecture Patterns

### Recommended Project Structure
```
kettle-runtime/
├── build.gradle.kts                          # scala plugin (main) + kotlin.jvm plugin (test only)
├── src/
│   ├── main/scala/dev/kettle/runtime/
│   │   ├── Continuation.scala                 # type alias to the REAL kotlin.coroutines.Continuation
│   │   ├── CoroutineSuspended.scala            # opaque sentinel bound to the REAL singleton
│   │   └── FutureContinuation.scala            # the Future/Promise adapter (SUSPEND-07)
│   └── test/kotlin/dev/kettle/runtime/
│       ├── CoroutineSuspendedIdentityTest.kt   # SC2: eq regression test
│       ├── FutureContinuationOutcomesTest.kt   # SC3: sync success / sync throw / async failure
│       ├── DoubleResumeWithTest.kt             # SC4: deliberate double-resumeWith
│       └── support/
│           └── PlainKotlinCompiler.kt          # thin kctfork wrapper, NO Kettle plugin attached
```

### Pattern 1: Gradle-native Scala 3 module via the `scalaVersion` extension property
**What:** Apply `id("scala")` and set `scala { scalaVersion = <version> }` instead of manually declaring
`scala3-compiler_3`/`scala3-library_3`/compiler-bridge coordinates.
**When to use:** Any NEW Scala-source Gradle module on Gradle 8.13+ (this repo is on 9.6.1). This is the
single cleanest way to get real incremental `scalac` compilation, IDE support, and a normal `Jar` task, for
a module whose sources are genuinely maintained as `.scala` files (as opposed to `kettle-testkit`'s
`ScalaOracle`, which compiles throwaway ephemeral Scala fixture STRINGS at test-run time and has no need for
incremental compilation, IDE navigation, or a shipped jar).
**Example (this session's live WebFetch of the current official Gradle user guide):**
```kotlin
// kettle-runtime/build.gradle.kts
plugins {
    scala
    id("org.jetbrains.kotlin.jvm") // test sourceSet only — see Pattern 2
}

val scalaVersion: String = (findProperty("scalaTestVersion") as String?)
    ?: (findProperty("kettleScalaLtsVersion") as String?)
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")
// NOTE: kettle-runtime pins the LTS floor by default (not kettleScalaLatestVersion, unlike the test-matrix
// oracle modules) — this is a PRODUCTION artifact meant to be usable by the widest range of real consumers,
// mirroring TastyVersionTarget's own 28.3-0 (3.3.8-floor) decision. -PscalaTestVersion still overrides it so
// CI can also build/test kettle-runtime on the 3.9.0 leg without a second property.

scala {
    scalaVersion = scalaVersion // Gradle 8.13+ incubating property — auto-resolves the Scala 3 toolchain
}

val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion") // ONLY real production dependency

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion")
    testImplementation(libs.kctfork.core)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test { useJUnitPlatform() }
```
**Verification needed before locking this in (Wave 0):** the `scalaVersion` property is Gradle-incubating
and this is the first time this repo has ever compiled Scala PRODUCTION sources with a real Gradle task
(as opposed to `ScalaOracle`'s in-process test-only compilation) — a one-file smoke build
(`object Ping { def pong(): String = "pong" }` compiled + a trivial JUnit5 Kotlin test calling it
reflectively or via a direct `import`) should run green under `./gradlew :kettle-runtime:build` BEFORE any
real `Continuation`/`CoroutineSuspended` code is written, consistent with this project's own "measured, not
assumed" discipline for every other first-of-kind construct (A1, VALCLASS-01, GENINFER-01, ...). If it fails,
fall back to the `ScalaOracle`-style reflective-`dotc.Driver` custom task (Alternatives Considered above).

### Pattern 2: Co-applying the Kotlin Gradle Plugin for test-only cross-language proof
**What:** `kettle-runtime`'s `src/main/kotlin` stays empty (zero Kotlin production sources); the Kotlin
Gradle Plugin is applied ONLY so `src/test/kotlin` can host JUnit5 test classes that (a) directly `import
dev.kettle.runtime.*` — ordinary same-module Gradle `SourceSet` wiring already makes `test.compileClasspath`
extend `main.output` regardless of which language plugin produced `main`'s output, so this needs zero special
configuration — and (b) use `kctfork` to compile a real, plain Kotlin `suspend fun` fixture in-process.
**When to use:** Exactly this situation — a module whose PRODUCTION code is one JVM language but whose tests
need to drive real compiled bytecode of a DIFFERENT JVM language. No other module in this repo has needed
this before (`kettle-testkit` is the closest precedent: Kotlin-language module whose tests drive real Scala
via `ScalaOracle`, i.e. the mirror image of this pattern).
**Example (mirrors `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`,
minus the Kettle-specific plugin registrar):**
```kotlin
// kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/PlainKotlinCompiler.kt
package dev.kettle.runtime.support

import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import java.io.File

/** Compiles a plain Kotlin fixture in-process — NO Kettle plugin attached, matching kettle-testkit's own
  * fixture philosophy ("NO dev.kettle here, ever"). Real pinned kotlinc, real .class output. */
object PlainKotlinCompiler {
    fun compile(vararg sources: Pair<String, String>): JvmCompilationResult =
        KotlinCompilation().apply {
            this.sources = sources.map { (name, text) -> SourceFile.kotlin(name, text) }
            inheritClassPath = true
        }.compile()
}
```

### Pattern 3: The real `Continuation`/`COROUTINE_SUSPENDED`/`Future`-adapter bindings

Ground truth (STACK.md's real `javap`-decompiled `kotlin-stdlib-2.4.0.jar` signatures, and Phase 49's own
`49-VERDICT.md`, which is the load-bearing measurement — re-verify against `49-VERDICT.md`, not STACK.md,
per `50-CONTEXT.md`'s own canonical_refs instruction):

- `kotlin.coroutines.Continuation<T>` is a real public interface: `getContext(): CoroutineContext` and
  `resumeWith(Object): Unit` (raw `Object` parameter — `kotlin.Result<T>` is an inline value class that
  erases to bare `Object` at every call boundary; a caller receives EITHER the real success value `T` bare,
  OR a real `kotlin.Result$Failure` instance wrapping `public final Throwable exception`).
- `COROUTINE_SUSPENDED`'s real, and ONLY correct, JVM access path — quoting `49-VERDICT.md` SC2 verbatim,
  since this is this project's OWN re-measured fact, not a different session's draft:
  `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()` (descriptor `()Ljava/lang/Object;`),
  a normal `invokestatic` against the PUBLIC facade `IntrinsicsKt`. The method is REALLY declared on the
  package-private `IntrinsicsKt__IntrinsicsKt`, which `IntrinsicsKt` inherits — plain
  `Class.getMethod(...).invoke(null)` throws `IllegalAccessException`, but ordinary compiled Scala/Java
  `invokestatic` bytecode against `IntrinsicsKt.getCOROUTINE_SUSPENDED()` (which is exactly what `scalac`
  emits for an ordinary static-method call in source) resolves and works with no `setAccessible` needed —
  this access-control asymmetry only bites REFLECTIVE callers, not normal compiled call sites, so
  `kettle-runtime`'s hand-written Scala source can call it as an utterly ordinary static method.
- `kotlin.coroutines.EmptyCoroutineContext.INSTANCE` is the correct, honest `getContext()` value for a
  Level-1 adapter (no dispatcher/interceptor semantics in scope).

```scala
// kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala
package dev.kettle.runtime

/** The real kotlin.coroutines.Continuation interface, re-exported under kettle-runtime's own package for a
  * shorter, dev.kettle.*-consistent import path. NOT a reimplementation — a plain type alias to the real
  * kotlin-stdlib interface (SUSPEND-06). */
type Continuation[T] = kotlin.coroutines.Continuation[T]

// kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala
package dev.kettle.runtime

import kotlin.coroutines.intrinsics.IntrinsicsKt

/** The real COROUTINE_SUSPENDED sentinel has no nominal JVM type of its own (49-VERDICT.md SC2: its
  * accessor returns plain Object). kettle-runtime supplies an opaque Scala type so a derived union return
  * type `T | CoroutineSuspended` is genuinely checkable, not a bare `T | Any`. */
opaque type CoroutineSuspended = AnyRef

object CoroutineSuspended:
  /** The REAL singleton, reached via the exact call form 49-VERDICT.md measured — an ordinary compiled
    * static call, not reflection, so the IntrinsicsKt__IntrinsicsKt access-control asymmetry never applies
    * here. */
  val instance: CoroutineSuspended =
    IntrinsicsKt.getCOROUTINE_SUSPENDED().asInstanceOf[CoroutineSuspended]

  /** Reference-identity (eq) check — the ONLY correct comparison per Ground truth 2 / Pitfall 7. */
  def unapply(x: Any): Boolean =
    x.asInstanceOf[AnyRef] eq instance.asInstanceOf[AnyRef]

// kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala
package dev.kettle.runtime

import kotlin.Result
import kotlin.coroutines.{CoroutineContext, EmptyCoroutineContext}
import scala.concurrent.{Future, Promise}

/** Adapts the raw Kotlin CPS protocol into a scala.concurrent.Future (SUSPEND-07). Implements the REAL
  * kotlin.coroutines.Continuation interface directly — a genuine JVM interface implementation, not a
  * wrapper type the emitter needs special knowledge of. */
final class FutureContinuation[T] extends Continuation[T]:
  private val promise = Promise[T]()

  /** The caller's own handle on the eventual result — completed either synchronously (by the caller,
    * see callSuspend below) or later by resumeWith. */
  def future: Future[T] = promise.future

  override def getContext(): CoroutineContext = EmptyCoroutineContext.INSTANCE

  /** Handles BOTH real resumeWith outcomes — synchronous-success-later and the async-failure path this
    * project's own Pitfall 6 flags as the one most likely to be under-tested. Uses the `try*` Promise
    * family (trySuccess/tryFailure), which returns Boolean and NEVER throws (Context7-verified against
    * the official Scala docs, 2026-09-24) — this satisfies the locked double-resumeWith policy with no
    * try/catch: a `false` return means "already completed," logged, never propagated. */
  override def resumeWith(result: Any): Unit =
    val completed = result match
      case failure: Result.Failure => promise.tryFailure(failure.exception)
      case success                 => promise.trySuccess(success.asInstanceOf[T])
    if !completed then
      // Locked policy (50-CONTEXT.md): visible, not silent — but never propagated to the caller's thread.
      System.err.println(
        s"[kettle-runtime] resumeWith called on an already-completed FutureContinuation " +
          s"(ignored; the Kotlin coroutine contract forbids this but does not enforce it at the type level)",
      )

object FutureContinuation:
  /** The ergonomic entry point: invokes a raw CPS-shaped call [f] (as a derived Scala facade forwards it),
    * distinguishing the "did not suspend" fast path (SC3's synchronous-success/synchronous-throw outcomes)
    * from the "did suspend" path (CoroutineSuspended sentinel — resumeWith completes the Future later). */
  def callSuspend[T](f: Continuation[T] => (T | CoroutineSuspended)): Future[T] =
    val cont = new FutureContinuation[T]
    try
      f(cont) match
        case CoroutineSuspended() => () // real suspension — cont.future resolves later via resumeWith
        case value                => cont.promise.trySuccess(value.asInstanceOf[T])
      cont.future
    catch
      case t: Throwable => Future.failed(t) // the synchronous-throw outcome (SC3's third case)
```

### Pattern 4: A real, minimal Kotlin suspend fixture to drive the adapter against (not a mock)

Mirrors Phase 49's own `SuspendAbiGroundTruthTest.kt` fixture style (`kotlin.coroutines.suspendCoroutine`,
stdlib-only, no `kotlinx-coroutines` dependency — matching SUSPEND-08's own eventual stdlib-only constraint).
This fixture is compiled in-process by `PlainKotlinCompiler` (Pattern 2) inside `kettle-runtime`'s own tests
— it needs NO Kettle plugin, NO derived facade, NO mapper/emitter, only plain pinned kotlinc:

```kotlin
// Compiled in-process via kctfork inside a kettle-runtime test — NOT a checked-in .kt file, an inline
// source string (mirroring KettleCompilation's own recipe).
package kettle.suspendfixture

// Outcome 1: synchronous success — never actually suspends.
suspend fun syncSuccess(x: Int): Int = x + 1

// Outcome 2: synchronous throw — before any suspension point.
suspend fun syncThrow(): Int = throw IllegalStateException("boom")

// Outcome 3a: genuinely suspends, resumed with success later (from a background thread).
suspend fun asyncSuccess(x: Int): Int = kotlin.coroutines.suspendCoroutine { cont ->
    Thread {
        Thread.sleep(20)
        cont.resumeWith(Result.success(x * 2))
    }.start()
}

// Outcome 3b (SC3's third, most-often-under-tested outcome — Pitfall 6): genuinely suspends, resumed with
// FAILURE later, from a background thread.
suspend fun asyncFailure(): Int = kotlin.coroutines.suspendCoroutine { cont ->
    Thread {
        Thread.sleep(20)
        cont.resumeWith(Result.failure(RuntimeException("async boom")))
    }.start()
}
```

Each `suspend fun` above compiles (per Phase 49's own `SC1` verdict, byte-identical regardless of whether it
actually suspends) to `(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`. A JUnit5 Kotlin test loads
the compiled fixture class in an isolated `URLClassLoader` (mirroring `ScalaOracle.invokeObjectMethod`'s own
pattern) and calls the real static method with a `dev.kettle.runtime.FutureContinuation` instance as the
trailing `Continuation` argument via reflection — exercising `FutureContinuation.callSuspend` (or the raw
`Continuation` interface directly) against genuinely compiled Kotlin CPS bytecode, not a hand-simulated
stand-in.

### Anti-Patterns to Avoid
- **Reimplementing `COROUTINE_SUSPENDED` as a fresh Scala value:** breaks reference identity against what
  real compiled suspend functions actually return (Pitfall 7). Must bind the real singleton via the real
  accessor, as shown above.
- **Typing `resumeWith` as `resumeWith(result: kotlin.Result[T]): Unit`:** does not match the real erased
  interface method (`(Ljava/lang/Object;)V`) — `kotlin.Result<T>` is an inline value class, invisible at the
  JVM boundary. Must be `resumeWith(result: Any): Unit` with a `Result.Failure` pattern match, as shown.
- **Using `Promise.success`/`.failure`/`.complete` for the double-resumeWith path:** throws
  `IllegalStateException` on an already-completed promise, requiring a `try`/`catch` to satisfy the locked
  policy. Use `trySuccess`/`tryFailure` instead (Boolean return, never throws) — simpler and equally correct.
- **Testing only the "suspends and succeeds later" path:** this project's own Pitfall 6 names the async
  FAILURE path (`resumeWith(Result.failure(...))` on a different thread) as the one most likely to be
  under-tested. `asyncFailure` in Pattern 4 exists specifically to close that gap for this phase.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Driving a real Scala 3 compiler from Gradle | A bespoke `ProcessBuilder`/`JavaExec` invocation of `scalac` | Gradle's built-in `scala` plugin + `scalaVersion` extension property (Pattern 1) | This is now a first-class, officially documented Gradle mechanism (Gradle 8.13+) — no reason to hand-roll what Gradle ships, unless the Wave-0 spike (Pattern 1) proves it doesn't work for this repo's exact setup, in which case fall back to this repo's OWN already-proven `ScalaOracle` pattern, not a fresh invention |
| Driving a real pinned kotlinc from a JVM test, in-process | A raw `ProcessBuilder` invoking the kotlinc CLI, or a fresh reflection-based `K2JVMCompiler` driver | `kctfork:core` (already pinned, `libs.kctfork.core`) | This project already solved this exact problem for `kettle-compiler-plugin`'s own tests; reuse the identical dependency and recipe rather than re-inventing a second in-process-kotlinc mechanism |
| Detecting "was this promise already completed" for the double-resumeWith policy | A manual `AtomicBoolean`/synchronized flag guarding `Promise.success`/`.failure` calls | `Promise.trySuccess`/`.tryFailure` (Boolean return, no exception, no manual guard needed) | `scala.concurrent.Promise` already solves exactly this race-free, thread-safe "complete-once" problem — Context7-verified against the official Scala docs; a hand-rolled guard would be redundant AND could introduce its own race |
| Cross-language JVM class loading/reflection glue | A fresh reflection helper from scratch | Mirror `ScalaOracle.invokeObjectMethod`'s existing pattern (isolated `URLClassLoader`, reflective static-method/module invocation) | Already proven correct in this exact repo for the mirror-image case (Kotlin driving compiled Scala); the same shape (compiled-classes-in-a-dir + isolated loader + reflective invoke) applies unchanged to Kotlin-compiled fixture classes |

**Key insight:** every piece of infrastructure this phase needs (real-Scala-compilation, real-kotlinc-
compilation, cross-language reflective invocation, race-free single-completion state) already has a
proven, in-repo or official-vendor answer. The only genuinely NEW work is the ~60 lines of hand-written
`Continuation`/`CoroutineSuspended`/`FutureContinuation` Scala source itself.

## Common Pitfalls

(Full detail already captured in `.planning/research/PITFALLS.md` Pitfalls 6, 7, 8 — summarized here with
this phase's own concrete mitigation.)

### Pitfall: async-failure path under-tested
**What goes wrong:** A `kettle-runtime` test suite with only "suspends and succeeds later" and "returns
synchronously" cases, no "suspends and FAILS later" case.
**How to avoid:** Pattern 4's `asyncFailure` fixture exists specifically for this — a dedicated test must
assert the resulting `Future` fails with the real thrown `Throwable`, delivered from a background thread.
**Phase to address:** This phase (`kettle-runtime` implementation).

### Pitfall: sentinel re-implemented instead of bound
**What goes wrong:** Defining a fresh Scala `case object`/marker for `CoroutineSuspended` instead of binding
the real Kotlin singleton — compiles and even passes a same-JVM unit test that never exercises real compiled
suspend bytecode, but silently fails to recognize a REAL suspension.
**How to avoid:** Pattern 3's `CoroutineSuspended.instance` binds `IntrinsicsKt.getCOROUTINE_SUSPENDED()`
directly; the reference-identity (`eq`) regression test (ROADMAP SC2) is the permanent guard.
**Phase to address:** This phase.

### Pitfall: double-resumeWith crashes a background thread
**What goes wrong:** A misbehaving suspend function (or an intentional test double) calls `resumeWith`
twice; if the bridge is backed by `Promise.success`/`.failure`, the second call throws
`IllegalStateException` **on whatever thread the callee chose**, which the calling Scala code has no
visibility into or control over.
**How to avoid:** `trySuccess`/`tryFailure` (Pattern 3) — never throws, by construction. A deliberate,
committed test calling `resumeWith` twice (once success, once failure, in either order) and asserting no
exception escapes AND the log line appears is ROADMAP SC4's own acceptance bar.
**Phase to address:** This phase.

### Pitfall: forgetting `resumeWith`'s raw-`Object` erasure
**What goes wrong:** Typing the override as `resumeWith(result: kotlin.Result[T]): Unit` — this does not
override the real interface method at the JVM level (wrong erased descriptor) and will fail to link/verify
against real compiled Kotlin CPS bytecode, even though it compiles fine against `kettle-runtime`'s own
in-module test.
**How to avoid:** `resumeWith(result: Any): Unit`, `Result.Failure` pattern match, exactly as Pattern 3 shows
— this fact came from Ground truth 2's real `javap` decompilation of `kotlin/Result.class`, not assumption.
**Phase to address:** This phase.

## Code Examples

See Architecture Patterns 1-4 above for the full, ready-to-use build wiring and Scala 3 source. No additional
snippets are needed beyond those — this phase's surface area is small and every example above is a complete,
directly usable unit (not a fragment), grounded in this session's own live verification.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|---------------|-------------------|----------------|--------|
| Gradle Scala plugin requiring a manually-compiled/pinned "compiler bridge" jar per Scala version | A single `scala { scalaVersion = "3.x" }` property that auto-resolves the full toolchain (compiler + bridge) from Maven Central | Gradle 8.13 (per this session's live WebFetch of the 8.13 release notes) | Removes the historical friction that made "just use the Gradle Scala plugin for Scala 3" a real question mark as recently as a few years ago — this repo's Gradle 9.6.1 is well past that floor, so the modern, simpler path is available and should be tried first (Wave 0 spike) rather than defaulting straight to the more defensive `ScalaOracle`-style manual toolchain assembly |

**Deprecated/outdated:** Nothing in this phase's own scope is deprecated — this is new construction, not a
migration.

## Open Questions

1. **Does the `scala { scalaVersion = ... }` incubating property fully work in THIS repo's exact Gradle 9.6.1
   + configuration-cache + multi-module setup, with zero manual compiler-bridge/`scalaCompilerPlugins`
   wiring?**
   - What we know: the mechanism is real, officially documented, and shipped since Gradle 8.13 (confirmed via
     live WebFetch of current docs and the 8.13 release notes). It is explicitly marked "incubating."
   - What's unclear: this session did not run a live build against it (no build execution was performed as
     part of research) — it has not been measured in THIS repo, only confirmed to exist and be documented as
     intended for exactly this use case.
   - Recommendation: the phase's Wave 0 should be exactly the one-file smoke-build spike named in Pattern 1
     before writing any real `Continuation`/`CoroutineSuspended` source — this project's own "measured, not
     assumed" discipline applies directly here, and a fallback (the `ScalaOracle`-style manual toolchain
     assembly, already proven in this exact repo) is fully specified above if the spike fails.

2. **Does co-applying `id("scala")` and `id("org.jetbrains.kotlin.jvm")` in one module (main = Scala, test =
   Kotlin) produce any Gradle task-graph surprise (e.g. `compileTestKotlin` not correctly depending on
   `compileScala`'s output being present first) under this repo's configuration-cache-on setup?**
   - What we know: both plugins build on the same underlying `java-base`/`jvm-ecosystem` `SourceSet`
     conventions (`main.output` feeding `test.compileClasspath`/`.runtimeClasspath`), which is
     plugin-producer-agnostic by design — this is standard, well-established Gradle JVM-plugin behavior, not
     Scala- or Kotlin-plugin-specific.
   - What's unclear: no OTHER module in this repo has ever co-applied two JVM-language plugins before,
     so there is no in-repo precedent to point to for "this exact combination, this exact Gradle version,
     configuration-cache on."
   - Recommendation: fold this into the same Wave 0 smoke-build spike (Pattern 1's spike should include a
     trivial `src/test/kotlin` file importing the Scala-compiled `Ping` object, run under
     `./gradlew :kettle-runtime:test` with the configuration cache enabled) rather than treating it as a
     separate risk — one spike settles both Open Questions together.

3. **Package name: `dev.kettle.runtime` vs `kettle.runtime`?**
   - What we know: every real, currently-shipping module in this repo uses the `dev.kettle.*` root package
     (`dev.kettle.model`, `dev.kettle.mapper`, `dev.kettle.emitter`, `dev.kettle.metadata`, `dev.kettle.plugin`,
     `dev.kettle.testkit`, `dev.kettle.consumer`, `dev.kettle.util`) — confirmed by directly reading every
     module's real source in this and prior research passes. `50-CONTEXT.md`'s own "Claude's Discretion"
     section states the naming is "expected to follow the existing `dev.kettle.*` convention." The illustrative
     sketches in `.planning/research/STACK.md`/`ARCHITECTURE.md` (a different, earlier session) used the
     shorter `kettle.runtime` — an inconsistency with the rest of the repo's own real convention, not a
     deliberate decision.
   - What's unclear: nothing — this is a straightforward naming call, not a genuine open technical question.
   - Recommendation: use `dev.kettle.runtime` (matching this repo's own real, universal convention), NOT the
     `kettle.runtime` package name shown in the two prior sessions' STACK.md/ARCHITECTURE.md sketches. This
     research's own Code Examples above already use `dev.kettle.runtime`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 Jupiter 5.14.4 (`libs.junit.jupiter`, already pinned project-wide) |
| Config file | none dedicated — `tasks.test { useJUnitPlatform() }` in the new `kettle-runtime/build.gradle.kts` (mirrors every other module's own `build.gradle.kts` `tasks.test` block) |
| Quick run command | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.*"` |
| Full suite command | `./gradlew :kettle-runtime:test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|---------------|
| SUSPEND-06 (SC1) | New `kettle-runtime` module builds cleanly, zero `kotlinx-coroutines-core` on any classpath | build | `./gradlew :kettle-runtime:build` (+ a `dependencies --configuration compileClasspath` grep asserting no `kotlinx-coroutines-core` entry, mirroring this repo's own existing INFRA-04-style negative-dependency checks in CI) | ❌ Wave 0 |
| SUSPEND-06 (SC2) | `Continuation[T]`/`CoroutineSuspended` bound to the REAL types; `eq` regression test against `IntrinsicsKt.getCOROUTINE_SUSPENDED()` passes | unit | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.CoroutineSuspendedIdentityTest"` | ❌ Wave 0 |
| SUSPEND-07 (SC3) | `Future` adapter resolves sync success, sync throw, and async failure (resumeWith(Result.failure(...)) on a different thread), each with its own dedicated test, against a REAL compiled Kotlin suspend fixture (Pattern 4) | unit (real-bytecode-backed) | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.FutureContinuationOutcomesTest"` | ❌ Wave 0 |
| SUSPEND-07 (SC4) | Deliberate double-`resumeWith` test exercises the locked log-and-swallow policy, no exception escapes | unit | `./gradlew :kettle-runtime:test --tests "dev.kettle.runtime.DoubleResumeWithTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** targeted `--tests` run for the file(s) touched (quick run command above).
- **Per wave merge:** `./gradlew :kettle-runtime:test` (full module suite — small, fast, no reason to sample).
- **Phase gate:** full module suite green, plus a `./gradlew :kettle-runtime:build` clean-build proof (SC1),
  before `/gsd:verify-work`. This phase's own blanket-gate footprint is tiny (one new module, no changes to
  any existing module) — no need to run the repo-wide both-legs blanket gate for Phase 50 itself, though
  `settings.gradle.kts`'s new `include("kettle-runtime")` line means the NEXT full blanket-gate run (whenever
  it next happens) will pick the new module up automatically via the existing `kettle-*/build.gradle.kts`
  glob already used in `.github/workflows/ci.yml`'s own cache-key hashing.

### Wave 0 Gaps
- [ ] `kettle-runtime/build.gradle.kts` — does not exist yet; Wave 0's own smoke-build spike (Open Questions
      1 and 2) IS the first real exercise of this file.
- [ ] `settings.gradle.kts` — needs the new `include("kettle-runtime")` entry.
- [ ] `kettle-runtime/src/test/kotlin/dev/kettle/runtime/support/PlainKotlinCompiler.kt` — the thin kctfork
      wrapper (Pattern 2); zero existing precedent to copy verbatim (closest is `KettleCompilation.kt`, which
      must NOT be depended on directly — it lives in `kettle-compiler-plugin`'s test sources and pulls in
      the Kettle-specific plugin registrar this phase must NOT attach).
- [ ] Framework install: none beyond what's already pinned (`libs.kctfork.core`, `libs.junit.jupiter`,
      `libs.junit.platform.launcher` all already exist in `gradle/libs.versions.toml`).

## Sources

### Primary (HIGH confidence)
- This repo's own real source, read directly this session (2026-09-24): `settings.gradle.kts`,
  `gradle.properties`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml`,
  `kettle-testkit/build.gradle.kts`, `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`,
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ScalaOracleSmokeTest.kt`,
  `kettle-compiler-plugin/build.gradle.kts`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt`
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` — Phase 49's own committed,
  re-runnable, real-`javap`/ASM-measured verdict; THE canonical source for `COROUTINE_SUSPENDED`'s real
  accessor form, quoted verbatim above per `50-CONTEXT.md`'s own instruction to consume it directly rather
  than a different session's draft
- Live WebFetch this session (2026-09-24): `https://docs.gradle.org/current/userguide/scala_plugin.html`
  (current official Gradle Scala plugin docs, confirming the `scala { scalaVersion = "3.x" }` mechanism) and
  `https://docs.gradle.org/8.13/release-notes.html` (confirming the property was introduced in Gradle 8.13,
  well below this repo's pinned Gradle 9.6.1)
- Live Context7 query this session (2026-09-24): `/scala/docs.scala-lang` — confirmed `Promise.success`/
  `.failure`/`.complete` throw `IllegalStateException` on an already-completed promise, while
  `tryComplete`/`trySuccess`/`tryFailure` return `Boolean` and never throw (official Scala docs,
  `_overviews/core/futures.md` + SIP-14)
- `.planning/research/STACK.md` "Ground truth 2" — real `javap`-decompiled `kotlin-stdlib-2.4.0.jar` class
  shapes (`Continuation`, `IntrinsicsKt`/`IntrinsicsKt__IntrinsicsKt`/`CoroutineSingletons`,
  `EmptyCoroutineContext`, `Result`/`Result$Failure`) — a different session's evidence, cross-checked here
  against Phase 49's own independent re-measurement (`49-VERDICT.md`) and found consistent

### Secondary (MEDIUM confidence)
- `.planning/research/ARCHITECTURE.md` "kettle-runtime: Shape, Location, and Dependency Graph" — this
  session's synthesis of WHERE the module fits, cross-checked against this session's own direct reading of
  `settings.gradle.kts`/`kettle-consumer-support/build.gradle.kts` and found accurate
- `.planning/research/PITFALLS.md` Pitfalls 6/7/8 — the `kettle-runtime`-specific pitfall analysis, MEDIUM
  confidence per that document's own stated methodology (synthesis over HIGH-confidence JVM/CPS facts)

### Tertiary (LOW confidence)
- None used directly in this document without a HIGH/MEDIUM-confidence cross-check.

## Metadata

**Confidence breakdown:**
- Standard stack (Gradle wiring): MEDIUM-HIGH — the `scala`+`scalaVersion` mechanism is officially documented
  and version-floor-confirmed for this repo, but not yet measured IN this repo (Open Question 1); the
  kctfork/JUnit5 half is HIGH (directly reuses an already-shipped, already-measured in-repo pattern)
- Architecture (module boundaries, package naming, test co-location): HIGH — grounded in direct reading of
  this repo's own real conventions across every existing module
- Pitfalls (sentinel binding, resumeWith erasure, double-resumeWith): HIGH — grounded in Phase 49's own
  real-measured verdict plus a live Context7 confirmation of `Promise`'s exact throwing/non-throwing method
  contracts

**Research date:** 2026-09-24
**Valid until:** 30 days (stable domain: `kotlin-stdlib`'s CPS ABI is a long-stable, cross-implementation
contract per PITFALLS.md; Gradle's `scalaVersion` property, while "incubating," is not expected to change
shape within a month) — re-verify sooner if `kettleKotlinVersion`/`kettleScalaLtsVersion` are bumped before
this phase is planned/executed.

---
*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Researched: 2026-09-24*
