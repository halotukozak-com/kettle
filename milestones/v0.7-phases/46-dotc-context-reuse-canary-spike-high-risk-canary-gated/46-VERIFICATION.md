---
phase: 46-dotc-context-reuse-canary-spike-high-risk-canary-gated
verified: 2026-09-22T12:05:00Z
status: passed
score: 7/7 goal truths verified (ROADMAP SC ledger independently confirmed as SC1 PASS / SC2 PASS / SC3 PARTIAL / SC4 PASS — exactly as the phase reported it)
re_verification:
  previous_status: none
  note: "First independent check; the phase ran across three plans via gsd-executor, not through execute-phase, so no prior VERIFICATION.md existed."
independent_reruns:
  - run: "Canary, latest leg (3.9.0), isolated — `--rerun`"
    result: "exit 0, failures=0 errors=0 — GREEN, matches CANARY-ISOLATED-LATEST-RESULT"
  - run: "Canary, latest leg (3.9.0), reuse — `--rerun`"
    result: "exit 1, failures=2 errors=0, smoke testcase PASSED — RED, matches CANARY-REUSE-LATEST-RESULT; dotc's `[E007] Found: (Int, String) / Required: Int` and canary 1's `Option -d was updated / 1 warning found` reproduced verbatim"
  - run: "Canary, LTS leg (3.3.8), isolated — `--rerun`"
    result: "exit 0, failures=0 errors=0 — GREEN, matches CANARY-ISOLATED-LTS-RESULT"
  - run: "Canary, LTS leg (3.3.8), reuse — `--rerun`"
    result: "exit 1, failures=2 errors=0 — RED, matches CANARY-REUSE-LTS-RESULT; leg-specific `Flag -d / -classpath / -color set repeatedly` reproduced, confirming a genuinely different compiler build, LTS-MATCHES-LATEST: yes independently confirmed"
  - run: "Wall-clock benchmark, latest leg — `-PkettleContextReuseBench=true --rerun`"
    result: "BENCH-FRESH-AVG-MS 760 / BENCH-REUSE-AVG-MS 100 / BENCH-RATIO 7.64 — direction and magnitude reproduced (reuse several times faster); the exact multiple did not reproduce, exactly as the phase's own noise disclosure predicts"
  - run: "Three-module gate, latest leg — `:kettle-testkit:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test --rerun-tasks`"
    result: "BUILD SUCCESSFUL in 3m 17s, `63 actionable tasks: 63 executed`, `grep -c FROM-CACHE` = 0; JUnit XML recount 50/244 + 59/506 + 15/88 = 124 classes / 838 tests / 0 failures / 0 errors / 1 skip — cell-for-cell identical to GATE-LATEST-* "
observations:
  - "46-VERDICT.md opens by promising that `every number and quote below comes from one of these three [evidence] files`, but its reproducibility number `BENCH-RATIO: 4.93` lives in 46-02-SUMMARY.md, not in any evidence/ file. The number is real and committed — the sourcing sentence is overstated by one citation."
  - "The reproducibility check cites the closest repeat (4.93 vs 5.06). The phase's own timing evidence discloses a 7.59 repeat, and this verification measured 7.64. The observed spread across five runs is 4.93-7.64, all on one machine. The verdict's `roughly 5x` headline understates the spread; 46-GATE-EVIDENCE.md Finding 2 (`Anyone quoting 5x should quote the spread with it`) already says so, so this is a wording asymmetry between the two documents, not an unrecorded fact. No verdict turns on it."
  - "Repo-wide call-site count is `226 across 153 files` in 46-VERDICT.md and `about 224` in evidence/46-02-timing.txt. Cosmetic, and it qualifies a number both documents explicitly rule out of the verdict."
  - "The SPEED-06 tick rests on a reading of the requirement's third clause (`gated by a canary test proving no cross-compile symbol-table leakage before being trusted`) as requiring a gate that fires, not a gate that comes back green. A narrower reading is available and would leave SPEED-06 Pending. The phase states its reading in full in 46-GATE-EVIDENCE.md `## Bookkeeping call` and inline in REQUIREMENTS.md, so a future reader can re-litigate it from the record. See `Advisory items` below."
  - "Running the three-module gate regenerates four untracked stale-evidence directories under .planning/phases/{38,39,40,40.1}-* — reproduced by this verification exactly as 46-03 documented, and removed the same way (rm -rf on those four paths, no git clean). Working tree clean afterwards."
---

# Phase 46: dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated) — Verification Report

**Phase Goal (ROADMAP.md):** "A real, measured go/no-go verdict exists on reusing a single `dotc` `Context`
across `ScalaOracle` test compilations, scoped to exactly one `@TestInstance(PER_CLASS)` test class and gated
by a canary proving no cross-compile symbol-table leakage — never rolled out as a repo-wide default."

**Verified:** 2026-09-22 · **Status:** passed · **Re-verification:** No — initial, independent check
**Verified at:** `996fddba` (working tree clean) · **Phase base:** `82b72a2b`

This verification did not trust the SUMMARY, VERDICT or GATE-EVIDENCE files. Every load-bearing claim below
was re-derived from the repo — git blob hashes, `git diff`/`git log` over the real phase range, and the two
new spike source files read in full — plus **six live Gradle runs executed for this report**: all four canary
arms (both `Context` strategies x both Scala legs), the wall-clock benchmark, and the full three-module gate.

**A spike phase's deliverable is a verdict, not a working mechanism.** This report judges whether Phase 46
produced a real, measured, canary-gated GO/NO-GO decision — not whether `Context` reuse turned out viable. A
well-evidenced NO-GO is a successful outcome here.

---

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A canary exists that demonstrably FAILS under reuse, with a real shown red run | ✓ VERIFIED | Re-ran it: exit 1, `failures="2" errors="0"` on both legs. Not narrated — reproduced. |
| 2 | The canary is GREEN under the current/default (isolated) strategy, so the red is attributable to the strategy | ✓ VERIFIED | Re-ran both legs: exit 0, `failures="0" errors="0"`. The in-class always-isolated control arm and the two-strategy smoke testcase both pass in the red runs too. |
| 3 | Real dotc diagnostic text is captured, not paraphrased | ✓ VERIFIED | Reproduced verbatim from my own JUnit XML: `[E007] Type Mismatch Error ... Found: (Int, String) / Required: Int`, and canary 1's absence-of-diagnostic shape (`Option -d was updated / 1 warning found / expected: <false> but was: <true>`). |
| 4 | The mechanism is scoped to exactly one `@TestInstance(PER_CLASS)` class; no other test class's `Context` management changed | ✓ VERIFIED | Git-proved by me, not read off the transcript. See SC2 below. |
| 5 | A real, non-vacuous wall-clock comparison is recorded | ✓ VERIFIED | Methodology verified **in the source**, not just in prose; benchmark re-run independently. See SC3 below. |
| 6 | A written GO/NO-GO verdict exists, derived from the evidence, stating explicitly it is NOT repo-wide | ✓ VERIFIED | `46-VERDICT.md` renders one verdict line, derives it from `TIMING-CANARY-GREEN-UNDER-REUSE: no`, and carries a dedicated `## Not applied repo-wide` section. |
| 7 | Nothing was rolled out repo-wide; the default checkout behaves exactly as before | ✓ VERIFIED | `ScalaOracle.kt` blob-identical; build defaults are isolation-on/bench-off; a no-flags run of the class is green. |

**Score: 7/7 truths verified.**

---

## SC-by-SC Independent Re-derivation

### SC1 — a canary that demonstrably fails under reuse → **PASS** (confirmed)

The phase claims four invocations with exit statuses 0 / 1 / 0 / 1. I ran all four again at `996fddba`:

| Leg | Mode | My exit | My XML | Phase's recorded result |
|-----|------|---------|--------|------------------------|
| 3.9.0 | isolated | 0 | `failures="0" errors="0"` | `CANARY-ISOLATED-LATEST-RESULT: GREEN` ✓ |
| 3.9.0 | reuse | 1 | `failures="2" errors="0"` | `CANARY-REUSE-LATEST-RESULT: RED`, 2 failures ✓ |
| 3.3.8 | isolated | 0 | `failures="0" errors="0"` | `CANARY-ISOLATED-LTS-RESULT: GREEN` ✓ |
| 3.3.8 | reuse | 1 | `failures="2" errors="0"` | `CANARY-REUSE-LTS-RESULT: RED`, 2 failures ✓ |

In both reuse runs, the two failing testcases are exactly canary 1 and canary 2; the smoke testcase
(`both context strategies compile real Scala 3 and report real diagnostics`, which builds its own oracles in
BOTH strategies) **passed**. That is what makes the red attributable to symbol-table sharing rather than to a
broken reuse mechanism, and it reproduced.

The dotc text is real. From **my own** JUnit XML on the latest leg:

```
-- [E007] Type Mismatch Error: .../Consumer.scala:2:44
2 |object U { val s: c2kf.Sample = c2kf.Sample(1, "x") }
  |                                            ^^^^^^
  |                                            Found:    (Int, String)
  |                                            Required: Int
```

and canary 1's harder-to-fake shape — the *absence* of a diagnostic, with the leak announced only by the
shared-settings warning:

```
[mode=REUSE] canary 1 step B referenced c1lib.Leaked with c1lib NOT on -classpath and still compiled ...
Option -d was updated
1 warning found
 ==> expected: <false> but was: <true>
```

The `LTS-MATCHES-LATEST: yes` claim is independently confirmed — and corroborated by a detail that cannot be
faked from one leg: my 3.3.8 run emitted `Flag -d set repeatedly` / `Flag -classpath set repeatedly` /
`Flag -color set repeatedly` where 3.9.0 emits `Option -d was updated`. Different compiler prose from
identical source means the LTS runs genuinely used a different compiler build.

**The canaries are also substantive as source**, not just as transcripts. Reading
`ContextReuseCanaryTest.kt` (382 lines): each canary keeps its whole sequence inside one `@Test` (no
method-order dependency), runs an always-isolated control arm first with an explicit "a red control means the
fixture is broken" message, owns a disjoint package prefix (`c0*`/`c1*`/`c2*`), and asserts on dotc's own
text (`Not found: c1lib`) rather than on a bare success boolean. Canary 2 builds its artifact through a
separate always-isolated oracle and never puts the stale output directory on any classpath — so what it
catches is in-memory symbol shadowing, not classpath precedence. `ContextReuseOracle.kt` (171 lines) is a real
reflective dotc driver: the only difference between the two strategies is `newContextBase()` per compile
versus a held `reusedBase`, so the comparison is one code path, not two programs.

### SC2 — scoped to exactly one `@TestInstance(PER_CLASS)` test class → **PASS** (confirmed)

Every scope number re-derived by me from git, against the phase base `82b72a2b` (confirmed an ancestor of
HEAD):

| Claim | Phase's number | My independent check |
|-------|---------------|----------------------|
| `ScalaOracle.kt` byte-unchanged | `SCOPE-SCALAORACLE-DIFF-LINES: 0` | **Stronger than a zero-line diff:** blob `43ad587dda499889d5bca986bb2483f760ad6bc0` at `82b72a2b`, the same blob at `HEAD`, and `git hash-object` on the working-tree file returns the same hash. Byte-identical, proven three ways. |
| No production source changed | `SCOPE-MAIN-SRC-FILES-CHANGED: 0` | `git diff --name-only 82b72a2b..HEAD \| grep '/src/main/'` → 0 |
| Only two test sources changed | `SCOPE-TEST-SRC-FILES-CHANGED: 2` | The full diff has exactly 18 paths; 15 are `.planning/**`; the 3 others are `kettle-testkit/build.gradle.kts` and the two `spike/` files. |
| No pre-existing test class touched | `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0` | The 7 pre-existing `PER_CLASS` classes (5 in `kettle-compiler-plugin`, `Http4kConsumerProofTest`, `TargetNameSpikeTest`) are all absent from the diff. Confirmed by listing them from the tree myself. |
| The mechanism is reachable from nothing else | `SCOPE-CONTEXTREUSEORACLE-REFERENCING-FILES: 2` | `grep -rl ContextReuseOracle kettle-testkit/src` → exactly the defining file and the one class that uses it. Both types are `internal`, in `kettle-testkit`'s own test source set. |
| One build-file change, defaulting to the status quo | `SCOPE-BUILD-FILES-CHANGED: 1` | Read the diff: 11 added lines, 0 deleted, inside `tasks.test`. `providers.gradleProperty("kettleContextReuseMode").getOrElse("isolated")` and `...Bench").getOrElse("false")`. A checkout with no flags gets isolation and no benchmark — which my no-flags run confirmed behaviourally. |

`SCOPE-SCALAORACLE-DIFF-LINES: 0` is load-bearing and it holds: since `ScalaOracle` is where every other test
class in the repo obtains its `Context`, no other test class's `Context` management *can* have changed.

The three-module gate is also independently reproduced. My run: `BUILD SUCCESSFUL in 3m 17s`,
`63 actionable tasks: 63 executed`, `grep -c FROM-CACHE` = **0**, and a fresh XML recount of
50/244 + 59/506 + 15/88 = **124 classes / 838 tests / 0 failures / 0 errors / 1 skip** — cell-for-cell the
recorded table, with the single skip being this phase's own `@EnabledIfSystemProperty`-gated benchmark.

### SC3 — real measured wall-clock comparison, canary green on both configurations → **PARTIAL** (confirmed)

**The measurement clause is met, and the methodology is real — verified in the source, not just in the
transcript's prose.** Reading the benchmark testcase itself: both oracles are constructed inside one `@Test`
so they share the worker JVM (`TIMING-SAME-JVM`); `BENCH_WARMUP = 4` discarded compiles per mode before any
window; four windows of `BENCH_MEASURED = 8` in the order fresh/reuse/reuse/fresh, i.e. both orders really run
and both are reported; every compile gets a package name (`bwfresh0..3`, `bwreuse0..3`, `b<window>w<index>`)
that no other compile in the JVM uses, so the reuse arm is never handed a redefinition workload; and the only
assertions are `assertTrue(result.success)` per compile plus "the report file was written" — **nothing is
asserted about the ratio**, so no hardware-dependent threshold can decide the answer in advance. The recorded
arithmetic also checks out: 724/143 = 5.06 and 758/131 = 5.79, and all four per-order ratios (9.58 / 3.08 /
3.90 / 11.42) recompute correctly from the printed window averages.

I re-ran the benchmark myself: `BENCH-FRESH-AVG-MS: 760`, `BENCH-REUSE-AVG-MS: 100`, **`BENCH-RATIO: 7.64`**.
The *direction and magnitude* reproduce robustly (reuse is several times faster; ~760 ms vs ~100 ms per
compile). The *two-significant-figure number* does not — the spread across five repeats on this machine is
now 4.93 / 5.06 / 5.79 / 7.59 / 7.64. That is precisely what the phase's own noise disclosure predicts
("the exact multiple is not stable to two significant figures on this hardware and is not claimed to be"),
and `46-GATE-EVIDENCE.md` Finding 2 says outright that anyone quoting 5x should quote the spread with it. See
`Advisory items` for the one place the two documents drift apart on this.

**The viability clause is not met, and it is correctly recorded as not met.**
`TIMING-CANARY-GREEN-UNDER-REUSE: no` is derived mechanically (it is `yes` only if both reuse-arm results are
GREEN; both are RED), and I confirmed both reuse arms RED by re-running them. Marking SC3 PARTIAL rather than
collapsing it to PASS or FAIL is the honest rendering: everything the criterion asked to be *built and
measured* was built and measured; the precondition it names came back negative.

### SC4 — a written verdict, explicitly not repo-wide → **PASS** (confirmed)

`46-VERDICT.md` exists as a standalone document with exactly one verdict line (`## Verdict: NO-GO`) and a
dedicated `## Not applied repo-wide` section stating "The mechanism is **NOT applied repo-wide**, and was
never applied anywhere outside its own spike."

**It derives the verdict rather than asserting it.** The derivation is traceable and I followed it: it reads
`TIMING-CANARY-GREEN-UNDER-REUSE: no` first and concludes a `GO` is structurally unavailable because
SPEED-06's own wording gates on a canary "before being trusted"; it then argues NO-GO over `GO-with-caveats`
on the ground that `GO-with-caveats` would require naming a real repository test class satisfying the whole
safety envelope, that no such class was identified, and that shopping for one is the rollout the phase's goal
forbids. Its eight grounds each cite either this phase's own measurement or a dotc source location
(`Contexts.scala:1121-1132` for `ContextState.reset()` not clearing `definitions`; `Flags.scala:616` for
`Package` in `ValidForeverFlags`; `Contexts.scala:915` for `settings` being a `val`). It is also
intellectually honest in the other direction: it records the ~5x speed win prominently as a real finding
rather than burying it, carries a `## What this does not claim` section that names three things the phase did
NOT establish (thread-affinity untested, no `MutableScope.unlink` purge attempted, timings are one machine's),
and a `## If revisited` section with four concrete conditions that would reopen the question.

I found no place where the verdict overstates its evidence. The one sourcing overstatement is cosmetic and is
recorded under `Advisory items`.

---

## Requirements Coverage

| Requirement | Source | Status on disk | Independent assessment |
|-------------|--------|----------------|------------------------|
| SPEED-06 | Plans 46-01/02/03; REQUIREMENTS.md line 66 | `[x]` Validated; Traceability row `Validated`; coverage 9/11 | ✓ SATISFIED, with a documented interpretive call — see below |

**Bookkeeping hygiene: confirmed clean.** `git log 82b72a2b..HEAD -- REQUIREMENTS.md ROADMAP.md STATE.md`
returns exactly two commits: `826bc4f9` (the *plan-phase* commit, which added Phase 46's plan list to ROADMAP
before execution) and `93433f0e` (**plan 46-03 Task 3**, the closing bookkeeping commit). Neither 46-01 nor
46-02 touched any bookkeeping file — the `[x]`-too-early hazard this repo has been bitten by before did not
recur here. Counts are consistent across all three files: `[x]` 8 → 9, SPEED-04/SPEED-05 untouched and still
`Pending` with their Phase 45 gaps intact, Progress table row `46. ... 3/3 Complete 2026-09-22`.

**On the SPEED-06 tick, having read the requirement's literal text myself:**

> `dotc` `Context` reuse is spiked for `ScalaOracle`, scoped to a single `@TestInstance(PER_CLASS)` test
> class, gated by a canary test proving no cross-compile symbol-table leakage before being trusted

Clauses 1 and 2 are unambiguously satisfied and I verified both independently (a real reflective dotc driver
measured on a real benchmark; scope proved from git blob hashes). Clause 3 is where the judgment sits. The
phase reads it as *"a gate must exist and must fire before the mechanism is trusted"* — satisfied, since the
gate fired RED and nothing was trusted. A narrower reading is available: *"a canary that proves there is no
leakage"*, i.e. one that comes back green, under which SPEED-06 would stay Pending.

I judge the tick **defensible**, for the reason the phase itself gives and which I checked against the
sibling requirements: SPEED-01..05 each name an outcome the mechanism must *achieve* (a single `check`
command, concurrent legs, a fixed flake, parallel execution *enabled*, the configuration cache *enabled*),
and Phase 45 correctly left SPEED-04/05 Pending when their outcomes were measured short. SPEED-06 names no
outcome at all — its verbs are "is spiked", "scoped", "gated". The narrower reading would make a requirement
that mandates a canary satisfiable only by a canary that never fires, which makes the gate decorative. It is
still a call a reader could make differently, which is why it is listed as an advisory item rather than
silently endorsed; the reasoning is recorded in full in `46-GATE-EVIDENCE.md` `## Bookkeeping call`, in
STATE.md and inline in REQUIREMENTS.md, so it is re-litigable from the record.

Crucially, **the phase's own goal does not depend on this call.** The ROADMAP goal asks for a real, measured
GO/NO-GO verdict, correctly scoped and canary-gated. That was delivered regardless of how SPEED-06's third
clause is parsed.

---

## Build-Cache Hazard: genuinely worked around, not glossed over

This was the single most plausible way for the evidence to be hollow, so I checked it hardest.

The hazard is real and the phase found it the hard way: `org.gradle.caching=true` (`gradle.properties:3`)
made plan 46-02's literal first command return `> Task :kettle-testkit:test FROM-CACHE / BUILD SUCCESSFUL in
3s`, reproducing a passing JUnit XML with no JVM executed. Worse — and disclosed — because the benchmark
report is not a declared task output, a cache-restored run reproduces `skipped="0" failures="0"` in the XML
while the report file stays *absent*, which is a silent way to fabricate a benchmark.

The workaround is real, not narrated:
- Every plan 46-02 invocation carries `--rerun`, disclosed in both transcripts and in the summary's
  Deviations as a Rule-3 blocking auto-fix, with the before/after timings (3 s cached vs 13–16 s executed).
- Plan 46-03's gate used the stronger `--rerun-tasks` and verified `grep -c FROM-CACHE` returns `0` on both
  legs rather than assuming it.
- **My own runs confirm it.** All six of my Gradle invocations used `--rerun`/`--rerun-tasks`; the gate
  reported `63 actionable tasks: 63 executed` with `grep -c FROM-CACHE` = 0, and my benchmark genuinely
  regenerated `bench-3.9.0.txt` with different numbers — which a restored cache entry could not do.

The phase elevated this to `46-GATE-EVIDENCE.md` Finding 3 as a general hazard for any future
evidence-producing plan in this repository. That is the right disposition.

---

## Anti-Patterns Found

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| `spike/ContextReuseCanaryTest.kt`, `spike/ContextReuseOracle.kt`, `kettle-testkit/build.gradle.kts` | `TODO` / `FIXME` / `XXX` / `HACK` / placeholder | none found | — |

No stubs, no empty handlers, no placeholder returns. Both spike files are substantive working code, and the
build-file addition is 11 real lines wired to real system properties consumed by real code (verified by
behaviour: flipping `-PkettleContextReuseMode` flips the result from green to red).

The two `internal` spike files are comment-dense relative to their size. Given this repository's stated
preference for lower comment volume, that is worth knowing — but here the comments carry load-bearing
measurement rationale (why the control arm runs first, why a `ContextBase` and not a `Context` is the unit of
reuse, why no fatal-warnings flag may appear), which is the category of comment that earns its place. Not
flagged as a defect.

---

## Advisory Items (not gaps)

1. **`46-VERDICT.md`'s sourcing sentence is overstated by one citation.** It promises "every number and quote
   below comes from one of these three [evidence] files", but `BENCH-RATIO: 4.93` comes from
   `46-02-SUMMARY.md`. The number is real, committed and traceable; only the provenance sentence is too
   strong. A one-line fix if anyone touches the file.
2. **The reproducibility claim cites the friendliest repeat.** `4.93 vs 5.06` reads as a tight
   reproduction; the phase's own timing evidence also discloses a `7.59` repeat, and this verification
   measured `7.64`. The full spread is 4.93–7.64 and the honest summary is "several times faster, not stably
   5x" — which is exactly what `46-GATE-EVIDENCE.md` Finding 2 and `46-VERDICT.md`'s
   `## What this does not claim` already say. The two documents' headline framing is slightly more confident
   than their own caveats. No verdict depends on it: NO-GO would be unchanged at 3x or at 12x.
3. **`226` vs `about 224` call sites** across `46-VERDICT.md` and `evidence/46-02-timing.txt`. Cosmetic, and
   it qualifies an extrapolation both documents explicitly forbid the verdict from using.
4. **The SPEED-06 tick is an interpretive call on the requirement's third clause** (detailed above).
   Defensible and fully documented; a reader who prefers the narrower reading should re-open it against
   `46-GATE-EVIDENCE.md` `## Bookkeeping call` rather than against this report.

None of these is a gap. None affects whether the phase goal was achieved, and all four are either already
self-disclosed by the phase or cosmetic.

---

## Gaps Summary

**None.**

Phase 46 set out to produce a real, measured, canary-gated GO/NO-GO verdict on dotc `Context` reuse, scoped
to one test class and never rolled out repo-wide. It produced exactly that, and every material claim survived
independent re-execution:

- The canaries exist as substantive code, are GREEN under the default isolated strategy and RED under reuse,
  on **both** Scala legs — I reproduced all four arms with the same exit statuses (0/1/0/1), the same
  failure/error counts (2/0), and dotc's own `[E007] Found: (Int, String) / Required: Int` text verbatim.
- The wall-clock benchmark is methodologically real — order-balanced, warmed, single-JVM, unique packages,
  no ratio assertion — verified in the source and re-executed independently.
- `ScalaOracle.kt` is byte-identical to its pre-phase state, proven by blob hash at base, at HEAD and in the
  working tree. Nothing outside two `internal` test files, one build file and `.planning/**` changed.
- The verdict is derived from the measurements rather than asserted, states NOT-repo-wide explicitly and
  concretely, records the inconvenient ~5x speed win prominently instead of burying it, and names what it
  does not claim.
- The build-cache hazard that could have hollowed out the whole evidence base was found, disclosed, worked
  around with `--rerun`/`--rerun-tasks`, verified with `grep -c FROM-CACHE`, and elevated to a repo-wide
  finding.
- Bookkeeping is clean: only the closing plan touched REQUIREMENTS/ROADMAP/STATE, and the one requirement
  tick is argued from the requirement's literal wording rather than waved through.

The mechanism turned out to be fast and unsafe, and was refused. That is the gate working, not the phase
failing. **Status: passed.**

---

_Verified: 2026-09-22_
_Verifier: Claude (gsd-verifier) — independent, against repo state at `996fddba`, including six live Gradle
runs (4 canary arms across both Scala legs, 1 benchmark, 1 three-module gate)_
