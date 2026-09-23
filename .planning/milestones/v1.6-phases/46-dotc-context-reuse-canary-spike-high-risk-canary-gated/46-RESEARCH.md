# Phase 46: dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated) - Research

**Researched:** 2026-09-22
**Domain:** `dotty.tools.dotc` compiler-driver internals (Scala 3.9.0), JVM in-process compiler-state lifecycle, JUnit 5 per-class test-instance lifecycle
**Confidence:** HIGH — every load-bearing claim below is either read from real dotc 3.9.0 source at tag `3.9.0` or produced by a real, re-runnable measurement against the exact jars in this machine's Gradle cache.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

None. CONTEXT.md records no locked decisions — see "Claude's Discretion" below, which is the whole of that file's `<decisions>` block.

### Claude's Discretion

> All implementation choices are at Claude's discretion — pure infrastructure/spike phase. Every ROADMAP
> success criterion is a technical, mechanically-verifiable outcome (a canary test's real red/green runs, a
> real diff proving scope, a real wall-clock measurement, a written verdict document) with zero user-facing
> behavior. Grey-area discussion is skipped per this project's own infra-phase convention — see Phase 44/45's
> CONTEXT.md for the same treatment of equivalent build-tooling/test-infrastructure phases. The canary's exact
> design (what symbol, what leakage scenario, what assertion), the Context-reuse mechanism's exact shape (which
> dotc API, what gets reset between compiles), and the specific test class chosen are all technical judgment
> calls for research/planning, not user preference.

### Deferred Ideas (OUT OF SCOPE)

> None — discussion stayed within phase scope (infra/spike phase, no discussion held).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description (verbatim, `.planning/REQUIREMENTS.md:66-68`) | Research Support |
|----|-------------|-----------------|
| SPEED-06 | "`dotc` `Context` reuse is spiked for `ScalaOracle`, scoped to a single `@TestInstance(PER_CLASS)` test class, gated by a canary test proving no cross-compile symbol-table leakage before being trusted" | §"The Reuse Seam" names the exact public dotc API (`Driver.process(Array[String], Context)`); §"What Leaks" names the exact state and why dotc has no reset primitive for it; §"Canary Scenarios" gives two measured, buildable canaries with real red/green transcripts; §"Measurement" gives the order-balanced methodology and real numbers; §"Verdict Input" states the evidence-backed recommendation. |

### ROADMAP Goal and Success Criteria (quoted verbatim, `.planning/ROADMAP.md:362-389`)

> **Goal**: A real, measured go/no-go verdict exists on reusing a single `dotc` `Context` across
> `ScalaOracle` test compilations, scoped to exactly one `@TestInstance(PER_CLASS)` test class and gated by a
> canary proving no cross-compile symbol-table leakage — never rolled out as a repo-wide default.

> **Success Criteria** (what must be TRUE):
>   1. A canary test exists that demonstrably FAILS (a real, shown red run) when a symbol from one compiled
>      test source leaks into or silently satisfies a lookup in a later, unrelated compile sharing the reused
>      `Context`.
>   2. The `Context`-reuse mechanism is scoped to exactly one `@TestInstance(PER_CLASS)` test class, confirmed
>      by a real diff showing no other test class's `Context` management changed.
>   3. A real measured wall-clock comparison (per-test-method `Context` vs. reused-per-class `Context`) is
>      recorded for that one test class, with the canary green on both configurations before reuse is
>      considered viable.
>   4. A written verdict (GO / NO-GO / GO-with-caveats) is recorded, stating explicitly that the mechanism is
>      NOT applied repo-wide — matching the research's own recommendation.
</phase_requirements>

## Summary

dotc **does** expose a public, documented reuse seam — `Driver.process(args: Array[String], rootCtx: Context)`
(`Driver.scala:205`, KDoc at `:190-204`: *"Entry point to the compiler using a custom `Context`."*). Wiring
`ScalaOracle`-equivalent compiles through it against one shared `Contexts.ContextBase` works on the first try,
writes correct `.class`/`.tasty` to the right `-d` directory, and is genuinely, reproducibly **3–5× faster per
compile in warm steady state** (measured: 460–752 ms/compile fresh vs. 148–163 ms/compile reused, order-balanced,
both modes in one JVM). So the speed prize is real and larger than "JIT noise" — that part of the hypothesis
survives contact with measurement.

It is also **unconditionally unsafe for this project's oracle**, and that is not a hypothesis either — it was
measured twice, in both failure directions, against the real Scala 3.9.0 compiler this repo pins:

1. **False positive (SC1's exact scenario).** Compile A defines `package canary; class Leaked`. Compile B, in a
   *different* package, with A's output **not** on `-classpath`, references `canary.Leaked`. Per-compile
   isolation: `-- [E006] Not Found Error ... Not found: canary`, 1 error. Shared `ContextBase`: **`success=true,
   errors=0`**. Same for an `object` member read (`canary.LeakedObj.k`).
2. **False negative, and the one that actually destroys Kettle's oracle.** Compile A defines
   `kf.Sample(a: Int)` from source. A *separate, isolated* compile produces the real artifact
   `kf.Sample(a: Int, b: String)` into `outA2`. Compile C then compiles a consumer of `kf.Sample(1, "x")` **with
   `outA2` on `-classpath`** — the exact shape of every `extraClasspath = listOf(fixtureOut)` call in
   `RealCompilerRoundTripTest.kt`. Per-compile isolation: green. Shared `ContextBase`: **the stale in-memory
   source symbol shadows the real classpath artifact** and the compile fails with
   `[E007] Type Mismatch Error ... Found: (Int, String) / Required: Int`.

Finding (2) is the decisive one. `ScalaOracle`'s entire reason to exist is "compile a consumer against
previously emitted TASTY" (its own KDoc, `ScalaOracle.kt:66-68`). Under a shared `ContextBase` the consumer can
resolve against a leftover *source* symbol instead of the artifact on the classpath, so the oracle silently stops
being an oracle — it would keep passing while proving nothing.

Crucially, **dotc's own staleness machinery does not save you**, and I verified this rather than assuming it.
The obvious objection — "you're re-creating a `Compiler` per `process()` call so `runId` never advances, that's
why it leaks" — is correct about the mechanism (`Driver.doCompile` calls `newCompiler(using compileCtx)` per
`process`, and `Compiler.runId` is per-`Compiler`, starting at `Periods.InitialRunId = 1`) and **wrong about the
consequence**. I built the shared-`Compiler` variant (shared `ContextBase` + one `Compiler`, driving
`Driver.setup` → `Compiler.newRun` → `Run.compile` by hand), confirmed the runIds really do advance
(`runId=2, 3, 4` printed from `Run.runContext.runId`), and **both leaks reproduce byte-identically**. The source
explains why: `SymDenotations.stillValid` (`:2751-2763`) short-circuits `true` for any denotation whose owner is
`ValidForever` (`Flags.scala:616` — `Package | Permanent | Scala2SpecialFlags`), and otherwise accepts the symbol
as long as `owner.unforcedDecls.contains(denot.name, denot.symbol)`. Nothing in dotc ever unlinks a
source-defined top-level symbol from its package class's `decls` between runs, so `Denotations.bringForward`
(`:752-767`) just calls `updateValidity()` and the run-1 symbol is fully live in run 2.

That is not an oversight — it is load-bearing behaviour dotc **depends on**. The REPL is the precedent the task
asked about, and it is instructive in the opposite direction from the one hoped for: `ReplDriver` holds one
`rootCtx` (`ReplDriver.scala:149`, built once at `:141` from `initCtx.fresh.addMode(Mode.ReadPositions |
Mode.Interactive)`) and one `ReplCompiler` (`:145`), and `ReplCompiler.newRun`'s overridden `rootContext`
(`ReplCompiler.scala:50-80`) *deliberately re-imports* symbols from earlier runs via
`importPreviousRun(id)` → `requiredModuleRef("<empty>." + ReplCompiler.objectNames(id))`. The REPL reuses the
`ContextBase` **because** prior-run symbols survive, and it keeps that survival from becoming collision by
wrapping every input in a uniquely-numbered `rs$line$N` object. `ContextBase.initialize()` (`Contexts.scala:948-957`)
even carries an explicit `Mode.Interactive` special case with the comment *"we must not lose those when a new Run
is created for each input"*. There is no "reset the symbol table between runs" primitive anywhere:
`ContextState.reset()` (`Contexts.scala:1121-1132`) clears `uniques`, `uniqueAppliedTypes`, `uniqueNamedTypes`,
`sources`, `files`, `comparers` — and pointedly **not** `definitions` (a `val` on `ContextBase`, `:940`) or any
package class's `decls`.

Meanwhile, dotc's own compilation test harness — vulpix, `ParallelTesting.scala`, the thing that runs the whole
dotty test suite — constructs **`new Driver` per compilation** (`:562`, `:726`, `:738`, `:756`) and uses the
default `process(args, reporter)`, i.e. a fresh `ContextBase` every time. Its unit-test trait `DottyTest`
(`DottyTest.scala:26-32`) builds `new ContextBase {}` per test instance and mixes in `ContextEscapeDetection`
(a real file, `compiler/test/dotty/tools/ContextEscapeDetection.java`) purely to catch contexts outliving a test.
**dotc's own testing practice is exactly what `ScalaOracle` already does.** The only in-tree precedent for
repeated runs on one `ContextBase` is vulpix's `-Ytimes`-style benchmark driver (`ParallelTesting.scala:563-574`),
which re-runs `super.doCompile(comp, files)` on **the same files** — the self-consistent case, for timing only.

**Primary recommendation: plan toward a well-evidenced NO-GO, but build the mechanism and both canaries anyway** —
SC1 requires a *real shown red run*, which only exists if the reuse path is actually built and actually executed.
Build one new `@TestInstance(PER_CLASS)` class in `kettle-testkit/src/test/` with a mode switch (per-compile
`ContextBase` vs. per-class `ContextBase`), run the two canaries in both modes, record the red/green pair, record
the order-balanced wall-clock comparison, then write the verdict as NO-GO with the narrow GO-with-caveats
envelope named explicitly (see §"Verdict Input"). Do **not** modify `ScalaOracle.kt` — SC2 needs it
byte-identical, and the new class can build its own `URLClassLoader` from the already-public
`ScalaOracle.classpathEntries`.

## Standard Stack

No new dependencies. Everything needed is already pinned and on the `kettle-testkit` test runtime.

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.scala-lang:scala3-compiler_3` | **3.9.0** (default leg) / **3.3.8** (LTS leg) | The `dotty.tools.dotc` classes being reflected on | `gradle.properties:29-30` (`kettleScalaLatestVersion=3.9.0`, `kettleScalaLtsVersion=3.3.8`); wired at `kettle-testkit/build.gradle.kts:711` and fed to the JVM as `-Dkettle.scalaOracle.classpath` / `-Dkettle.scalaOracle.version` (`:839-840`) |
| `org.junit.jupiter:junit-jupiter` | **5.14.4** | `@TestInstance(PER_CLASS)`, `@AfterAll`, `@TestMethodOrder` | `gradle/libs.versions.toml` `junit = "5.14.4"` |

**Verified resolved oracle classpath** (`./gradlew -q :kettle-testkit:dependencies --configuration scalaOracle`,
run 2026-09-22 — real output, not assumed):

```
scalaOracle
+--- org.scala-lang:scala3-compiler_3:3.9.0
|    +--- org.scala-lang:scala3-interfaces:3.9.0
|    +--- org.scala-lang:tasty-core_3:3.9.0
|    |    \--- org.scala-lang:scala3-library_3:3.9.0
|    |         \--- org.scala-lang:scala-library:3.9.0
|    +--- org.scala-lang:scala3-library_3:3.9.0 (*)
|    +--- org.scala-lang.modules:scala-asm:9.9.0-scala-1
|    \--- org.scala-sbt:compiler-interface:1.12.0
|         \--- org.scala-sbt:util-interface:1.11.5
\--- org.scala-lang:scala3-library_3:3.9.0 (*)
```

Jar actually decompiled/inspected for this research:
`~/.gradle/caches/modules-2/files-2.1/org.scala-lang/scala3-compiler_3/3.9.0/f0c9c4f2ad340ce7408064ad6b0eb7fa9a9b8733/scala3-compiler_3-3.9.0.jar`.
**There is no `-sources` jar for `scala3-compiler_3` in this machine's cache** (only `scala3-library_3`,
`scala-library`, `tasty-core_3` have one) — so API surface came from `javap -p` on the real jar, and bodies came
from `https://raw.githubusercontent.com/scala/scala3/3.9.0/...` at the matching tag. Both were cross-checked
against each other; every signature quoted below appears in the real jar's bytecode.

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Reusing one `ContextBase` per test class | Keep per-compile `ContextBase` (status quo) | Status quo is what dotc's own vulpix harness does; costs ~460–752 ms/compile warm |
| Reusing one `ContextBase` | Reuse only the `URLClassLoader` (already done, `ScalaOracle.kt:57`) | Already in place; this is where the classloading/JIT win already comes from, and it is safe |
| In-process reuse | Gradle `forkEvery` / more test JVMs | Strictly worse — adds JVM startup and re-pays dotc classloading, the opposite of SPEED-06's intent |

## The Reuse Seam (answers Q1)

### `Driver.process` today, and exactly where the fresh `Context` is born

`Driver.scala` (tag 3.9.0), the overload `ScalaOracle.kt:107-112` selects reflectively:

```scala
// Driver.scala:169-177 — the 3-arg overload ScalaOracle currently calls
final def process(args: Array[String], reporter: Reporter | Null = null,
  callback: interfaces.CompilerCallback | Null = null): Reporter = {
  val compileCtx = initCtx.fresh          // <-- a brand-new ContextBase, every call
  if (reporter != null) compileCtx.setReporter(reporter)
  if (callback != null) compileCtx.setCompilerCallback(callback)
  process(args, compileCtx)
}

// Driver.scala:65
protected def initCtx: Context = (new ContextBase).initialCtx
```

So `ScalaOracle.compile()` pays a full `new ContextBase` — which owns `val definitions: Definitions`
(`Contexts.scala:940`), the platform, the phase plan, and all of `ContextState` — on every single call. The fresh
`Driver` instance at `ScalaOracle.kt:96-97` is almost irrelevant by comparison; `initCtx` is the expensive part.

### The seam

```scala
// Driver.scala:190-211 — public, documented, non-final, overridable
/** Entry point to the compiler using a custom `Context`.
 *
 *  In most cases, you do not need a custom `Context` and should
 *  instead use one of the other overloads of `process`. However,
 *  the other overloads cannot be overridden, instead you
 *  should override this one which they call internally.
 */
def process(args: Array[String], rootCtx: Context): Reporter = {
  setup(args, rootCtx) match
    case Some((files, compileCtx)) =>
      doCompile(newCompiler(using compileCtx), files)(using compileCtx)
    case None =>
      rootCtx.reporter
}
```

Confirmed present in the real 3.9.0 jar (`javap -p dotty.tools.dotc.Driver`):

```
public dotty.tools.dotc.reporting.Reporter process(java.lang.String[], dotty.tools.dotc.core.Contexts$Context);
public scala.Option<scala.Tuple2<scala.collection.immutable.List<dotty.tools.io.AbstractFile>,
                                 dotty.tools.dotc.core.Contexts$Context>> setup(java.lang.String[],
                                 dotty.tools.dotc.core.Contexts$Context);
public dotty.tools.dotc.core.Contexts$Context initCtx();
public dotty.tools.dotc.reporting.Reporter doCompile(dotty.tools.dotc.Compiler,
                                 scala.collection.immutable.List<dotty.tools.io.AbstractFile>,
                                 dotty.tools.dotc.core.Contexts$Context);
```

Note the granularity that actually matters: **you do not reuse a `Context`, you reuse a `ContextBase`.**
`Driver.setup` starts with `val ictx = rootCtx.fresh` (`Driver.scala:79`), so each compile gets its own derived
`Context` regardless; what persists is `Context.base` — and `Context.definitions = base.definitions`
(`Contexts.scala:556`). Any plan wording that says "share a Context" should say "share a `ContextBase`" or it
will mislead the implementer.

### Minimal working reflective recipe (verified — this is what I actually ran)

```java
// One per test class, held by the @TestInstance(PER_CLASS) instance:
Class<?> contextBaseClass = loader.loadClass("dotty.tools.dotc.core.Contexts$ContextBase");
Object   sharedBase       = contextBaseClass.getDeclaredConstructor().newInstance();
Object   sharedDriver     = loader.loadClass("dotty.tools.dotc.Driver")
                                  .getDeclaredConstructor().newInstance();

// Per compile:
Object initialCtx = contextBaseClass.getMethod("initialCtx").invoke(sharedBase);
Object freshCtx   = ctxClass.getMethod("fresh").invoke(initialCtx);          // Contexts$Context.fresh -> FreshContext
freshCtxClass.getMethod("setReporter", reporterClass).invoke(freshCtx, reporter);
Object usedReporter = driverClass
    .getMethod("process", String[].class, ctxClass)
    .invoke(sharedDriver, argArr, freshCtx);                                  // Driver.scala:205
```

`Contexts$Context.fresh()` and `Contexts$FreshContext.setReporter(Reporter)` are both public in the jar. The
reporter/`ConsoleReporter` construction and the `Thread.currentThread().contextClassLoader = loader` dance carry
over unchanged from `ScalaOracle.kt:114-138` and are still required.

**The shared-`Compiler` variant** (needed only if the plan wants to rule out the runId objection on its own
evidence rather than citing this document):

```java
Object opt = driverClass.getMethod("setup", String[].class, ctxClass).invoke(sharedDriver, argArr, freshCtx);
Object tup = opt.getClass().getMethod("get").invoke(opt);            // scala.Option -> Tuple2
Object fileList   = tup.getClass().getMethod("_1").invoke(tup);
Object compileCtx = tup.getClass().getMethod("_2").invoke(tup);
Object run = sharedCompiler.getClass().getMethod("newRun", ctxClass).invoke(sharedCompiler, compileCtx);
run.getClass().getMethod("compile", listClass).invoke(run, fileList);
run.getClass().getMethod("printSummary").invoke(run);
Object usedReporter = ctxClass.getMethod("reporter").invoke(compileCtx);
// ctxClass.getMethod("runId").invoke(compileCtx) -> observed 2, 3, 4 across three compiles
```

## What Leaks, and Why dotc Has No Reset (answers Q2)

### What lives on a `ContextBase`

`Contexts.scala:911-961` — `class ContextBase extends ContextState with Phases.PhasesBase with Plugins`:

| Member | Line | Survives a new `Run`? | Consequence |
|--------|------|----------------------|-------------|
| `val definitions: Definitions` | `:940` | **Yes** — a `val`, never replaced | The whole symbol table root (`RootClass`, `RootPackage`, `ScalaPackageClass`, every completed stdlib symbol). This is *both* the speed win and the leak. |
| `val initialCtx: Context` | `:918` | Yes | The context every `fresh` derives from |
| `val settings: ScalaSettings` | `:915` | Yes | Why a second compile logs `Option -d was updated` / `Option -classpath was updated` (see Pitfall 3) |
| `private var _platform` | `:921` | Recreated per `initialize()` in non-`Mode.Interactive` | Classpath index is correctly rebuilt each compile — this is *not* where the leak is |
| `ContextState.uniques` / `uniqueAppliedTypes` / `uniqueNamedTypes` / `sources` / `files` / `comparers` | `:1030-1107` | No — cleared by `reset()` | The only things dotc does clear |
| `ContextState.checkSingleThreaded()` | `:1140-1142` | — | `assert(thread == Thread.currentThread(), "illegal multithreaded access to ContextBase")` — a shared `ContextBase` is **thread-affine**. Harmless today (`kettle-testkit` has no JUnit5 parallel config per Phase 45) but it is a real constraint to record. |

### The only reset primitive that exists, and what it deliberately omits

```scala
// Contexts.scala:1121-1132
def reset(): Unit =
  uniques.clear(); uniqueAppliedTypes.clear(); uniqueNamedTypes.clear()
  emptyTypeBounds = null; emptyWildcardBounds = null
  errorsToBeReported = false; errorTypeMsg.clear()
  sources.clear(); files.clear()
  comparers.clear()   // forces re-evaluation of top and bottom classes in TypeComparer
  comparersInUse = 0
```

Called from `Compiler.reset()` → `Compiler.newRun` (`Compiler.scala:163-170`). `definitions` is not in that list.
Neither is any package class's `decls`. **There is no supported "forget the symbols I just compiled" API.**

### Why runId advancement does not fix it

`Run.rootContext` (`Run.scala:596-616`) sets `Period(comp.nextRunId, FirstPhaseId)` and calls `ctx.initialize()`
(which calls `definitions.init()` — idempotent behind `private var isInitialized` at `Definitions.scala:2230-2244`).
When run N+1 looks up a symbol whose denotation is `validFor` run N, `Denotations.current` routes to
`bringForward` (`Denotations.scala:752-767`), which returns `updateValidity()` — keeping the symbol alive — iff
`stillValid(symd)`:

```scala
// SymDenotations.scala:2751-2776
def stillValid(denot: SymDenotation)(using Context): Boolean =
  if (denot.isOneOf(ValidForeverFlags) || denot.isRefinementClass || denot.isImport) true
  else { ... stillValidInOwner(...) }

private[SymDenotations] def stillValidInOwner(denot: SymDenotation)(using Context): Boolean = try
  val owner = denot.maybeOwner.denot
  stillValid(owner)
  && ( !owner.isClass || owner.isRefinementClass || owner.is(Scala2x)
       || owner.unforcedDecls.contains(denot.name, denot.symbol)      // <-- the hole
       || ... )
```

`ValidForeverFlags = Package | Permanent | Scala2SpecialFlags` (`Flags.scala:616`), so the owning package class is
always `stillValid`; and the run-1 class symbol is still in that package's `decls` because nothing unlinked it.
Result: `stillValid` → `true` → `updateValidity()` → the symbol is simply brought forward.

**Measured, not inferred:** shared `ContextBase` + shared `Compiler`, runIds printed from
`Run.runContext.runId` as `2 → 3 → 4`, both leak scenarios reproduce identically to the runId-colliding variant.

### Theoretically-available manual purge (and why it is not a rescue)

`Scopes$MutableScope` really does expose `public final void unlink(Symbols$Symbol, Contexts$Context)` (confirmed
via `javap` on the 3.9.0 jar), so a bespoke "walk `run.units`, unlink every top-level `tpdTree` symbol from its
owner's `decls`" pass is *constructible*. It is not recommended: it is deep unexported internals with no
compatibility contract across 3.3.8 ↔ 3.9.0 (this repo runs both legs), it must also chase companion
module/module-class symbols, and it cannot retract types already hash-consed into caches that outlive the run.
If the plan wants to timebox an attempt at it, that is a legitimate spike sub-experiment — but the canaries must
gate it, and NO-GO remains the default if it does not come out clean on both legs.

## Canary Scenarios (answers Q4) — both measured

Both canaries are real transcripts from `Probe.java`, run 2026-09-22 against the 3.9.0 jars above, JDK 21.0.10.

### Canary 1 — "unrelated later compile silently resolves a leaked symbol" (SC1's literal wording)

Compile A (own out dir), then compile B in a *different* package, with **A's output never on `-classpath`**
(safe: `PathResolver.Calculated.basis`, `PathResolver.scala:217-232`, assembles the classpath from
`-classpath`/`CLASSPATH`/boot paths only — the `-d` output directory is **not** added, so "B can't see A" is
structurally guaranteed under isolation).

```scala
// A.scala
package canary
class Leaked { def v: Int = 41 }
object LeakedObj { val k: Int = 7 }

// B.scala  — must NOT compile
package probe
object Use { def f(x: canary.Leaked): Int = x.v + 1 }

// C.scala  — must NOT compile (object-member variant)
package probe2
object Use2 { def g: Int = canary.LeakedObj.k }
```

Per-compile `ContextBase` (status quo, **expected/green**):

```
[fresh] compile A (defines canary.Leaked): success=true errors=0
[fresh] compile B (refers to canary.Leaked, NOT on classpath): success=false errors=1
    -- [E006] Not Found Error: .../B.scala:4:11
    4 |  def f(x: canary.Leaked): Int = x.v + 1
      |           ^^^^^^
      |           Not found: canary
[fresh] compile C (refers to canary.LeakedObj.k): success=false errors=1
    -- [E006] Not Found Error: .../C.scala:4:15 ... Not found: canary
VERDICT[fresh]: B leaked=false C leaked=false
```

Shared `ContextBase` (**the red run SC1 asks for**):

```
[reuse] compile A (defines canary.Leaked): success=true errors=0
[reuse] compile B (refers to canary.Leaked, NOT on classpath): success=true errors=0
[reuse] compile C (refers to canary.LeakedObj.k): success=true errors=0
VERDICT[reuse]: B leaked=true C leaked=true
```

Shared `ContextBase` **+ shared `Compiler`** (runIds genuinely advancing):

```
      [reuse2] runId=2   [reuse2] compile A: success=true errors=0
      [reuse2] runId=3   [reuse2] compile B: success=true errors=0
      [reuse2] runId=4   [reuse2] compile C: success=true errors=0
VERDICT[reuse2]: B leaked=true C leaked=true
```

Output routing stays correct under reuse (so this is pure symbol leakage, not a broken harness):
`outA files: [canary/Leaked.class, canary/Leaked.tasty, canary/LeakedObj$.class, canary/LeakedObj.class, canary/LeakedObj.tasty]`,
`outB files: [probe/Use$.class, probe/Use.class, probe/Use.tasty]`.

**Assertion shape:** `assertFalse(resultB.success)` and `assertTrue(resultB.output.contains("Not found: canary"))`.
Asserting on the *message*, not just the boolean, is what makes the canary specific to leakage rather than to any
compile failure.

### Canary 2 — "stale source symbol shadows the real classpath artifact" (strongly recommended as the *primary* canary)

This is the one that maps onto what `ScalaOracle` is actually for, and it catches leakage in the direction that
would otherwise make Kettle's tier-3 proofs vacuous.

```scala
// step 1 (reused oracle): defines kf.Sample from SOURCE
package kf
final case class Sample(a: Int)

// step 2 (isolated): the "real artifact under test" -> outA2
package kf
final case class Sample(a: Int, b: String)

// step 3 (reused oracle), compiled with extraClasspath = [outA2]  -- must compile
package usr
object U { val s: kf.Sample = kf.Sample(1, "x") }
```

Real transcript:

```
step1 [reuse] compile kf.Sample(a:Int) from source: success=true
step2 [fresh] compile REAL artifact kf.Sample(a:Int,b:String) -> outA2: success=true
step3 [reuse] compile consumer of kf.Sample(1,"x") with outA2 ON -classpath: success=false errors=1
    Option -d was updated
    Option -classpath was updated
    -- [E007] Type Mismatch Error: .../U.scala:3:40
    3 |object U { val s: kf.Sample = kf.Sample(1, "x") }
      |                                        ^^^^^^
      |                                        Found:    (Int, String)
      |                                        Required: Int
control [fresh] same consumer, same classpath: success=true errors=0
```

Same result with the shared-`Compiler` variant (`runId=2` then `runId=3`).

**Why this matters more than Canary 1:** `RealCompilerRoundTripTest.kt` (`kettle-testkit`, 81 lines, 5
`ScalaOracle.compile` call sites) compiles `kettle.fixture.Placeholder` from source in `@BeforeAll`
(`:18-25`) and then runs all three `@Test`s with `extraClasspath = listOf(fixtureOut)` (`:36`, `:55`, `:63`,
`:76`). Under a shared `ContextBase` those consumers would resolve `kettle.fixture.Placeholder` from the leftover
**source** symbol instead of from the emitted TASTY on the classpath. Because the shapes happen to match, the
tests would keep **passing** — while no longer testing the round trip at all. Canary 2 is what turns that silent
degradation into a visible failure. `ScalaFixtures.PLACEHOLDER_CLASS = "kettle.fixture.Placeholder"` and
`PLACEHOLDER_TASTY_PATH = "kettle/fixture/Placeholder.tasty"` are the concrete names involved.

**Assertion shape:** `assertTrue(step3.success, step3.output)` — the canary asserts the consumer *compiles*, and
goes red with the `[E007] ... Found: (Int, String) / Required: Int` text when the stale symbol wins.

### Recommended test class shape

- One new file, e.g. `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ContextReuseCanaryTest.kt`.
- `@TestInstance(TestInstance.Lifecycle.PER_CLASS)`; the reuse mechanism lives in an `AutoCloseable` helper held
  as an instance field and closed in `@AfterAll` — the exact lifecycle shape Phase 45 already established for
  `DerivedTastyLoadSweep` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedTastyLoadSweep.kt`).
- **Put each canary's whole A→B(→C) sequence inside a single `@Test` method.** JUnit 5 applies no
  `MethodOrderer` by default, so ordering across methods is deterministic-but-unspecified; a canary whose verdict
  depends on method order is a flake waiting to happen. If separate methods are wanted anyway, add
  `@TestMethodOrder(MethodOrderer.OrderAnnotation::class)` + `@Order`, and say so in the plan.
- `ScalaOracle.kt` **must not be edited** (SC2 wants a diff showing no other test class's `Context` management
  changed, and `ScalaOracle` is shared by 224 `compile` call sites across the main tree). `ScalaOracle.loader` is
  `private`, but `ScalaOracle.classpathEntries` (`:31`) and `ScalaOracle.scalaVersion` (`:44`) are public — the
  new class builds its own `URLClassLoader(entries, ClassLoader.getPlatformClassLoader())`. Cost: dotc classes
  load a second time in the worker JVM (≈5 s once, see §Measurement). Benefit: the spike cannot contaminate any
  existing test, which is itself worth having.

## Measurement (answers Q5)

### What `ScalaOracle.compile()` is actually asked to compile

Small synthetic snippets — `ScalaFixtures.PLACEHOLDER_SOURCE` is a `package kettle.fixture` + one type; the
heaviest test classes have 8 `compile` call sites (`SealedShapeAcceptanceTest`,
`NestedSealedExhaustivenessAcceptanceTest`), most have 1–5. 224 call sites across the main tree. So the question
"does `ContextBase` creation dominate at this scale?" is exactly the right one — and the answer is **yes, it does**.

### Honest assessment, then the numbers

My prior was that JIT/classloading warmup would swamp `ContextBase` construction on tens-of-lines inputs. **That
prior was wrong**, and the order-balanced measurement is what corrected it. The reason is not `new ContextBase`
per se — it is that a fresh `ContextBase` gets a fresh `Definitions`, so every compile re-completes the stdlib
symbols it touches (`scala.Any`, `scala.Product`, `List`, `Option`, …) by re-reading classfiles/TASTY off the
classpath. That work is real, repeated, and is precisely what a shared `ContextBase` skips — and precisely what
also keeps the leaked symbols around. **The speed win and the leak are the same mechanism.** There is no version
of this where you keep one and drop the other.

### Methodology that survives scrutiny (use this for SC3)

Naive "run mode A in one JVM, mode B in another" is not defensible here: the first compile in a cold JVM costs
~5 s (dotc classloading + JIT) and dwarfs everything. The measurement must:

1. Run **both modes inside one JVM** (one test method), so classloading and JIT are shared.
2. **Warm both paths first** (≥4 compiles per mode, discarded) — the reuse path must be warmed too, or it unfairly
   absorbs its own first-touch symbol-table cost into the measured window.
3. **Balance the order** — run `fresh→reuse` and `reuse→fresh` and report both, so JIT drift can't be mistaken
   for the effect.
4. Use a **distinct package per iteration**, so reuse is not being handed a redefinition workload it wouldn't
   face in a real class.
5. Use **plain Gradle invocations, no `--configuration-cache`** (Phase 45: CC is `GATE-CC-OPTIN-MODE: flag-only`
   and `:kettle-gradle-plugin:test` cannot be stored on a fresh checkout).
6. Report per-compile averages, not just totals — totals hide the cold-start term.

### Real numbers (2026-09-22, JDK 21.0.10, Scala 3.9.0, macOS arm64)

Order-balanced, both modes warmed, 8 measured compiles each, both modes in one JVM:

| Order | fresh (per-compile `ContextBase`) | reuse (shared `ContextBase`) | Ratio |
|-------|-----------------------------------|------------------------------|-------|
| fresh-first | 6014 ms total / **751.8 ms avg** | 1305 ms total / **163.1 ms avg** | 4.6× |
| reuse-first | 3681 ms total / **460.1 ms avg** | 1185 ms total / **148.1 ms avg** | 3.1× |

Per-compile series (ms), reuse-first run: `reuse [161, 118, 114, 150, 185, 137, 181, 139]` vs
`fresh [628, 496, 380, 506, 428, 430, 441, 372]`.

Cold-JVM, no warmup, 12 compiles, 3 repetitions (shows how badly the first compile distorts an unwarmed
comparison — do **not** report a number like this as the headline):

| mode | total (3 reps) | first compile | steady-state avg |
|------|----------------|---------------|------------------|
| fresh | 16014 / 15716 / 15779 ms | 5695 / 5523 / 5681 ms | 938 / 927 / 918 ms |
| reuse (fresh `Compiler`) | 9872 / 9599 / 9811 ms | 4920 / 4830 / 4926 ms | 450 / 434 / 444 ms |
| reuse2 (shared `Compiler`) | 10323 / 10179 ms | 5610 / 4949 ms | 429 / 476 ms |

**Scope honesty for SC3/SC4.** The saving is ≈0.3–0.6 s per `ScalaOracle.compile()` in warm steady state. Scoped
to exactly one test class as the ROADMAP mandates, that is ~1.5–3 s on a class with 5 compiles. Phase 45's own
measured baseline for the dotc-heavy pair is `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test
--rerun-tasks` at **2 m 38 s – 3 m 7 s** (`45-01-flake-repeat.txt:103-107`), and the full blanket gate at
**53 m 17 s / 54 m 2 s** per leg (`45-04-blanket-gate.txt:129-130`). So a correctly-scoped GO buys ≈1–2 % of the
two-module invocation and well under 0.1 % of the gate. The repo-wide extrapolation (224 call sites × ~0.4 s ≈
90 s) is the number that makes this tempting — and it is exactly the rollout the ROADMAP goal forbids
("never rolled out as a repo-wide default") and that the evidence above independently rules out.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Supplying a custom `Context` to dotc | A hand-rolled `Run`/`Compiler`/phase-plan pipeline | `Driver.process(Array[String], Context)` (`Driver.scala:205`) | Public, documented ("you should override this one which they call internally"), handles `setup`/`fromTastySetup`/suspended-unit re-compilation (`Driver.scala:52-63`) that a hand-rolled pipeline silently drops |
| Purging symbols between compiles | A bespoke `MutableScope.unlink` sweep | Nothing — dotc has no such primitive; use a fresh `ContextBase` | `ContextState.reset()` deliberately omits `definitions`; `stillValid`/`bringForward` keep prior-run source symbols alive by design (the REPL depends on it) |
| Per-test compiler isolation | A new isolation scheme | `new ContextBase` per compile — what `ScalaOracle` already does and what dotc's own vulpix harness does (`ParallelTesting.scala:562, 726, 738, 756`) | Upstream's own test suite is the reference implementation |
| Per-class resource lifecycle | A JVM-singleton `object` with `by lazy` | `@TestInstance(PER_CLASS)` + `AutoCloseable` + `@AfterAll` | Phase 45 already converted `DerivedTastyLoadSweep` off exactly that anti-pattern because it caused a real, reproduced cross-test flake |
| Capturing compiler diagnostics | The 1-arg `Driver.process(Array[String])` | The explicit `Reporter` overloads with a `ConsoleReporter` over your own `PrintWriter` | `ScalaOracle.kt:99-106` documents the `scala.Console` `DynamicVariable` trap; it applies verbatim to the new class |

**Key insight:** in this domain every "optimization" is a decision about how much compiler state to *keep*, and
dotc's symbol table has no partial-keep mode. You keep all of it (fast, leaky) or none of it (slow, sound).

## Common Pitfalls

### Pitfall 1: Concluding "leakage happens only because runId collides"
**What goes wrong:** `Driver.process` calls `newCompiler` per invocation, so a shared `ContextBase` with the
stock `process` path gets `runId = 2` every compile — it looks like the whole bug.
**Why it happens:** `Compiler.runId` is `private var` on `Compiler`, initialized to `Periods.InitialRunId = 1`
(`Compiler.scala:158`, `Periods.scala:218`), and `Driver.doCompile(newCompiler(using compileCtx), files)` builds a
new one each time.
**How to avoid:** don't stop there. I built the shared-`Compiler` variant, printed `runId = 2, 3, 4`, and both
leaks reproduced unchanged. The plan should either reuse that evidence or reproduce it — but must not ship a
GO premised on "we just need to advance the runId."
**Warning signs:** any plan task phrased as "fix the runId and re-test."

### Pitfall 2: A canary that only proves "some compile failed"
**What goes wrong:** asserting `assertFalse(result.success)` passes for a typo in the fixture too.
**How to avoid:** assert on dotc's own diagnostic text — `Not found: canary` for Canary 1,
`Found:    (Int, String)` / `Required: Int` for Canary 2 — and assert the *control* (isolated) run is green in the
same method.

### Pitfall 3: `Option -d was updated` / `Option -classpath was updated` polluting `output`
**What goes wrong:** `ContextBase.settings` is a `val` (`Contexts.scala:915`); setting `-d`/`-classpath` a second
time on the same settings state emits a warning. Real, observed on every reused compile after the first:
`Option -d was updated` / `Option -classpath was updated`, and `2 warnings found` in the summary.
**Why it matters here:** it inflates warning counts and changes `ScalaCompileResult.output`, so any reused-mode
test that uses `-Werror` (e.g. the pattern at `RealCompilerRoundTripTest.kt:56, 64`) or asserts on output text
gets a different answer for a reason unrelated to what it is testing.
**How to avoid:** record it in the verdict as a second, independent reason reuse is not transparent; don't try to
suppress it.

### Pitfall 4: Assuming the `-d` output directory is implicitly on the classpath
**What goes wrong:** you'd conclude Canary 1 is invalid ("B could legitimately see A").
**Verified otherwise:** `PathResolver.Calculated.basis` (`PathResolver.scala:217-232`) composes jrt + java boot +
java ext + java user + scala boot + scala ext + `userClassPath` (i.e. `-classpath`) + `sourcePath`. No output
directory. Canary 1 is sound.

### Pitfall 5: A shared `ContextBase` is thread-affine
**What goes wrong:** if `kettle-testkit` ever gains JUnit5 parallel execution, a per-class shared `ContextBase`
trips `assert(thread == Thread.currentThread(), "illegal multithreaded access to ContextBase")`
(`Contexts.scala:1140-1142`).
**How to avoid:** note it in the verdict. Today `kettle-testkit` carries no parallel config (Phase 45 left
`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` class-parallel and everything else sequential), so it is
latent, not live.

### Pitfall 6: Measuring without warming the reuse path
**What goes wrong:** the reuse side pays its one-time symbol-table population inside the measured window and looks
only ~2× faster instead of ~3–5×, or (worse, in a cold JVM) the 5 s first compile makes both modes look identical.
**How to avoid:** the six-point methodology above.

## Code Examples

### Reading the real API surface off the pinned jar (reproducible, no network)
```bash
JAR=~/.gradle/caches/modules-2/files-2.1/org.scala-lang/scala3-compiler_3/3.9.0/\
f0c9c4f2ad340ce7408064ad6b0eb7fa9a9b8733/scala3-compiler_3-3.9.0.jar
mkdir -p /tmp/dotc390 && unzip -o -q "$JAR" 'dotty/tools/dotc/Driver*' \
  'dotty/tools/dotc/Run*' 'dotty/tools/dotc/Compiler*' 'dotty/tools/dotc/core/Contexts*' -d /tmp/dotc390
javap -p -classpath /tmp/dotc390 dotty.tools.dotc.Driver
javap -p -classpath /tmp/dotc390 dotty.tools.dotc.core.Contexts\$ContextBase
```
Matching bodies: `https://raw.githubusercontent.com/scala/scala3/3.9.0/compiler/src/dotty/tools/dotc/<path>.scala`
(the `3.9.0` tag exists and was fetched; `repl/src/dotty/tools/repl/` for `ReplDriver.scala`/`ReplCompiler.scala`,
which moved out of `compiler/src` into their own module — hence the separate `scala3-repl_3` artifact).

### Resolving the oracle classpath for a standalone probe
```bash
./gradlew -q :kettle-testkit:dependencies --configuration scalaOracle
# then, in-test, prefer the already-published property:
#   System.getProperty("kettle.scalaOracle.classpath")   // ScalaOracle.CLASSPATH_PROPERTY
```

### Per-compile `ContextBase` (status quo, the control arm) — `ScalaOracle.kt:96-134`, unchanged
```kotlin
val driver = driverClass.getDeclaredConstructor().newInstance()
processMethod.invoke(driver, args, ourReporter, null)   // Driver.process(String[], Reporter, CompilerCallback)
```

### Shared `ContextBase` (the treatment arm) — see §"The Reuse Seam" for the verified reflective recipe.

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `Driver.process(Array[String])` (sbt `RawCompiler` compat, `Driver.scala:179-188`) | `process(args, reporter, callback)` for diagnostics; `process(args, rootCtx)` for a custom `Context` | Long-standing in 3.x | `ScalaOracle` already uses the right one and documents why (`:99-106`) |
| REPL lived in `compiler/src/dotty/tools/repl` | REPL is its own module, `repl/src/dotty/tools/repl` → `org.scala-lang:scala3-repl_3` | present in 3.9.0 | Look for `ReplDriver`/`ReplCompiler` under `repl/`, not `compiler/`; the REPL jar is **not** on this repo's oracle classpath |
| — | `ContextBase.initialize()` gained an explicit `Mode.Interactive` branch preserving `_platform` across runs (`Contexts.scala:948-957`) | present in 3.9.0 | Direct upstream acknowledgement that multi-`Run`-per-`ContextBase` is an *interactive-mode* design, not a batch-compilation one |

**Deprecated/outdated:** nothing in this area is deprecated. The relevant risk is the opposite — assuming a
"reset between runs" API exists because other compilers have one. It does not.

## Open Questions

1. **Does the 3.3.8 LTS leg behave identically?**
   - What we know: every mechanism cited (`stillValid` / `ValidForeverFlags` / `ContextState.reset` omitting
     `definitions` / `Driver.process(args, rootCtx)`) is long-standing 3.x design, and `scala3-compiler_3-3.3.8.jar`
     is present in the cache.
   - What's unclear: all measurements and both canary transcripts above are **3.9.0 only**.
   - Recommendation: run both canaries on `-PscalaTestVersion=3.3.8` as a plan task. If they behave differently
     that is itself a headline finding; if identical (expected), the verdict gets a second leg of evidence at
     near-zero cost. Do not assert LTS-leg behaviour without running it.

2. **Is there a narrow, genuinely safe reuse envelope worth naming in the verdict?**
   - What we know: reuse is sound iff, within the class, (a) every compile uses a globally unique package, and
     (b) no compile resolves from `extraClasspath` anything it also compiled from source in that class. Canary 1
     tests (a); Canary 2 tests (b).
   - What's unclear: whether any real Kettle test class satisfies both. `RealCompilerRoundTripTest` violates (b)
     structurally; the `kettle-tasty-emitter` shape/ground-truth classes mostly compile against emitted output too.
   - Recommendation: state the envelope in the verdict, state that this repo's oracle usage is defined by exactly
     the pattern the envelope excludes, and do not go hunting for a qualifying class — that is rollout work the
     ROADMAP goal forbids.

3. **Does the `MutableScope.unlink` purge actually work?**
   - What we know: the API is public in the 3.9.0 jar; no supported wrapper exists.
   - What's unclear: whether a complete purge (class + module + module-class + any cached types) is achievable.
   - Recommendation: optional, strictly timeboxed, canary-gated sub-experiment. NO-GO stands if it isn't clean on
     both legs. Do not make a plan wave depend on it.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4 (`gradle/libs.versions.toml`) |
| Config file | none — configured in `kettle-testkit/build.gradle.kts` (`useJUnitPlatform()`, plus `-Dkettle.scalaOracle.classpath` / `-Dkettle.scalaOracle.version` via `jvmArgumentProviders`, `:839-840`) |
| Quick run command | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.ContextReuseCanaryTest'` |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` (Phase 45 baseline: 2 m 38 s – 3 m 7 s with `--rerun-tasks`) |

**The canary cannot be run outside Gradle** — `ScalaOracle.classpathEntries` hard-errors without
`kettle.scalaOracle.classpath` (`ScalaOracle.kt:32-35`). Any plan task that says "run the probe directly with
`java`" must supply that property itself.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SPEED-06 / SC1 | Canary 1: leaked `canary.Leaked` resolves in an unrelated later compile | integration (real dotc via reflection) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.ContextReuseCanaryTest' -Dkettle.spike.contextReuse=true` | ❌ Wave 0 |
| SPEED-06 / SC1 | Canary 2: stale source symbol shadows the real `extraClasspath` artifact | integration | same, mode-switched | ❌ Wave 0 |
| SPEED-06 / SC1+SC3 | Both canaries green under per-compile `ContextBase` (the control arm) | integration | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.ContextReuseCanaryTest'` | ❌ Wave 0 |
| SPEED-06 / SC2 | Exactly one test class changed; `ScalaOracle.kt` untouched | manual-only (diff review) | `git diff --stat` + `git diff -- kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (must be empty) | n/a — evidence, not a test |
| SPEED-06 / SC3 | Order-balanced warm wall-clock, both modes, one JVM | integration (timing test, assertion-free; records numbers) | `./gradlew :kettle-testkit:test --tests '...ContextReuseBenchmarkTest' --info` with output captured to the phase's `evidence/` dir | ❌ Wave 0 |
| SPEED-06 / SC4 | Written GO/NO-GO verdict, explicitly not repo-wide | manual-only (document) | `46-VERDICT.md` / `46-GATE-EVIDENCE.md` | n/a |

*Justification for the manual-only rows:* SC2 is a property of the diff and SC4 is a written artifact; neither is
expressible as an assertion. Both are still mechanically checkable (empty diff for `ScalaOracle.kt`; grep the
verdict doc for the "NOT applied repo-wide" statement) and should be gated that way in the closing plan.

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.ContextReuse*'` (seconds)
- **Per wave merge:** `./gradlew :kettle-testkit:test`
- **Phase gate:** `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` green on **both** legs
  (`-PscalaTestVersion=3.3.8` and `-PscalaTestVersion=3.9.0`), no `--configuration-cache`, before
  `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ContextReuseCanaryTest.kt` — the `@TestInstance(PER_CLASS)`
      class holding the mode switch + both canaries (SC1, SC2)
- [ ] A reuse-mode oracle helper (new file, or a private nested `AutoCloseable` inside the canary class) —
      **must not** modify `ScalaOracle.kt`
- [ ] A timing method/class for SC3 implementing the six-point methodology
- [ ] Framework install: none — JUnit 5 and the whole oracle classpath are already wired for `kettle-testkit`

## Verdict Input (what the evidence supports for SC4)

**Recommended verdict: NO-GO**, with the mechanism built and both canaries' red runs on record so SC1 and SC3 are
satisfied by real artifacts rather than by argument.

Grounds, in order of weight:
1. Reusing a `ContextBase` makes `ScalaOracle`'s consumer-against-emitted-TASTY compiles resolve against leftover
   **source** symbols instead of the classpath artifact (Canary 2, measured). That is not a performance
   trade-off — it invalidates the oracle.
2. dotc offers **no** supported way to purge those symbols between runs, and the persistence is intentional
   (REPL `importPreviousRun`, `Mode.Interactive` platform preservation).
3. Advancing runIds does not help (measured with a shared `Compiler`, runIds 2→3→4).
4. dotc's own test harness (vulpix) uses a fresh `Driver`/`ContextBase` per compilation — the status quo is
   upstream's own practice.
5. Reuse is not even output-transparent: `Option -d was updated` / `Option -classpath was updated` warnings change
   `ScalaCompileResult.output` and warning counts, which matters for `-Werror` tests.
6. This repo has already been burned by shared dotc state: Phase 45's flake root cause was JVM-singleton
   `DerivedTastyLoadSweep` accumulating dotc-internal state across test classes.
7. Correctly scoped to one test class as the ROADMAP requires, the upside is ~1.5–3 s against a 2 m 38 s – 3 m 7 s
   two-module invocation.

**GO-with-caveats envelope, if the phase prefers to record one:** reuse is sound only where every compile in the
class uses a globally unique package *and* no compile resolves from `extraClasspath` anything the same class
compiled from source. Kettle's oracle is defined by the second exclusion. Any such verdict must still carry SC4's
explicit "NOT applied repo-wide" statement.

## Sources

### Primary (HIGH confidence)
- Real jar, `javap -p`: `scala3-compiler_3-3.9.0.jar` (Gradle cache, sha dir `f0c9c4f2ad340ce7408064ad6b0eb7fa9a9b8733`)
  — `Driver`, `Compiler`, `Run`, `Contexts$Context`, `Contexts$ContextBase`, `Contexts$FreshContext`,
  `Scopes$MutableScope`
- `github.com/scala/scala3` @ tag **3.9.0** (fetched 2026-09-22):
  `compiler/src/dotty/tools/dotc/Driver.scala` (216 lines),
  `Compiler.scala` (180), `Run.scala` (759),
  `core/Contexts.scala` (1144), `core/Definitions.scala` (2590), `core/SymDenotations.scala` (3157),
  `core/Denotations.scala`, `core/Periods.scala`, `core/Flags.scala`,
  `config/PathResolver.scala`, `config/JavaPlatform.scala`,
  `repl/src/dotty/tools/repl/ReplDriver.scala` (744), `ReplCompiler.scala` (400),
  `compiler/test/dotty/tools/DottyTest.scala` (116), `compiler/test/dotty/tools/vulpix/ParallelTesting.scala` (1925)
- **Own measurements**, 2026-09-22, JDK 21.0.10 / macOS arm64 / Scala 3.9.0: leakage canaries (3 modes),
  shadowing canary (2 modes), cold bench (3 reps × 3 modes), order-balanced warm bench (2 orders). Probe source
  and transcripts are session-scratch; every recipe needed to rebuild them is inlined above.
- This repo: `ScalaOracle.kt`, `ScalaFixtures.kt`, `RealCompilerRoundTripTest.kt`, `ScalaOracleSmokeTest.kt`,
  `kettle-testkit/build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`,
  `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`,
  `.planning/phases/45-*/45-RESEARCH.md`, `45-GATE-EVIDENCE.md`, `evidence/45-01-flake-repeat.txt`,
  `evidence/45-04-blanket-gate.txt`
- `./gradlew -q :kettle-testkit:dependencies --configuration scalaOracle` (real run)

### Secondary (MEDIUM confidence)
- None load-bearing.

### Tertiary (LOW confidence)
- None. No claim in this document rests on a web search or on recollection of the Scala 3 API; where the task
  warned that training data might be stale, the answer came from the jar or the tagged source.

## Metadata

**Confidence breakdown:**
- Reuse seam exists and works: **HIGH** — `Driver.scala:205` read in source, signature confirmed in the jar, and
  actually driven end-to-end producing correct `.class`/`.tasty`.
- Leakage is real and unavoidable: **HIGH** — reproduced in both directions, under both the naive and the
  shared-`Compiler` variant, with the source-level mechanism (`stillValid`/`ValidForeverFlags`/`bringForward`)
  identified and matching the observed behaviour.
- No reset primitive: **HIGH** — `ContextState.reset()` read in full; `Definitions.init()` shown idempotent-by-flag;
  REPL shown to depend on persistence.
- REPL precedent: **HIGH** — `ReplDriver.scala` / `ReplCompiler.scala` read at the matching tag; the precedent
  argues against reuse for this use case, not for it.
- Timing: **HIGH for the 3.9.0 leg on this machine** — order-balanced, warmed, repeated. **Not measured on the
  3.3.8 LTS leg** and not measured inside a real Gradle test worker; treat the absolute milliseconds as
  machine-specific and the ~3–5× ratio as the durable finding.
- 3.3.8 LTS-leg behaviour: **MEDIUM** — strong mechanistic reason to expect identical results, zero measurements.
  Flagged as Open Question 1.

**Research date:** 2026-09-22
**Valid until:** ~2026-10-22 (30 days). dotc's `Context`/`Run` lifecycle is stable 3.x architecture; the shortest
fuse here is a change to this repo's `kettleScalaLatestVersion` pin, which would warrant re-running the canaries.
