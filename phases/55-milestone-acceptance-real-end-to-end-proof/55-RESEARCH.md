# Phase 55: Milestone Acceptance — Real End-to-End Proof - Research

**Researched:** 2026-09-25
**Domain:** Kettle's own real kotlinc → compiler-plugin → derived TASTY → real scalac → real JVM
acceptance-test harness (internal codebase pattern, not a third-party library/framework)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Target fixture**
Already locked by explicit user decision during requirements definition (2026-09-23), restated in
ROADMAP.md's Phase 55 section: a purpose-built, honestly-labeled Kotlin fixture — NOT one of the four
existing `examples/consumer-showcase` libraries (none of which exercise `suspend fun`). Planning proceeds
directly to fixture construction; the target-library question is not open for re-litigation.

**Required coverage (verbatim from REQUIREMENTS.md SUSPEND-08 / ROADMAP.md SC1-4)**
- Compiled, derived, and consumed from real Scala 3 code, real-`scalac`-compiled, on BOTH Scala 3 matrix
  legs (not just the default leg — this is the one phase in the milestone where the repo-wide both-legs
  blanket gate applies, per Phase 51-54's own precedent of deferring it here).
- The "did not suspend" fast path exercised on a real JVM, returns the correct real value.
- The "genuinely suspends and resumes later" path — via `kotlin.coroutines.suspendCoroutine`, stdlib-only,
  no `kotlinx-coroutines` dependency pulled in — exercised on a real JVM.
- A cross-thread asynchronous-failure case (`resumeWith(Result.failure(...))` from a different thread than
  the original call) surfaces correctly as `Future.failed` through `kettle-runtime`'s adapter
  (`Future.fromSuspend`, Phase 50/this-session's rename).

### Claude's Discretion
- Whether the fixture lives as a new dedicated `kettle-testkit` fixture source set (mirroring
  `varargFixture`/`arrowGlueFixture` conventions) or as a Kotlin fixture file directly under
  `kettle-compiler-plugin/src/test/kotlin/.../fixture/`, reusing the harness pattern established by Phase
  53/54's `SuspendClassMemberRuntimeRoundTripTest.kt`/`SuspendOverloadRuntimeRoundTripTest.kt` — left to the
  planner/executor's judgment based on which is more consistent with what "both Scala 3 matrix legs" actually
  requires structurally (the matrix-leg gate is a Gradle-level `scalaTestVersion` property swap, not
  in-test looping — confirmed in `kettle-testkit/build.gradle.kts`).
- Exact fixture narrative/domain (what the suspend function conceptually does) — any honestly-labeled,
  self-contained example is acceptable; it must not overlap with or duplicate the four `consumer-showcase`
  libraries' own domains.
- Whether to build one fixture exercising all four SCs, or split into two (one for the "does suspend
  fast/slow path" SCs, one for the "cross-thread failure" SC) — whichever keeps each test's assertion
  honest and minimal.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within phase scope. (No interactive discussion was needed: SUSPEND-08's wording,
the ROADMAP's four success criteria, and the explicit 2026-09-23 target-fixture decision leave no
founder-level gray area — this is a "prove the pipeline end-to-end" phase, matching Phase 51/53/54's own
measured, not-assumed pattern. Codebase scout found reusable harness patterns from Phases 53/54 and this
session's `kettle-runtime` test rewrite that materially de-risk fixture construction.)
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| SUSPEND-08 | A real, end-to-end proof — a purpose-built, honestly-labeled Kotlin fixture (not one of the four existing `examples/consumer-showcase` libraries) is compiled, derived, and called from real Scala 3 code, executed on a real JVM, exercising BOTH the "did not suspend" fast path and the "genuinely suspends and resumes later" path (via `kotlin.coroutines.suspendCoroutine`, stdlib-only) | Confirmed exact reusable harness (`KettleEmittedClasspath.from` + `ScalaOracle.compile`/`invokeObjectMethod`) already proves SC1-SC3's shape in `SuspendOverloadRuntimeRoundTripTest.kt`/`SuspendClassMemberRuntimeRoundTripTest.kt`. SC4 (cross-thread failure through the REAL pipeline) is the one genuinely new fixture shape — the existing cross-thread-failure test (`FutureContinuationOutcomesTest.scala`) exercises a hand-written raw fixture, not one derived through the real kotlinc→plugin→scalac pipeline. Both-legs mechanism confirmed as a Gradle property (`-PscalaTestVersion`), not in-test looping. |

</phase_requirements>

## Summary

Phase 55 requires zero new engine or runtime capability — it is a proof phase, not a build phase. Every
mechanical piece it needs (real kotlinc-plugin-emitted TASTY, a real `scalac` consumer, real JVM execution,
`Future.fromSuspend`, `kotlin.coroutines.suspendCoroutine`) already exists and has already been exercised
successfully by Phases 53-54's own test suite, one directory over. Task 1's TDD-writable surface is almost
entirely "assemble one new purpose-built fixture + four assertions," reusing the exact harness idioms
(`KettleEmittedClasspath.from`, `ScalaOracle.compile`, `ScalaOracle.invokeObjectMethod`) that
`SuspendOverloadRuntimeRoundTripTest.kt` and `SuspendClassMemberRuntimeRoundTripTest.kt` already use for real,
passing tests today.

The one genuinely new fixture shape this phase must build — not present anywhere in Phases 49-54's own test
suites through the REAL derivation pipeline — is SC4: a cross-thread `resumeWith(Result.failure(...))`
surfacing as `Future.failed`, driven through real kotlinc → Kettle plugin → derived facade → real `scalac` →
real JVM. The existing cross-thread-failure test (`FutureContinuationOutcomesTest.scala`'s "suspension then
failure on another thread") only exercises a hand-written raw Kotlin fixture compiled directly against
`kettle-runtime`'s own `Continuation` interface — it never goes through Kettle's derivation pipeline at all,
so it does not (and structurally cannot) satisfy SC1's "compiled, derived, and consumed from real Scala 3
code" bar for that specific CPS outcome. Everything else it needs — `suspendCoroutine`'s exact cross-thread
resume idiom, `Future.fromSuspend`'s failure-propagation contract, the real-pipeline harness itself — is
already proven and copy-pasteable.

"Both Scala 3 matrix legs" is confirmed to be a pure Gradle-level concern: `-PscalaTestVersion=<X>` on the
`:kettle-compiler-plugin:test` (or `:kettle-testkit:test`) invocation, resolved once per Gradle invocation by
`kettle-compiler-plugin/build.gradle.kts`'s `scalaOracle` configuration. No in-test parameterization or
per-test JUnit `@ParameterizedTest` matrix exists or is needed — running the SAME new test class twice (once
default/latest = 3.9.0, once `-PscalaTestVersion=3.3.8` = LTS floor) satisfies SC1's "both legs" bar for the
new fixture specifically. Separately, the milestone-end closing gate for the WHOLE repo is
`scripts/blanket-gate.sh` (hand-run only, not CI-wired, runs `./gradlew check --rerun-tasks` per leg in
isolated git worktrees) — CONTEXT.md's "the repo-wide both-legs blanket gate applies" phrase refers to this
script, deferred by every phase from 51 through 54 specifically so Phase 55's own closing plan would be the
one to actually run it.

**Primary recommendation:** Build the new fixture as an inline Kotlin source string inside a new test class
under `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` (mirroring
`SuspendOverloadRuntimeRoundTripTest.kt`'s `FIXTURE_SOURCE` idiom, NOT the heavier `kettle-testkit`
dedicated-source-set convention used by `varargFixture`) — it is materially less Gradle plumbing, is the
pattern this exact requirement's precedent phases (53/54) already validated end-to-end, and the "both legs"
requirement is satisfied purely by re-running the SAME test class's Gradle task with a different
`-PscalaTestVersion`, independent of fixture structure.

## Standard Stack

This phase adds no new external dependency. It composes existing internal test infrastructure only.

### Core (existing internal test infrastructure, reused verbatim)
| Component | Location | Purpose | Why Standard |
|---|---|---|---|
| `KettleEmittedClasspath.from(tmp, "File.kt" to source)` | `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` | Runs real kotlinc (kctfork) + `KettlePluginRegistrar` + `TastyAttributionPass`, returns a classes dir a real `scalac` can consume | The ONLY sanctioned way any test in this repo gets from Kotlin source to a Kettle-derived, scalac-consumable classes dir; used by every Suspend*RuntimeRoundTripTest |
| `ScalaOracle.compile(sources, outDir, extraClasspath, options)` | `kettle-testkit` (module `dev.kettle.testkit.ScalaOracle`) | Compiles a real Scala 3 consumer source string against the derived classes dir, in an isolated `URLClassLoader` scoped to `-PscalaTestVersion` | Real-scalac compilation, version-pinned by the matrix leg in effect |
| `ScalaOracle.invokeObjectMethod(classpath, fqcn, methodName)` | same | Real JVM execution of the compiled Scala consumer's `object.run` method via reflection | The only sanctioned real-JVM-execution entry point already proven across Phases 53/54 |
| `Future.fromSuspend[T] { c ?=> ... }` | `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` | Scala-side context-function adapter: supplies a `FutureContinuation[T]` (a real `kotlin.coroutines.Continuation<T>`) as a `using` arg, wraps the raw CPS call, returns `Future[T]` | This IS the API SC4's fixture must drive — confirmed exact signature and behavior below |
| `kotlin.coroutines.suspendCoroutine` (Kotlin stdlib) | n/a (JDK/Kotlin stdlib) | SC3's mandated suspension mechanism | Confirmed stdlib-only (package `kotlin.coroutines`, not `kotlinx.coroutines`); already used in `SuspendOverloadRuntimeRoundTripTest.kt`'s own `fetch`/`describe` fixture functions with zero issues across Phases 53-54 |

### Version verification
No new package versions are introduced. The existing Scala 3 matrix legs (verified from
`gradle.properties`, current as of this session):
```
kettleScalaLtsVersion=3.3.8
kettleScalaLatestVersion=3.9.0
```
Kotlin/kotlinc version is pinned separately via `-PkotlinVersion` (unaffected by this phase).

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|---|---|---|
| Inline `FIXTURE_SOURCE` const string in a new test class | Dedicated `kettle-testkit` fixture source set (`varargFixture` convention: `sourceSets.create(...)`, a `Jar` task, an `artifacts.add`, `-D` system property wiring) | The dedicated-source-set path adds real Gradle plumbing (~40 lines across `kettle-testkit/build.gradle.kts`) for zero functional gain here — SC1's "both legs" requirement is a Gradle property swap regardless of fixture structure, and Phase 53/54's own precedent already proves the inline-string approach satisfies an identical "real pipeline, both CPS outcomes" bar. Reserve the dedicated-source-set convention for fixtures that need to be independently versioned/published or reused across multiple test classes — not the case here. |
| A brand-new consumer-showcase-style standalone example project (`examples/...`) | The `kettle-compiler-plugin` test-suite harness | ROADMAP/CONTEXT explicitly rule this out — SUSPEND-08's bar is a real fixture NOT one of the `consumer-showcase` four, and the existing precedent (Phase 53/54) proves the test-suite harness alone is sufficient for a "real pipeline, real JVM" bar; no separate example project is required by any success criterion. |

## Architecture Patterns

### Recommended file placement
```
kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/
└── SuspendMilestoneAcceptanceTest.kt   # new — one class, or split per CONTEXT's discretion note
```
Matches the flat, one-class-per-concern convention already used by
`SuspendClassMemberRuntimeRoundTripTest.kt` / `SuspendOverloadRuntimeRoundTripTest.kt` / this whole test
directory. No new Gradle module, no new source set, no new `build.gradle.kts` edits required.

### Pattern 1: Real-pipeline fixture + consumer + JVM execution (the proven harness)
**What:** Compile a Kotlin fixture through the real Kettle pipeline, compile a Scala 3 consumer against the
derived output, execute it on a real JVM, assert on the returned value.
**When to use:** Every SC in this phase — this is the ONE pattern all four success criteria are built from.
**Example (from `SuspendOverloadRuntimeRoundTripTest.kt`, already GREEN today):**
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt
private const val FIXTURE_SOURCE = """
    package kettle.sample
    import kotlin.coroutines.resume
    import kotlin.coroutines.suspendCoroutine

    fun fetch(id: Int): String = "sync-fetch:" + id
    suspend fun fetch(id: Int, gate: Gate): String = suspendCoroutine { cont ->
        Thread({ gate.awaitOpen(); cont.resume("async-fetch:" + id) }, "kettle-resumer").start()
    }
"""

fun run(tmp: Path, name: String, source: String): Any? {
    val out = KettleEmittedClasspath.from(tmp, "F.kt" to FIXTURE_SOURCE.trimIndent())
    val compiled = ScalaOracle.compile(mapOf("$name.scala" to source), consumerOut, extraClasspath = ..., options = listOf("-Werror"))
    return ScalaOracle.invokeObjectMethod(listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar), "kettle.consumer.suspend.$name", "run")
}
```
```scala
// Scala consumer snippet, real-scalac-compiled and real-JVM-executed
object Fetch:
  def run: String =
    val plain = fetch(5)
    val gate = new Gate()
    val f = Future.fromSuspend(fetch(5, gate))
    val completedOnReturn = f.isCompleted   // false: genuinely suspended
    gate.open()
    s"$plain|$completedOnReturn:${Await.result(f, 10.seconds)}"
```
This exact shape proves SC1 (real pipeline, real scalac), SC2 (fast path — call the plain sibling), and SC3
(genuine suspend/resume via `suspendCoroutine`) simultaneously, per pair.

### Pattern 2: Cross-thread failure through `Future.fromSuspend` (NEW for this phase — SC4)
**What:** A `suspend fun` that suspends via `suspendCoroutine`, then calls `cont.resumeWith(Result.failure(...))`
from a DIFFERENT thread than the caller. The Scala consumer wraps the call in `Future.fromSuspend` and
asserts the resulting `Future` fails with the original exception.
**When to use:** SC4 exclusively.
**Confirmed contract (from `FutureContinuation.scala`, read directly):**
```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala
// kotlin.Result is an inline class: a success arrives as the bare value, a failure as a Result.Failure box.
override def resumeWith(result: Any): Unit = result match
  case failure: Result.Failure => complete(Failure(failure.exception))
  case value: T @unchecked => complete(Success(value))
```
The raw-fixture precedent for the exact Kotlin-side shape (proven correct at the `kettle-runtime` unit-test
level, NOT yet through the real derivation pipeline) is `asyncFailure` in
`kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt`:
```kotlin
// Source: kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt
suspend fun asyncFailure(gate: CountDownLatch, resumer: AtomicReference<Thread>): Int =
    suspendCoroutine { cont ->
        Thread {
            gate.await()
            resumer.set(Thread.currentThread())
            cont.resumeWith(Result.failure(RuntimeException("async boom")))
        }.start()
    }
```
And the Scala-side assertion idiom (from `FutureContinuationOutcomesTest.scala`, currently only exercising
the raw fixture — the exact gap this phase must close through the REAL pipeline instead):
```scala
// Source: kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala
val future = Future.fromSuspend[Integer] { c ?=> SuspendFixtureKt.asyncFailure(gate, resumer, c).asInstanceOf[Integer | CoroutineSuspended] }
assertFalse(future.isCompleted)
gate.countDown()
val thrown = assertThrows(classOf[RuntimeException], () => await(future))
assertEquals("async boom", thrown.getMessage)
assertNotSame(Thread.currentThread(), resumer.get())
```
Phase 55's new fixture needs the SAME shape but going through `KettleEmittedClasspath.from`/real
scalac-consumer-compile/`ScalaOracle.invokeObjectMethod` instead of a direct `SuspendFixtureKt` JVM
classfile reference — i.e., the `suspend fun` with the cross-thread `resumeWith(Result.failure(...))` body
must live IN the purpose-built fixture source compiled through the real Kettle pipeline, and the Scala
consumer must call it through the derived facade (`kettle.<fixture-package>.theFunction(...)` via
`Future.fromSuspend`), not through a raw `Continuation` reference.

### Pattern 3: Both-legs matrix invocation (Gradle-level, not in-test)
**What:** Running the identical test class/task twice, once per Scala 3 leg.
**Confirmed mechanism** (`kettle-compiler-plugin/build.gradle.kts`):
```kotlin
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String = (findProperty("scalaTestVersion") as String?)
    ?: project.findProperty("kettleScalaLatestVersion") as String?
    ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")
```
**Commands to satisfy SC1's "both legs" for the NEW fixture specifically:**
```bash
./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest" --rerun-tasks
./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest" --rerun-tasks -PscalaTestVersion=3.3.8
```
**Milestone-end, repo-wide closing gate** (per CONTEXT.md's "repo-wide both-legs blanket gate applies"
note, and confirmed by `scripts/blanket-gate.sh`'s own header comment — hand-run only, not CI-wired, runs
`./gradlew check --rerun-tasks` per leg in isolated ephemeral git worktrees):
```bash
./scripts/blanket-gate.sh
```
This is a SEPARATE, heavier gate than the scoped per-test-class both-legs runs above — it re-runs the ENTIRE
repo's test suite (every module) on both legs concurrently in throwaway worktrees, and is the gate every
prior phase (51-54) explicitly deferred to Phase 55's own closing plan. Expect substantial wall-clock time
(STATE.md's own history records prior full blanket-gate runs at 45-60+ minutes wall clock for both legs
together) — plan Gradle-heavy work accordingly (background invocation, not a blocking foreground step in an
otherwise-fast task).

### Anti-Patterns to Avoid
- **Building the fixture inside `examples/consumer-showcase`:** explicitly ruled out by CONTEXT.md/ROADMAP —
  SUSPEND-08's bar is "not one of the four existing consumer-showcase libraries."
- **Reusing `kotlinx-coroutines` anywhere in the fixture:** SC3 mandates `kotlin.coroutines.suspendCoroutine`
  stdlib-only; `kettle-runtime`'s own purity boundary (Phase 50 CONTEXT, `checkRuntimePurity` Gradle task)
  forbids `kotlinx-coroutines` as a `kettle-runtime` dependency, and the fixture should not undermine that
  boundary either.
- **Asserting the SC4 failure case only via the raw `kettle-runtime` unit-test fixture:** that test already
  exists and already passes (`FutureContinuationOutcomesTest.scala`'s "suspension then failure on another
  thread") — but it does NOT go through the real derivation pipeline, so citing it as SC4 proof would not
  meet SC1's "compiled, derived, and consumed from real Scala 3 code" bar for that specific outcome. The
  NEW fixture must drive this same outcome through `KettleEmittedClasspath.from` + a real scalac consumer.
- **Treating "both legs" as something the fixture/test code itself must loop over:** confirmed false — it is
  purely a Gradle invocation-time property. Do not write `@ParameterizedTest`-style in-test leg loops; run
  the Gradle task twice instead (or via `scripts/blanket-gate.sh` for the full-repo closing gate).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Kotlin→Kettle→classes-dir pipeline | A custom kotlinc/kctfork invocation | `KettleEmittedClasspath.from(tmp, "File.kt" to source)` | Already handles the 3-step ordering forced by the compiler (kotlinc+plugin, class files, `TastyAttributionPass` patching) — documented in the function's own KDoc as load-bearing ordering, easy to get wrong by hand |
| Real scalac consumer compile + isolated classloader per Scala version | A custom `URLClassLoader`/scalac invocation | `ScalaOracle.compile`/`ScalaOracle.invokeObjectMethod` | Already version-isolates per `-PscalaTestVersion`, already the sanctioned real-JVM-execution path repo-wide (README.md: "real Kotlin/jar input → the real Kettle mechanism → real `scalac` → real JVM execution, never typecheck-only success") |
| Both-Scala-legs test matrix | An in-test loop or JUnit parameterized-Scala-version mechanism | The existing `-PscalaTestVersion` Gradle property + running the task twice (or `scripts/blanket-gate.sh` for the full-repo gate) | Confirmed no in-test matrix helper exists anywhere in the codebase (CONTEXT.md's own grep finding); building one would duplicate an already-solved, already-CI-wired mechanism |
| Cross-thread suspend/resume primitives | A custom executor/latch wrapper | `java.util.concurrent.CountDownLatch` + `java.util.concurrent.atomic.AtomicReference<Thread>` + a raw `Thread{...}.start()` | Exactly the idiom already used by every suspend fixture in this codebase (`SuspendFixture.kt`, `SuspendOverloadRuntimeRoundTripTest.kt`'s `fetch`/`describe`) — no extra dependency, deterministic via explicit gate/latch rather than sleep-based timing |

**Key insight:** This phase's entire technical risk surface is "did we faithfully compose four already-proven
pieces (kotlinc pipeline, scalac consumer, `Future.fromSuspend`, cross-thread `resumeWith`) into one new,
honestly-labeled fixture" — not "did we discover or build anything new." Treat any urge to add new
infrastructure as a signal to re-check whether an existing harness piece already covers it.

## Common Pitfalls

### Pitfall 1: Citing the raw `kettle-runtime` fixture as SC4 proof
**What goes wrong:** `FutureContinuationOutcomesTest.scala`'s "suspension then failure on another thread"
test already exists, already passes, and LOOKS like it proves SC4. It does not, because it bypasses Kettle's
own derivation pipeline entirely (direct `SuspendFixtureKt` JVM reference, not a derived TASTY facade).
**Why it happens:** The test is real, passing, and uses `Future.fromSuspend` correctly — easy to
mistake for "already done."
**How to avoid:** SC1 requires "compiled, derived, and consumed" — verify the new SC4 fixture's `suspend fun`
lives in a source compiled via `KettleEmittedClasspath.from` and is called by the Scala consumer through the
DERIVED facade class, not a hand-authored raw fixture class.
**Warning signs:** Any test whose Scala side imports a `*Kt` companion object directly (e.g.
`SuspendFixtureKt.asyncFailure(...)`) rather than calling through `kettle.<package>.<function>(...)` is
almost certainly NOT going through the derivation pipeline.

### Pitfall 2: Forgetting `-Werror` on the consumer compile
**What goes wrong:** A consumer that compiles cleanly WITHOUT `-Werror` may be silently exploiting an
unsound cast, unchecked warning, or exhaustiveness gap that a real Scala 3 user under strict settings would
hit as a hard error.
**Why it happens:** Every precedent test in this file family passes `options = listOf("-Werror")` by
default via `compileConsumer`'s own default parameter — easy to forget if writing a new helper from scratch
instead of reusing the existing one.
**How to avoid:** Reuse the existing `compileConsumer`-style helper (default `werror = true`) rather than
writing a new bespoke `ScalaOracle.compile` call.
**Warning signs:** A `ScalaOracle.compile(..., options = emptyList())` call with no comment explaining why
`-Werror` was deliberately dropped.

### Pitfall 3: Assuming `-PscalaTestVersion` on the LTS leg needs no other source change
**What goes wrong:** Some Scala 3 syntax (e.g. vararg splice `xs*` vs `xs: _*`) is version-gated between
3.3.8 and 3.9.0 — Phase 40's own research found a real `-Werror` deprecation difference between legs. Phase
55's fixture uses no vararg splices, so this specific gate is unlikely to bite, but it is evidence that
"compiles on one leg" is not automatically "compiles on both."
**Why it happens:** The two legs are genuinely different compiler versions with genuinely different
deprecation/strictness behavior under `-Werror`.
**How to avoid:** Actually run both leg commands (see Architecture Patterns → Pattern 3) before calling SC1
satisfied — do not assume default-leg-green implies LTS-leg-green.
**Warning signs:** A gate-evidence doc that only shows one leg's Gradle output for the new test class.

### Pitfall 4: Evidence-dir regeneration hazard during `:kettle-testkit:test`
**What goes wrong:** If the planner routes any part of this phase through `:kettle-testkit:test` (e.g. if
the dedicated-source-set structural option is chosen instead), be aware that `blanket-gate.sh`'s own header
comment documents a known hazard: `:kettle-testkit:test` runs rewrite historical
`.planning/phases/*/evidence/*.txt` files via a Gradle property wired to
`rootProject.layout.projectDirectory`, first logged Phase 37-03, recurring in later phases (STATE.md
"39-04" reference).
**Why it happens:** A `kettle-testkit` Gradle wiring bug, not specific to this phase.
**How to avoid:** If `:kettle-testkit:test` runs directly against the main working tree (not inside
`scripts/blanket-gate.sh`'s isolated worktrees), run `git status --porcelain --ignored` afterward and
manually revert any unexpected `.planning/phases/*/evidence/*.txt` rewrites before committing.
**Warning signs:** `git status` showing modified files under `.planning/phases/*/evidence/` that this
phase's own plan never intentionally touched.

## Code Examples

### `Future.fromSuspend`'s full, exact signature (verified from source)
```scala
// Source: kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala
extension (companion: Future.type)
  def fromSuspend[T](call: Continuation[T] ?=> T | CoroutineSuspended): Future[T] =
    given continuation: FutureContinuation[T] = FutureContinuation[T]()
    Try(call) match
      case Success(CoroutineSuspended()) => ()
      case outcome => continuation.complete(outcome.map(_.asInstanceOf[T]))
    continuation.future
```
Note the context-function shape (`Continuation[T] ?=> ...`): a Scala caller writes
`Future.fromSuspend(myDerivedSuspendFun(args))` and the `Continuation` is supplied ambiently as a `using`
parameter — this is exactly the pattern every existing suspend consumer test in this repo already uses, and
Phase 55's SC4 consumer snippet should match it exactly (see Pattern 2 above).

### The existing four-facts KDoc bar every prior suspend phase held itself to (for the fixture's own honesty)
```
Every requirement across every milestone is held to the same "measured, not assumed" bar: real Kotlin/jar
input → the real Kettle mechanism → real `scalac` → real JVM execution, never typecheck-only success.
```
(Source: `README.md`, "Real-world validation" section.) Phase 55's fixture should be written and asserted to
this exact bar — hard assertions on returned values (as `SuspendOverloadRuntimeRoundTripTest.kt` does
throughout, e.g. `assertEquals("sync-fetch:5|false:async-fetch:5@kettle-resumer", result)`), not
compile-only success.

## State of the Art

No external ecosystem "state of the art" applies — this is a self-contained internal proof phase. The only
relevant "current vs. superseded" fact is internal: `Future.fromSuspend` was renamed from an earlier name
during Phase 50/this session (per CONTEXT.md's own note, "Phase 50/this-session's rename") — confirm the
current, correct name (`fromSuspend`, on the `Future` companion) is what any new fixture/consumer code
references; do not reintroduce a pre-rename name from stale training-data assumptions.

## Open Questions

1. **Should the new SC4 fixture live in the SAME test class as SC1-SC3, or a separate class?**
   - What we know: CONTEXT.md explicitly leaves this to planner/executor discretion ("whether to build one
     fixture exercising all four SCs, or split into two").
   - What's unclear: No new technical constraint was found during this research that forces either choice —
     both are equally supported by the existing harness.
   - Recommendation: Two focused fixtures/test classes (one "fast path + genuine suspend/resume," one
     "cross-thread failure") likely keeps each test's `FIXTURE_SOURCE` zero-warning assertion meaningful and
     each test's own narrative honest and minimal, mirroring `SuspendClassMemberRuntimeRoundTripTest.kt` vs
     `SuspendOverloadRuntimeRoundTripTest.kt`'s own precedent of being split by concern rather than merged
     into one mega-file. Leave the final call to the planner.

2. **Exact fixture domain/narrative (what does the suspend function conceptually model)?**
   - What we know: CONTEXT.md leaves this fully open, only constraining it to not overlap Arrow/http4k/
     kotlinx-datetime/OkHttp's domains (the four `consumer-showcase` libraries, confirmed by reading
     `examples/consumer-showcase/src/main/scala/Main.scala`'s own header comment).
   - What's unclear: No specific narrative is mandated.
   - Recommendation: A small, self-contained, obviously-synthetic domain (e.g. a toy "remote lookup"/"gate"
     service, matching the existing `fetch`/`Gate` idiom already in `SuspendOverloadRuntimeRoundTripTest.kt`)
     keeps the fixture honestly labeled as a proof artifact, not a disguised fifth showcase library. This is
     a planning/executor judgment call, not a research gap.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Kotlin side, `kettle-compiler-plugin`), munit or JUnit-via-Scala (Scala side runs through `ScalaOracle`'s reflective JVM invocation, not a Scala test framework directly) |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (existing, no changes needed) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest"` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test :kettle-consumer:test --rerun-tasks` (per-leg, matching 54-GATE-EVIDENCE.md's own gate command), plus `./scripts/blanket-gate.sh` for the milestone-end repo-wide closing gate |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| SUSPEND-08 (SC1) | Purpose-built fixture compiled/derived/consumed on both Scala 3 legs | integration (real pipeline) | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest*"` (run twice: default + `-PscalaTestVersion=3.3.8`) | ❌ Wave 0 — new test class |
| SUSPEND-08 (SC2) | "Did not suspend" fast path, real JVM, correct value | integration (real JVM execution) | same command, specific `@Test` method asserting the plain-sibling return value | ❌ Wave 0 — new test method |
| SUSPEND-08 (SC3) | Genuine suspend/resume via `kotlin.coroutines.suspendCoroutine`, stdlib-only | integration (real JVM execution, cross-thread) | same command, specific `@Test` method asserting `f.isCompleted == false` before gate-open, correct value after | ❌ Wave 0 — new test method (pattern already proven by `fetch`/`describe` in `SuspendOverloadRuntimeRoundTripTest.kt`) |
| SUSPEND-08 (SC4) | Cross-thread `resumeWith(Result.failure(...))` → `Future.failed` through real derived pipeline | integration (real JVM execution, cross-thread, failure path) | same command, specific `@Test` method asserting `assertThrows`/`Await.result` failure with the original exception | ❌ Wave 0 — new test method (the one genuinely new fixture shape; no real-pipeline precedent exists yet, only the raw-fixture `kettle-runtime` version) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendMilestoneAcceptanceTest*"` (default leg only — fast feedback)
- **Per wave merge:** same command with `-PscalaTestVersion=3.3.8` added (second leg), plus the full-module gate command from 54-GATE-EVIDENCE.md's own precedent
- **Phase gate:** `./scripts/blanket-gate.sh` (full repo, both legs, isolated worktrees) before `/gsd:verify-work` — per CONTEXT.md's explicit note that this is the one phase in the milestone where this repo-wide gate is expected to actually run

### Wave 0 Gaps
- [ ] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendMilestoneAcceptanceTest.kt` (or two
      files, per the planner's own split-vs-single call) — covers SUSPEND-08 SC1-SC4
- [ ] No new fixtures/conftest/shared setup files needed — `KettleEmittedClasspath`, `ScalaOracle`, and
      `dev.kettle.testkit.*` helpers are already present and require zero modification
- [ ] No framework install needed — JUnit 5 + the existing `scalaOracle` Gradle configuration are already
      wired at the `kettle-compiler-plugin` module level

## Sources

### Primary (HIGH confidence — direct repository reads)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt` — full
  harness pattern, `FIXTURE_SOURCE`, `run`/`compileConsumer` helpers, all SC1-SC3-shaped precedent
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt` — exact
  `from`/`fromFiles` API and the 3-step pipeline ordering it enforces
- `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` — exact `Future.fromSuspend`
  and `resumeWith` contract SC4 must drive
- `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` — confirmed the
  cross-thread-failure raw-fixture precedent exists but does NOT go through the real derivation pipeline
- `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` — exact
  `suspendCoroutine`+cross-thread `resumeWith` idiom (`asyncFailure`) to mirror in the new real-pipeline
  fixture
- `kettle-compiler-plugin/build.gradle.kts`, `kettle-testkit/build.gradle.kts`, `gradle.properties` — confirmed
  `-PscalaTestVersion` mechanism and both legs' exact version strings (3.3.8 / 3.9.0)
- `scripts/blanket-gate.sh` — confirmed the repo-wide both-legs closing-gate mechanism, its exact invocation,
  and known runtime/hazard characteristics
- `examples/consumer-showcase/src/main/scala/Main.scala` — confirmed the exact four libraries (Arrow, http4k,
  kotlinx-datetime, OkHttp) this phase's fixture must not overlap
- `.planning/phases/53-suspend-class-interface-members/53-GATE-EVIDENCE.md`,
  `.planning/phases/54-overloaded-suspend-non-suspend-pairs/54-GATE-EVIDENCE.md` — confirmed the "both-legs
  blanket gate reserved for Phase 55" precedent verbatim, and the exact per-module gate command used
- `README.md` — confirmed the project's own "measured, not assumed" acceptance bar, `./gradlew build
  -PscalaTestVersion=<X>` usage, and CI's matrix-generation-from-`gradle.properties` behavior
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`,
  `.planning/phases/55-milestone-acceptance-real-end-to-end-proof/55-CONTEXT.md` — phase scope, SC1-4
  verbatim wording, and locked/discretionary decisions

### Secondary (MEDIUM confidence)
None needed — no external library/framework claims were made in this research; every finding is a direct
repository read.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new dependency; every component read directly from source
- Architecture: HIGH — harness pattern read directly from two already-passing precedent test files
- Pitfalls: HIGH — each pitfall traced to a specific, cited repository fact (not speculation)

**Research date:** 2026-09-25
**Valid until:** Stable — this is internal-codebase research tied to a specific, already-closed set of prior
phases (49-54) and a fixed Scala/Kotlin version matrix (`gradle.properties`); valid until either the matrix
versions change or the `kettle-runtime`/`kettle-compiler-plugin` harness APIs are refactored. No external
time-decay risk (30-day estimate is not the binding constraint here).
