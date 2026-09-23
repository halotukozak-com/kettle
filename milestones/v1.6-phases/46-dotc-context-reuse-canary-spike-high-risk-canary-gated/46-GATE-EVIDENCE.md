# Phase 46 Gate Evidence — dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated)

**Measured:** 2026-09-22 (plans 46-01 through 46-03) · **Requirement:** SPEED-06 · **Tools:** Gradle 9.6.1,
Java 21 (OpenJDK 21.0.10, Homebrew), Kotlin 2.3.21, Scala 3 matrix: LTS leg 3.3.8 + latest leg 3.9.0.

This is Phase 46's designated closing-plan gate (46-03), backing all four of `ROADMAP.md`'s "### Phase 46"
success criteria. Every quoted line comes from a committed file under
`.planning/phases/46-dotc-context-reuse-canary-spike-high-risk-canary-gated/`, named per quote — never a
paraphrase presented as measurement.

Phase 46 is a spike. Its deliverable is a measured verdict, and the verdict is `NO-GO` — recorded in full in
`46-VERDICT.md`. Three of the four criteria are met outright; SC3's second clause is not met, and that is the
canary gate doing its job rather than a phase failure. Read `## Bookkeeping call` at the end for what that
means for SPEED-06.

---

## SC1 — a canary that demonstrably fails under reuse

**ROADMAP criterion (verbatim, collapsed to one line — the file's hard wraps are layout, not content):**

> 1. A canary test exists that demonstrably FAILS (a real, shown red run) when a symbol from one compiled test source leaks into or silently satisfies a lookup in a later, unrelated compile sharing the reused `Context`.

### Before

No canary existed. `46-RESEARCH.md` had reproduced both leak scenarios in a standalone `Probe.java` against
the 3.9.0 jars, but nothing was committed to the repository, nothing ran inside a Gradle test worker, and the
3.3.8 LTS leg was an explicitly open question (`46-RESEARCH.md` `## Open Questions`, item 1: "all
measurements and both canary transcripts above are **3.9.0 only** ... Do not assert LTS-leg behaviour without
running it").

### After

Plan 46-01 committed `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt`
(`a8761fc6`, `520ce1b7`) — one `@TestInstance(PER_CLASS)` class holding two canaries plus a two-strategy
smoke test, driven by `ContextReuseOracle` (`e0704009`). Each canary keeps its whole sequence inside one
`@Test`, runs an always-isolated control arm first and the arm under test second, and owns a disjoint package
prefix. Both assert on dotc's own diagnostic text, not merely on a success boolean.

Plan 46-02 then ran all four arms for real (`6036cf6e`) and recorded them in
`evidence/46-02-canary-modes.txt`, with the real exit status of each invocation — including the two that
exited non-zero, which are the finding rather than an error worked around.

### Measured

From `evidence/46-02-canary-modes.txt`, `## Machine-readable`, verbatim:

```
CANARY-ISOLATED-LATEST-RESULT: GREEN
CANARY-ISOLATED-LTS-RESULT: GREEN
CANARY-REUSE-LATEST-RESULT: RED
CANARY-REUSE-LTS-RESULT: RED
CANARY-REUSE-LATEST-FAILURES: 2
CANARY-REUSE-LTS-FAILURES: 2
CANARY1-LEAK-OBSERVED-LATEST: yes
CANARY1-LEAK-OBSERVED-LTS: yes
CANARY2-SHADOWING-OBSERVED-LATEST: yes
CANARY2-SHADOWING-OBSERVED-LTS: yes
LTS-MATCHES-LATEST: yes
```

The red run is real and shown, not asserted. From the same file, the JUnit XML testsuite element of Run 2
(latest leg, shared `ContextBase`), verbatim:

```
<testsuite name="dev.kettle.testkit.spike.ContextReuseCanaryTest" tests="3" skipped="0" failures="2" errors="0" timestamp="2026-09-22T11:11:53.875Z" hostname="Bartomiejs-MacBook-Pro-2.local" time="14.004">
```

and its Gradle result, verbatim:

```
* What went wrong:
> There were failing tests. See the report at: file:///Users/bartlomiejkozak/IdeaProjects/kettle/kettle-testkit/build/reports/tests/test/index.html
BUILD FAILED in 16s
57 actionable tasks: 1 executed, 56 up-to-date
```

Canary 2's failure carries dotc's own diagnostic text — the criterion's "silently satisfies a lookup"
direction, where a stale in-memory source symbol beat the real artifact on `extraClasspath`. From
`evidence/46-02-canary-modes.txt`, verbatim:

```
-- [E007] Type Mismatch Error: /var/folders/09/pbm5hfrs7nv_rrjgm6rt3ws40000gn/T/kettle-spike-src18105150536016271762/Consumer.scala:2:44
2 |object U { val s: c2kf.Sample = c2kf.Sample(1, "x") }
  |                                            ^^^^^^
  |                                            Found:    (Int, String)
  |                                            Required: Int
  |
  | longer explanation available when compiling with `-explain`
2 warnings found
1 error found
 ==> expected: <true> but was: <false>
```

Canary 1's failure is the criterion's "leaks into" direction, and its evidence is the ABSENCE of a
diagnostic — under isolation step B fails with `Not found: c1lib`; under reuse it compiles clean. From the
same file, verbatim:

```
org.opentest4j.AssertionFailedError: [mode=REUSE] canary 1 step B referenced c1lib.Leaked with c1lib NOT on -classpath and still compiled -- a red here (with the control green) means an earlier compile's symbol leaked into a later, unrelated one through the shared ContextBase:
Option -d was updated
1 warning found
 ==> expected: <false> but was: <true>
```

Three things make this a real canary rather than a test that merely failed. The control arm (per-compile
isolation) is GREEN on both legs in the same class, so the red is attributable to the strategy. The smoke
testcase — which builds its own oracles in BOTH strategies — stayed green in the reuse arm, so the reuse
path demonstrably still compiles real Scala 3 and still reports real diagnostics; the mechanism is not
broken, the symbol table is shared. And the assertions quote dotc's own text, so they cannot be satisfied by
a typo in the fixture.

`LTS-MATCHES-LATEST: yes` closes `46-RESEARCH.md`'s Open Question 1 by measurement: identical behaviour on
3.3.8, same two testcases failing, same 2/0 failure/error counts, byte-identical `[E007]` text.

## Verdict: PASS

---

## SC2 — scoped to exactly one @TestInstance(PER_CLASS) test class

**ROADMAP criterion (verbatim, collapsed to one line):**

> 2. The `Context`-reuse mechanism is scoped to exactly one `@TestInstance(PER_CLASS)` test class, confirmed by a real diff showing no other test class's `Context` management changed.

### Before

At the phase base `82b72a2b`, seven `@TestInstance(PER_CLASS)` classes existed in the tree (five in
`kettle-compiler-plugin`, two in `kettle-testkit`), and every test class in the repository — 226
`ScalaOracle.compile` call sites across 153 files — obtained its dotc `Context` from `ScalaOracle`, which
creates a fresh `ContextBase` per call.

### After

Two new files in a new package, `kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/`, both `internal`,
in `kettle-testkit`'s own test source set which no other module compiles against. One of them is the single
new `@TestInstance(PER_CLASS)` class. `ScalaOracle.kt` was not edited. The only build-file change adds three
`systemProperty` lines to `:kettle-testkit:test`, all defaulting to the status quo.

### Measured

From `evidence/46-03-gate-and-scope.txt`, `## Machine-readable`, verbatim — every number the output of a
command quoted in full in that file, computed against the code-scope base sha `82b72a2b`:

```
SCOPE-BASE-SHA: 82b72a2b
SCOPE-SCALAORACLE-DIFF-LINES: 0
SCOPE-MAIN-SRC-FILES-CHANGED: 0
SCOPE-TEST-SRC-FILES-CHANGED: 2
SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0
SCOPE-BUILD-FILES-CHANGED: 1
SCOPE-CONTEXTREUSEORACLE-REFERENCING-FILES: 2
SCOPE-BOUNDARY-VIOLATIONS: 0
```

`SCOPE-SCALAORACLE-DIFF-LINES: 0` is the load-bearing one. Zero lines of `git diff` OUTPUT means no diff at
all: `ScalaOracle.kt` is byte-identical to its state at the base. Since `ScalaOracle` is where every other
test class in the repository gets its `Context`, no other test class's `Context` management *can* have
changed — the criterion's clause is satisfied by identity, not by inspection.

The named check the criterion's wording asks for is also in the transcript. All seven pre-existing
`@TestInstance(PER_CLASS)` classes are listed by path (`DataEnumSealedDifferentialTest`,
`DifferentialEquivalenceTest`, `FidelityReachDifferentialTest`, `InnerClassDifferentialTest`,
`NestedClassifierDifferentialTest`, `Http4kConsumerProofTest`, `TargetNameSpikeTest`) and shown absent from
`git diff --name-only 82b72a2b..HEAD`, whose only two `.kt` entries are `spike/ContextReuseCanaryTest.kt` and
`spike/ContextReuseOracle.kt`. Reachability is checked in the other direction too:
`grep -rl 'ContextReuseOracle' kettle-testkit/src` returns exactly those same two files
(`SCOPE-CONTEXTREUSEORACLE-REFERENCING-FILES: 2`) — the mechanism is named by the file that defines it and
the one class that uses it, and by nothing else.

The phase's own test gate ran green over every module affected by the one build file this phase touched, on
both Scala legs. From the same file:

```
GATE-LATEST-RESULT: PASS
GATE-LTS-RESULT: PASS
GATE-LATEST-TESTS: 838
GATE-LTS-TESTS: 838
GATE-FAILURES: 0
GATE-NEW-REGRESSIONS: 0
GATE-CONFIG-CACHE-USED: no
```

124 test classes and 838 tests per leg across `:kettle-testkit:test`, `:kettle-tasty-emitter:test` and
`:kettle-metadata-frontend:test`, `BUILD SUCCESSFUL` both times, `63 actionable tasks: 63 executed` both
times with `grep -c FROM-CACHE` returning `0` — the counts are read from the JUnit XML, and the tasks really
executed rather than being served from the build cache. The single skip per leg is attributed by name in the
transcript to this phase's own `@EnabledIfSystemProperty`-gated benchmark testcase.

## Verdict: PASS

---

## SC3 — a real measured wall-clock comparison, canary green on both configurations

**ROADMAP criterion (verbatim, collapsed to one line):**

> 3. A real measured wall-clock comparison (per-test-method `Context` vs. reused-per-class `Context`) is recorded for that one test class, with the canary green on both configurations before reuse is considered viable.

This criterion has TWO clauses, and they are addressed separately below because the evidence answers them
differently. The weaker one sets the verdict.

### Before

No wall-clock comparison existed in the repository. `46-RESEARCH.md` carried standalone-probe numbers (4.6x
and 3.1x across two orders) from outside a Gradle test worker, on the 3.9.0 leg only, and specified a
six-point methodology for a measurement that would survive scrutiny.

### After

Plan 46-02 added an `@EnabledIfSystemProperty`-gated benchmark testcase to the same class (`f1113bfb`) and
ran it on both legs (`c8e72665`), recording `evidence/46-02-timing.txt`. The benchmark asserts NOTHING about
the ratio — `assertTrue(success)` per compile and "the report file was written" are its only assertions, so a
hardware-dependent speed threshold cannot decide the answer in advance. It is skipped by default, so the
committed suite neither runs nor pays for it.

### Measured

**Clause 1 — the measurement exists, and it is methodologically sound. This clause is MET.** From
`evidence/46-02-timing.txt`, `## Machine-readable`, verbatim:

```
TIMING-LATEST-FRESH-AVG-MS: 724
TIMING-LATEST-REUSE-AVG-MS: 143
TIMING-LATEST-RATIO: 5.06
TIMING-LTS-FRESH-AVG-MS: 758
TIMING-LTS-REUSE-AVG-MS: 131
TIMING-LTS-RATIO: 5.79
TIMING-WARMUP-PER-MODE: 4
TIMING-MEASURED-PER-WINDOW: 8
TIMING-ORDERS-RUN: 2
TIMING-SAME-JVM: yes
TIMING-UNIQUE-PACKAGE-PER-COMPILE: yes
TIMING-CONFIG-CACHE-USED: no
```

All six of the research's methodology points are satisfied and each is stated in the transcript with how the
run satisfied it: both modes inside one JVM so classloading and JIT are shared; four discarded warmup
compiles per mode, so the reuse arm pays its one-time symbol-table population outside every measured window;
both orders run (fresh-first and reuse-first) and both reported rather than one discarded; a unique package
per iteration so the reused arm is never handed a redefinition workload; plain Gradle with no
`--configuration-cache`; and per-compile averages, not just totals.

It is reproducible: an independent re-run of the same benchmark on the same leg minutes later produced
`BENCH-RATIO: 4.93` against the recorded `5.06`. Its noise is disclosed rather than smoothed — the per-order
ratios span 3.08x to 11.42x, the fresh series are bimodal, and each reuse window's first sample is sometimes
an outlier; the transcript names both sources and points at the combined per-leg ratio as the durable number.
The scope-honest reading is also in the transcript: applied to one test class as the ROADMAP requires, the
saving is ~2.9–5.0 s, which is 1.6–3.2 % of the two-module invocation and 0.09–0.15 % of Phase 45's 54-minute
both-legs gate. The repo-wide extrapolation (~224 call sites, ~130–141 s) is computed there and then
explicitly ruled out as describing a rollout this phase's goal forbids.

**Clause 2 — "with the canary green on both configurations before reuse is considered viable". This clause is
NOT MET.** From `evidence/46-02-timing.txt`, verbatim:

```
TIMING-CANARY-GREEN-UNDER-REUSE: no
```

That line is derived mechanically, not judged: it is `yes` only if BOTH `CANARY-REUSE-LATEST-RESULT` and
`CANARY-REUSE-LTS-RESULT` in `evidence/46-02-canary-modes.txt` are `GREEN`. Both are `RED` (see SC1). The
canary is green under per-compile isolation on both legs and red under reuse on both legs, so it is green on
one configuration, not both.

**What the unmet clause means.** Read the criterion's own sentence: the canary must be green on both
configurations "before reuse is **considered viable**". The clause is a precondition on viability, not a
deliverable the phase failed to produce. Everything it asks to be built was built and run; the precondition
came back negative. That is the canary gate working exactly as designed — the whole reason SPEED-06 requires
one is to find out, before anything is trusted, whether reuse leaks. It does, so reuse is not viable, and
`46-VERDICT.md` records `NO-GO` accordingly.

Rendering this as a single word would claim something the evidence denies in one direction or hide a real,
complete measurement in the other. So: the measurement clause is fully met and independently reproduced; the
viability clause is not met and cannot be met without an upstream change to dotc; and the honest aggregate is
PARTIAL.

## Verdict: PARTIAL

---

## SC4 — a written verdict, explicitly not repo-wide

**ROADMAP criterion (verbatim, collapsed to one line):**

> 4. A written verdict (GO / NO-GO / GO-with-caveats) is recorded, stating explicitly that the mechanism is NOT applied repo-wide — matching the research's own recommendation.

### Before

No verdict document existed. `46-RESEARCH.md`'s `## Verdict Input` section recommended NO-GO on seven
grounds and described a `GO-with-caveats` envelope, but a research recommendation is an input to a decision,
not the decision.

### After

`46-VERDICT.md` exists in this phase directory as a standalone document — readable on its own, without the
GSD scaffolding around it. It states the question, names its three evidence files, renders exactly one
verdict line, and carries the required `## Not applied repo-wide` section, plus `## What was built`,
`## What was measured`, `## Grounds` (eight, ordered by weight, each citing either this phase's own
measurement or the dotc source location that explains it), `## The narrow envelope`, `## What this does not
claim` and `## If revisited`.

### Measured

Its verdict line, verbatim from `46-VERDICT.md`:

```
## Verdict: NO-GO
```

Its explicit not-repo-wide statement, verbatim from `46-VERDICT.md`'s `## Not applied repo-wide` section:

```
The mechanism is **NOT applied repo-wide**, and was never applied anywhere outside its own spike.
```

and, in the same section, the concrete backing rather than an assurance — that bullet cites
`evidence/46-03-gate-and-scope.txt`'s `SCOPE-SCALAORACLE-DIFF-LINES: 0` and explains what a zero-line diff
output means, rather than simply asserting the file was left alone:

    - `ScalaOracle` is **unchanged**. From `evidence/46-03-gate-and-scope.txt`:
      SCOPE-SCALAORACLE-DIFF-LINES: 0
      Zero lines of diff output against the phase base `82b72a2b` means the file has no diff at all — it is
      byte-identical.

The verdict is computed from the evidence, not chosen in advance. Its own derivation reads
`TIMING-CANARY-GREEN-UNDER-REUSE: no` first and notes that a `GO` is therefore structurally unavailable,
because SPEED-06's wording is "gated by a canary test proving no cross-compile symbol-table leakage **before
being trusted**". Between the two remaining options it argues `NO-GO` over `GO-with-caveats` from the
committed measurements: `GO-with-caveats` would have required naming a concrete, real test class in this
repository satisfying the whole envelope and explaining why the measured red does not apply to it; no such
class was identified, and searching for one is the rollout the ROADMAP goal forbids.

It also matches the research's own recommendation, which the criterion asks for explicitly:
`46-RESEARCH.md` `## Verdict Input` opens "**Recommended verdict: NO-GO**". The phase reached it by
measurement rather than by deference — the canaries were run on both legs, and a green reuse arm would have
been recorded as a headline finding rather than re-run.

## Verdict: PASS

---

## Frozen boundary

Carried from `evidence/46-03-gate-and-scope.txt`'s computed list, which quotes every command in full against
the code-scope base sha `82b72a2b`. Twelve files changed across the whole phase; nine are `.planning/**`. The
three outside `.planning/**` are:

```
kettle-testkit/build.gradle.kts
kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt
kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseOracle.kt
```

**Zero `kettle-*/src/main` files changed, anywhere in the repository.** Stated explicitly because the
criterion and the requirement both turn on it: `SCOPE-MAIN-SRC-FILES-CHANGED: 0`, and the stronger
per-file result `SCOPE-SCALAORACLE-DIFF-LINES: 0` — `ScalaOracle.kt` is byte-identical to its base state.
`SCOPE-BUILD-FILES-CHANGED: 1` (`kettle-testkit/build.gradle.kts`, eleven added lines inside `tasks.test`,
zero deleted, quoted in full in the transcript). `SCOPE-BOUNDARY-VIOLATIONS: 0` — nothing outside {the two
spike files, that build file, `.planning/**`} appears in the diff, so the escalation to
`scripts/blanket-gate.sh` the plan reserved was not triggered.

## New findings

Four, none of which `46-RESEARCH.md` predicted. Each is named here rather than absorbed into another
section's prose.

**Finding 1 — the two Scala legs word the shared-settings warning differently, and count it differently.**
The research predicted `Option -d was updated` / `Option -classpath was updated` under reuse and found it on
3.9.0. The 3.3.8 leg instead emits `Flag -d set repeatedly` / `Flag -classpath set repeatedly` / `Flag -color
set repeatedly` — different text, one extra warned flag, a different total
(`evidence/46-02-canary-modes.txt`, `## LTS leg vs. latest leg` and `## Compiler-warning noise under reuse`).
No verdict changes, but it sharpens ground 5 of the verdict: a test asserting on compiler output text or
warning count would get a different answer per leg AND per `Context` strategy, and Kettle runs both legs. It
is also independent corroboration that the LTS runs genuinely used a different compiler build — the same
source produced different compiler prose.

**Finding 2 — the measured ratio is materially higher than the research's own prior, and noisier.** The
research's standalone probe found 4.6x and 3.1x across its two orders. This phase's in-worker, order-balanced
benchmark found `TIMING-LATEST-RATIO: 5.06` and `TIMING-LTS-RATIO: 5.79`, with per-order ratios spanning
3.08x to 11.42x and a discarded pre-commit validation run at 7.59x. The magnitude band matches; the
two-significant-figure number does not reproduce, and `evidence/46-02-timing.txt` says so rather than
presenting a stable-looking average. Anyone quoting "5x" should quote the spread with it.

**Finding 3 — Gradle's build cache can serve an evidence run, and an undeclared report output makes that
invisible.** `org.gradle.caching=true` (`gradle.properties:3`) made plan 46-02's literal first command line
return `> Task :kettle-testkit:test FROM-CACHE / BUILD SUCCESSFUL in 3s`, reproducing a passing JUnit XML
without executing a JVM. Worse, because the benchmark report is not a declared task output, a cache-restored
run reproduces `skipped="0" failures="0"` in the XML while the report file stays absent. Every invocation in
plan 46-02 therefore carries `--rerun`, disclosed in both transcripts. This is a general hazard for any
future evidence-producing plan in this repository, not a Phase 46 quirk. (Plan 46-03's own three-module gate
used `--rerun-tasks` and verified `grep -c FROM-CACHE` returns `0` on both legs rather than assuming it.)

**Finding 4 — the plan's own git pathspecs silently under-report.** `git diff --name-only <base>..HEAD --
'kettle-*/src/test'` returns EMPTY on git 2.47.0 even though two files in that tree changed, because a
pathspec containing a wildcard is matched against the whole path with `*` not crossing `/` and is not treated
as a directory prefix. The same form was used for the `src/main` check, where an empty result is the answer
the phase wants — i.e. it was an unfalsifiable zero. `evidence/46-03-gate-and-scope.txt` shows the false
negative, the three working alternatives, and recomputes both numbers with `'kettle-*/src/main/*'` and
`'kettle-*/src/test/*'`. The conclusion is unchanged (`SCOPE-MAIN-SRC-FILES-CHANGED: 0` is real), but it now
rests on a command that could have failed. The same correction applies retroactively to `46-01-SUMMARY.md`'s
scope check.

**Not a finding, but worth stating so it is not mistaken for one:** the canaries going red under reuse is not
a discovery — `46-RESEARCH.md` predicted both scenarios by mechanism and had reproduced them standalone. What
is new is that they are now committed, executed inside a real Gradle test worker, and confirmed on the LTS
leg (`LTS-MATCHES-LATEST: yes`), which the research had explicitly refused to assert without running.

## Carried-forward risks

| Risk | Status |
|---|---|
| **A shared `ContextBase` is thread-affine.** `ContextState.checkSingleThreaded` (`Contexts.scala:1140-1142`) asserts `thread == Thread.currentThread()`. A per-class shared `ContextBase` would trip it under JUnit5 parallel execution. | **LATENT, not cleared.** `kettle-testkit` carries no parallel configuration — Phase 45 left only `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend` class-parallel and everything else sequential — so the constraint was never exercised. It is recorded in `46-VERDICT.md` `## What this does not claim`. It becomes live only if someone both parallelizes `kettle-testkit` and revisits reuse; the NO-GO makes the second unlikely, but the risk is not retired. |
| **Reuse is not output-transparent.** `ContextBase.settings` is a `val` (`Contexts.scala:915`), so every reused compile after the first re-sets `-d`/`-classpath` and warns, changing `ScalaCompileResult.output` and the warning count. | **MEASURED AND CARRIED.** Zero such warnings under isolation on both legs; non-zero under reuse on both legs (`evidence/46-02-canary-modes.txt`, `## Compiler-warning noise under reuse`). It breaks the `-Werror` assertions at `RealCompilerRoundTripTest.kt:56, 64` independently of the leakage, so even a hypothetical leak-free reuse would still need those tests rewritten. Ground 5 of the verdict. Nothing in this phase addresses it and nothing needs to, since reuse is not adopted. |

No new risk is introduced by this phase. The default arm is isolation, the mechanism is `internal` to one
test source set, and `ScalaOracle` is byte-unchanged — there is nothing to roll back and nothing to opt out
of.

## Bookkeeping call

**SPEED-06's literal wording, quoted from `.planning/REQUIREMENTS.md`:**

> `dotc` `Context` reuse is spiked for `ScalaOracle`, scoped to a single `@TestInstance(PER_CLASS)` test
> class, gated by a canary test proving no cross-compile symbol-table leakage before being trusted

**Decision: TICK. SPEED-06 is ticked `[x]`/Validated.**

The reasoning, because this requirement is unlike its four SPEED siblings and the difference is the whole
argument. SPEED-01 through SPEED-05 each name an outcome the mechanism must achieve — a single `check`
command, concurrent legs, a fixed flake, parallel execution *enabled*, the configuration cache *enabled and
verified compatible* — and Phase 45 correctly left SPEED-04 and SPEED-05 Pending because their outcomes were
measured short. SPEED-06 names no such outcome. Read the sentence again: it asks that `Context` reuse **be
spiked**, that the spike **be scoped** to a single `@TestInstance(PER_CLASS)` test class, and that it **be
gated by a canary** proving no leakage **before being trusted**. It does not ask for the mechanism to work,
and it does not ask for reuse to be adopted. Taken literally, all three of its clauses are satisfied:

- *is spiked for `ScalaOracle`* — yes. `ContextReuseOracle` compiles real Scala 3 through
  `Driver.process(String[], Contexts$Context)` over a shared or per-compile `ContextBase`, against
  `ScalaOracle`'s own resolved oracle classpath, and was measured at `TIMING-LATEST-RATIO: 5.06` /
  `TIMING-LTS-RATIO: 5.79` on a real, order-balanced, warmed, single-JVM benchmark.
- *scoped to a single `@TestInstance(PER_CLASS)` test class* — yes, proved from git rather than asserted:
  `SCOPE-SCALAORACLE-DIFF-LINES: 0`, `SCOPE-MAIN-SRC-FILES-CHANGED: 0`, `SCOPE-TEST-SRC-FILES-CHANGED: 2`,
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`, `SCOPE-CONTEXTREUSEORACLE-REFERENCING-FILES: 2`
  (`evidence/46-03-gate-and-scope.txt`), with all seven other `@TestInstance(PER_CLASS)` classes named and
  shown absent from the phase diff. SC2 `## Verdict: PASS`.
- *gated by a canary test proving no cross-compile symbol-table leakage before being trusted* — yes, and this
  is the clause a NO-GO satisfies most completely rather than least. Two canaries exist, both green under
  isolation and both red under reuse on both Scala legs, with dotc's own diagnostic text on record
  (`CANARY-REUSE-LATEST-RESULT: RED`, `CANARY-REUSE-LTS-RESULT: RED`, `LTS-MATCHES-LATEST: yes`). The gate
  ran, it returned a negative, and the mechanism was consequently not trusted: `TIMING-CANARY-GREEN-UNDER-REUSE:
  no` → `46-VERDICT.md` `## Verdict: NO-GO` → nothing adopted, `ScalaOracle` byte-unchanged. A requirement
  that asks for a gate is satisfied by a gate that fires.

What WOULD have blocked the tick, checked explicitly and none of them true: a missing red/green pair (SC1 is
PASS, four real invocations with real exit statuses 0/1/0/1); a missing wall-clock measurement (SC3's
measurement clause is met, six-point methodology, independently reproduced at 4.93 vs 5.06); a scope proof
that fails (SC2 is PASS, every number independently recomputed from git by this plan's own verification); or
a verdict that is not written down (SC4 is PASS, `46-VERDICT.md` exists as a standalone document with exactly
one verdict line).

SC3's `PARTIAL` is deliberately not treated as a gate on this tick, and the reason is the difference above:
SC3's unmet half is the viability precondition, and SPEED-06's wording asks for the gate rather than for
viability. Reading it the other way would mean a requirement that mandates a canary can only be satisfied by
a canary that stays green — which would make the gate decorative and would have made the honest answer
unrecordable. The measured reality a future reader needs is stated plainly and is in the requirement line
itself: the spike exists, it is correctly scoped, it is ~5x faster, it leaks on both legs, and the verdict is
NO-GO with nothing adopted.

**SPEED-04 and SPEED-05 are untouched by this phase.** Both were left honestly `[ ]`/Pending by Phase 45 with
their measured gaps named (`PARALLEL-SPEEDUP-RATIO: 0.95`; `GATE-CC-OPTIN-MODE: flag-only` plus
`CC-RUN2-REUSED-CACHE: no`). Nothing in Phase 46 touches JUnit5 parallel configuration or the configuration
cache, and their Traceability rows stay `Pending`.

Summary: 1 of 1 requirement ticked. The `[x]` count moves by exactly 1, from 8 to 9.

## Phase 46's real outcome, in one paragraph

The mechanism works and is fast — about 5x per compile, on both Scala legs, measured properly. It is also
unsafe for `ScalaOracle`'s workload, and unsafe in a way that has no fix available from outside dotc: the
shared `Definitions` that makes it fast is the shared `Definitions` that lets one compile's symbols answer a
later compile's lookups, `ContextState.reset()` does not clear it, advancing runIds does not help, and there
is no supported purge API. The failure mode is silent in both directions — a test can pass because a symbol
leaked in, or pass while typechecking against a stale source symbol instead of the artifact it was supposed
to verify. Phase 46 therefore closes with the mechanism built, measured, canary-gated, refused, and confined
to two `internal` test files that nothing in the build ever activates.
