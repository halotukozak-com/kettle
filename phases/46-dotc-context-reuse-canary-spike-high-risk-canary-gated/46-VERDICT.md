# dotc Context Reuse for ScalaOracle — Spike Verdict

**Decided:** 2026-09-22

**Question:** Kettle's test suite compiles real Scala 3 through `ScalaOracle`, which builds a brand-new dotc
`ContextBase` for every single `compile()` call. Re-completing the whole standard library on every call is
most of what that costs. Can one `ContextBase` be shared across the compiles of a single test class instead?

**Evidence** — every number and quote below comes from one of these three committed files, and each is named
again at the point of quotation:

- `.planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-02-canary-modes.txt`
- `.planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-02-timing.txt`
- `.planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/evidence/46-03-gate-and-scope.txt`

Supporting source analysis: `46-RESEARCH.md` in the same directory, which cites dotc 3.9.0 by file and line.

---

## Verdict: NO-GO

Reuse is several times faster and it is not safe. Both halves were measured in this phase, on both Scala
legs, and they are produced by the same mechanism — the shared `Definitions` that makes a reused compile
cheap is the same shared `Definitions` that lets one compile's symbols answer a later compile's lookups.
There is no configuration in which one is kept and the other dropped, and dotc exposes no supported way to
purge the symbols in between.

This is the canary gate working exactly as designed. The spike was built to find out whether a real,
measured leak exists before the mechanism could be trusted; it does, so the mechanism is not trusted. A
NO-GO reached this way is a complete outcome, not a failed phase.

## Not applied repo-wide

The mechanism is **NOT applied repo-wide**, and was never applied anywhere outside its own spike.

- It exists only in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/` — two files,
  `ContextReuseOracle.kt` (the mechanism) and `ContextReuseCanaryTest.kt` (the one
  `@TestInstance(PER_CLASS)` class that drives it). Both are `internal` and live in `kettle-testkit`'s own
  test source set, which no other module compiles against.
- `ScalaOracle` is **unchanged**. From `evidence/46-03-gate-and-scope.txt`:

  ```
  SCOPE-SCALAORACLE-DIFF-LINES: 0
  ```

  Zero lines of diff output against the phase base `82b72a2b` means the file has no diff at all — it is
  byte-identical. Its 226 `compile` call sites across 153 files still get a fresh `ContextBase` per call, and
  not one of them can observe anything this phase did.
- No production source anywhere in the repository changed: `SCOPE-MAIN-SRC-FILES-CHANGED: 0`
  (`evidence/46-03-gate-and-scope.txt`).
- The one build-file change (`kettle-testkit/build.gradle.kts`, `SCOPE-BUILD-FILES-CHANGED: 1`) adds three
  `systemProperty` lines to `:kettle-testkit:test`, all defaulting to the status quo: isolation on, benchmark
  off. A checkout with no flags behaves precisely as it did before the phase.

Anyone reading this later should take the practical consequence plainly: there is nothing to roll back, and
nothing to opt out of. Reuse only happens when someone passes `-PkettleContextReuseMode=reuse` by hand, which
nothing in the build, the CI workflow or `scripts/blanket-gate.sh` does.

## What was built

A second, self-contained dotc driver — `ContextReuseOracle` — that compiles real Scala 3 through
`Driver.process(String[], Contexts$Context)` over a `Contexts$ContextBase` it either creates per compile
(`ISOLATED`) or holds for its whole lifetime (`REUSE`). Both strategies run the same code path and differ
only in which `ContextBase` reaches dotc, so the comparison is honest rather than two different programs.

**The correction any reader will need: what is reused is a `ContextBase`, not a `Context`.** The phase's own
ROADMAP criteria say "`Context` reuse", and that phrasing does not survive contact with the source.
`Driver.setup` opens with `rootCtx.fresh` (`Driver.scala:79`), so every compilation derives its own fresh
`Context` no matter what you pass in. What actually survives is `Context.base` — the `ContextBase` — and with
it `base.definitions`, the entire symbol table root. `ContextBase.definitions` is a `val`
(`Contexts.scala:940`) and is never replaced. That is simultaneously the whole speed win and the whole leak.

The mechanism is deliberately quarantined: it loads dotc through its own `URLClassLoader` (a
companion-object `by lazy`, shared per worker JVM so the roughly five-second class load is paid once), and it
shares nothing with `ScalaOracle` beyond the resolved classpath string. It is structurally unable to reach
state any existing test depends on.

Two canaries, each keeping its whole sequence inside one `@Test`, each running an always-isolated control arm
first and the arm under test second, each owning a disjoint package prefix:

- **Canary 1 — cross-compile symbol leakage.** Compile A defines `c1lib.Leaked` into its own `-d` directory.
  Compile B, in the unrelated package `c1useA`, references `c1lib.Leaked` with `extraClasspath` empty. A's
  output directory is never given to anything as a classpath entry, and dotc's `PathResolver.Calculated.basis`
  (`PathResolver.scala:217-232`) never adds a `-d` directory to the classpath, so under isolation B
  structurally cannot see A. The canary asserts B FAILS.
- **Canary 2 — a stale source symbol shadowing the classpath artifact.** An always-isolated oracle builds the
  real artifact `c2kf.Sample(a: Int, b: String)`. The arm under test then compiles a one-arg
  `c2kf.Sample(a: Int)` from source into a directory placed on no classpath, and finally compiles a consumer
  of `c2kf.Sample(1, "x")` with the real artifact on `extraClasspath`. The canary asserts the consumer
  SUCCEEDS, i.e. that it typechecked against the artifact.

Both canaries assert on dotc's own diagnostic text, not merely on a success boolean — a canary that only
proves "some compile failed" would also pass for a typo in its own fixture.

## What was measured

### The canary red/green pair, both legs

Four real Gradle invocations, exit statuses 0 / 1 / 0 / 1, each JUnit XML copied aside before the next run
could overwrite it. From `evidence/46-02-canary-modes.txt`'s machine-readable block, verbatim:

```
CANARY-ISOLATED-LATEST-RESULT: GREEN
CANARY-ISOLATED-LTS-RESULT: GREEN
CANARY-REUSE-LATEST-RESULT: RED
CANARY-REUSE-LTS-RESULT: RED
CANARY-REUSE-LATEST-FAILURES: 2
CANARY-REUSE-LTS-FAILURES: 2
CANARY1-LEAK-OBSERVED-LATEST: yes
CANARY2-SHADOWING-OBSERVED-LATEST: yes
LTS-MATCHES-LATEST: yes
```

Green under per-compile isolation on both legs. Red under a shared `ContextBase` on both legs, with the same
two testcases failing and zero errors. `LTS-MATCHES-LATEST: yes` closes the research's own Open Question 1 by
measurement rather than by mechanistic argument.

The smoke testcase — which builds its own oracles in BOTH strategies and proves the reuse path still compiles
real Scala 3 and still reports real diagnostics — stayed green in every arm. The two failures are therefore
attributable to symbol-table sharing, not to a broken reuse mechanism.

Canary 2's failure carries dotc's own diagnostic, from `evidence/46-02-canary-modes.txt`, verbatim:

```
-- [E007] Type Mismatch Error: .../Consumer.scala:2:44
2 |object U { val s: c2kf.Sample = c2kf.Sample(1, "x") }
  |                                            ^^^^^^
  |                                            Found:    (Int, String)
  |                                            Required: Int
```

The consumer was handed the real two-argument artifact on `extraClasspath` and typechecked against the
one-argument SOURCE symbol left in memory by an earlier compile instead. This text is byte-identical on both
legs.

Canary 1's failure is the more dangerous shape, because it is the ABSENCE of a diagnostic. Under isolation
step B fails with `Not found: c1lib`; under reuse it compiles cleanly, so dotc emits no error at all:

```
org.opentest4j.AssertionFailedError: [mode=REUSE] canary 1 step B referenced c1lib.Leaked with c1lib NOT on
-classpath and still compiled -- a red here (with the control green) means an earlier compile's symbol leaked
into a later, unrelated one through the shared ContextBase:
Option -d was updated
1 warning found
 ==> expected: <false> but was: <true>
```

### The wall clock, both legs

Order-balanced, warmed, single-JVM, unique package per compile, nothing asserted about the ratio. From
`evidence/46-02-timing.txt`'s machine-readable block, verbatim:

```
TIMING-LATEST-FRESH-AVG-MS: 724
TIMING-LATEST-REUSE-AVG-MS: 143
TIMING-LATEST-RATIO: 5.06
TIMING-LTS-FRESH-AVG-MS: 758
TIMING-LTS-REUSE-AVG-MS: 131
TIMING-LTS-RATIO: 5.79
TIMING-WARMUP-PER-MODE: 4
TIMING-ORDERS-RUN: 2
TIMING-SAME-JVM: yes
```

Reuse is roughly five times faster per compile in warm steady state, on both legs. That is a real,
reproducible finding — an independent re-run of the same benchmark on the same leg minutes later produced
`BENCH-RATIO: 4.93` against the recorded `5.06`. It should not be dismissed because the verdict is NO-GO; it
is the reason the idea was worth a spike at all, and it is the number a future revisit starts from.

Scope honesty about what that buys, per `evidence/46-02-timing.txt`: applied to one test class as the ROADMAP
requires, the saving is about 2.9 s (`RealCompilerRoundTripTest`, 5 compile call sites) to 5.0 s (the heaviest
classes, 8 call sites). Against Phase 45's own measured baselines that is 1.6–3.2 % of the two-module
invocation and 0.09–0.15 % of the 54-minute both-legs gate. The tempting repo-wide number (about 224 call
sites, roughly 130–141 s) describes a rollout this phase's own goal forbids, and is recorded in the timing
evidence only so no later reader reconstructs it and mistakes it for an available saving.

### The gate line

From `evidence/46-02-timing.txt`, verbatim:

```
TIMING-CANARY-GREEN-UNDER-REUSE: no
```

It is `yes` only if BOTH `CANARY-REUSE-LATEST-RESULT` and `CANARY-REUSE-LTS-RESULT` are `GREEN`. Both are
`RED`. This single line is what makes a `GO` structurally unavailable: SPEED-06's own wording requires the
spike be "gated by a canary test proving no cross-compile symbol-table leakage **before being trusted**", and
the canary proves the opposite.

## Grounds

Ordered by weight. Each cites either this phase's own measurement or the dotc source location that explains
it.

**1. Reuse turns `ScalaOracle` from an oracle into a rubber stamp — measured, not predicted.** Canary 2's
shape is `RealCompilerRoundTripTest`'s shape: compile a fixture once, then run every `@Test` with
`extraClasspath = listOf(fixtureOut)`. Under a shared `ContextBase` those consumers resolve the fixture type
from the leftover SOURCE symbol of the setup compile rather than from the emitted TASTY on the classpath
(`CANARY2-SHADOWING-OBSERVED-LATEST: yes`, `evidence/46-02-canary-modes.txt`). In this repo the two shapes
normally MATCH, so such a test would keep passing — while no longer testing the round trip at all. That is
not a performance trade-off; it silently deletes the thing the test exists to check. Canary 1 is the mirror
image: a test could start passing because a symbol it never put on the classpath was quietly available.
Neither direction announces itself.

**2. dotc offers no supported way to purge those symbols between runs, and the persistence is deliberate.**
The only reset primitive is `ContextState.reset()` (`Contexts.scala:1121-1132`), called from
`Compiler.reset()` → `Compiler.newRun` (`Compiler.scala:163-170`). It clears `uniques`,
`uniqueAppliedTypes`, `uniqueNamedTypes`, `sources`, `files` and `comparers`. It does **not** clear
`definitions`, and it does not touch any package class's `decls`. Upstream's intent is visible in
`ContextBase.initialize()`'s explicit `Mode.Interactive` branch preserving `_platform` across runs
(`Contexts.scala:948-957`) and in the REPL's `importPreviousRun`: multi-`Run`-per-`ContextBase` is an
*interactive-mode* design, not a batch-compilation one. There is no API to ask for.

**3. Advancing the runId does not help, and this was measured rather than assumed.** When run N+1 looks up a
symbol whose denotation is `validFor` run N, `Denotations.current` routes to `bringForward`
(`Denotations.scala:752-767`), which keeps the symbol alive iff `stillValid`. `stillValid`
(`SymDenotations.scala:2751-2776`) returns true when the owner's `unforcedDecls` still contains the symbol —
and `ValidForeverFlags` includes `Package` (`Flags.scala:616`), so the owning package class is always still
valid and nothing ever unlinked the run-1 class from its `decls`. The research built the shared-`Compiler`
variant, printed runIds `2 → 3 → 4`, and both leaks reproduced unchanged. Any future attempt phrased as "fix
the runId and re-test" is already refuted.

**4. dotc's own test harness does what `ScalaOracle` already does.** vulpix
(`compiler/test/dotty/tools/vulpix/ParallelTesting.scala`) uses a fresh `Driver`/`ContextBase` per
compilation. The status quo is not a Kettle oversight — it is upstream's own practice for exactly this
workload.

**5. Reuse is not even output-transparent, independently of the leakage.** `ContextBase.settings` is a `val`
(`Contexts.scala:915`), so every reused compile after the first re-sets `-d`/`-classpath` on settings state
that already carries a value and emits a warning for it. Measured on both legs, from
`evidence/46-02-canary-modes.txt`: zero such warnings under isolation on both legs; on the latest leg 2x
`Option -d was updated` and 1x `Option -classpath was updated`; on the LTS leg 2x `Flag -d set repeatedly`,
2x `Flag -classpath set repeatedly` and 2x `Flag -color set repeatedly`. This changes
`ScalaCompileResult.output` and the warning count, which directly breaks the `-Werror` assertions
`RealCompilerRoundTripTest` uses (`RealCompilerRoundTripTest.kt:56, 64`) and any test that asserts on compiler
output text. So even a hypothetical leak-free reuse would still need every such test rewritten.

**6. The two Scala legs disagree about the warning text, which makes the previous ground worse.** 3.9.0 says
`Option -d was updated`; 3.3.8 says `Flag -d set repeatedly` and additionally flags `-color`, which 3.9.0
does not (`evidence/46-02-canary-modes.txt`, `## LTS leg vs. latest leg`). A test asserting on output text or
warning count would get a different answer per leg AND per `Context` strategy. Kettle runs both legs.

**7. This repository has already been burned by exactly this class of shared dotc state.** Phase 45's
`TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake — tracked since Phase 40, present in every full gate run
of Phases 41, 44 and 45 — was root-caused to a JVM-singleton `object` whose `by lazy` dotc-backed loader
accumulated compiler state across every test class in a worker JVM (`45-GATE-EVIDENCE.md`, SC1). Phase 45's
fix was to make dotc state *shorter*-lived, not longer. Deliberately re-introducing longer-lived dotc state
one phase later would be moving against the only measurement this repository has on the subject.

**8. Correctly scoped, the prize is small.** ~2.9–5.0 s per test class, which is 1.6–3.2 % of the
two-module invocation and 0.09–0.15 % of the both-legs gate (`evidence/46-02-timing.txt`). The five-times
ratio is genuinely impressive and genuinely irrelevant at the scope the ROADMAP permits. A risk that
invalidates an oracle is not worth 3 seconds.

## The narrow envelope

Reuse is sound if and only if, within the reusing class, BOTH of these hold:

- **(a)** every compile uses a globally unique package, so no later compile can resolve a name an earlier one
  defined — this is what Canary 1 tests; and
- **(b)** no compile resolves from `extraClasspath` anything the same class also compiled from source — this
  is what Canary 2 tests.

Kettle's oracle usage is *defined* by the pattern (b) excludes. The whole point of `ScalaOracle` in this
project is to compile a Scala 3 consumer against an artifact Kettle produced, having just produced that
artifact; "the thing on the classpath is also the thing we just built" is the test design, not an accident of
it. `RealCompilerRoundTripTest` violates (b) structurally, and the `kettle-tasty-emitter` shape and
ground-truth classes mostly compile against emitted output too.

This phase deliberately did **not** go hunting for a real test class that satisfies the whole envelope. That
search is rollout work, and rollout is what the ROADMAP goal for this phase forbids ("never rolled out as a
repo-wide default"). Naming the envelope is useful; shopping for a class that fits it would be the first step
of the exact rollout the phase was scoped to avoid. A `GO-with-caveats` would have required naming such a
class and arguing why the measured red does not apply to it; no such class was identified, and looking for
one was out of scope, so `GO-with-caveats` is not available on this evidence either.

## What this does not claim

- **The timings are one machine's.** Every millisecond is specific to this host (an x86_64 OpenJDK 21.0.10 on
  an arm64 macOS machine) and its load at the time. The transcript's own noise disclosure is blunt about it:
  the per-order ratios span 3.08x to 11.42x, the fresh series are bimodal, and each reuse window's first
  sample is sometimes an outlier. What travels is the shape — roughly 5x, same magnitude on both legs, same
  band the research's independent standalone probe found — not the two-significant-figure number.
- **The mechanism was never run under JUnit parallel execution.** A shared `ContextBase` asserts
  single-thread affinity (`ContextState.checkSingleThreaded`, `Contexts.scala:1140-1142`:
  `assert(thread == Thread.currentThread(), "illegal multithreaded access to ContextBase")`). Today
  `kettle-testkit` carries no JUnit5 parallel configuration — Phase 45 left only
  `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` class-parallel — so this constraint is latent and
  untested, not cleared.
- **No `MutableScope.unlink` purge was attempted.** `Scopes$MutableScope.unlink(Symbol, Context)` is public
  in the 3.9.0 jar, so a bespoke "walk `run.units` and unlink every top-level symbol from its owner's
  `decls`" pass is constructible. It was not built, and this verdict does not claim it would fail — only that
  it is deep unexported internals with no compatibility contract across the 3.3.8 ↔ 3.9.0 legs this repo
  runs, that it must also chase companion module and module-class symbols, and that it cannot retract types
  already hash-consed into caches that outlive the run.
- **Nothing here says reuse is impossible in general.** It says reuse is unsafe for `ScalaOracle`'s workload,
  and that no supported primitive makes it safe.

## If revisited

The answer changes if any of these becomes true — and the canaries built here are exactly the harness to
re-measure with, at near-zero cost:

1. **dotc gains a supported symbol-purge between runs.** The specific gap is that `ContextState.reset()` does
   not clear `definitions` or package-class `decls`. An upstream API that did — or an official statement that
   `MutableScope.unlink`-based purging is supported across versions — would move ground 2 and reopen the
   question.
2. **`ScalaOracle`'s workload stops being classpath-round-trip-shaped.** If a future test family compiles only
   uniquely-packaged sources and never resolves a just-compiled symbol from `extraClasspath`, it satisfies the
   envelope and the canaries would go green for it. That would be a per-class argument requiring its own
   canary run, never a repo-wide default.
3. **The scoped prize grows by an order of magnitude.** At ~2.9–5.0 s per class the risk/benefit is not close.
   If a single class ever accumulated tens of compiles, the arithmetic would at least be worth redoing —
   though grounds 1, 5 and 6 would still have to be answered, not just outweighed.
4. **`ContextBase.settings` stops being a `val`,** removing the `Option -d was updated` non-transparency and
   with it the independent `-Werror` objection. This alone would not be enough; it removes ground 5, not
   ground 1.

To re-measure, run the committed canaries: `./gradlew :kettle-testkit:test --tests
'dev.kettle.testkit.spike.ContextReuseCanaryTest' -PkettleContextReuseMode=reuse --rerun` (and the same with
`-PscalaTestVersion=3.3.8`). The `--rerun` is load-bearing: `org.gradle.caching=true` will otherwise serve
the task `FROM-CACHE` and reproduce a passing XML without executing anything.
