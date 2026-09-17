# Phase 44 Gate Evidence — Blanket Gate Consolidation & Worktree Parallelism

**Measured:** 2026-09-17 (plans 44-01 through 44-03, same continuous track) · **Requirements:** SPEED-01,
SPEED-02 · **Tools:** Gradle 9.6.1, Java 21 (OpenJDK 21.0.10, Homebrew), Scala 3 matrix: LTS leg 3.3.8 +
latest leg 3.9.0.

This is Phase 44's designated closing-plan gate (44-03), backing all four of `ROADMAP.md`'s "### Phase 44"
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/`, or a plan's own already-
committed SUMMARY — never a paraphrase presented as measurement.

---

## SC1 — single root check per leg covers the 8-command set

**ROADMAP criterion (verbatim):** "A single root `./gradlew check` run per Scala leg covers the identical
set of test tasks the previous 8 module commands + root `check` covered, confirmed by a real before/after
task-list diff."

### Before

The old ritual: 8 `./gradlew` commands per leg (16 total), copy-pasted by hand from a plan document each
milestone close — see `.planning/milestones/v1.5-phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt`.

### After

The new mechanism: one `./gradlew check --rerun-tasks -PscalaTestVersion=<leg version>` per leg, invoked
by `scripts/blanket-gate.sh`.

### Measured

Quoted verbatim from `evidence/44-01-check-coverage-diff.txt`:

```
## Counts
TASKS-IN-8-COMMAND-UNION: 187
TASKS-IN-ROOT-CHECK: 268
TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0
TASKS-ONLY-IN-ROOT-CHECK: 81
LEG-TASK-GRAPH-DIFF-LINES: 0
```

All 187 tasks in the 8-command union appear in root `check`'s own 268-task graph
(`TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0`); root `check` additionally covers 81 tasks the
8-command gate never touched (the entire `kettle-util` module, plus every module's own publish/classes/
check-support tasks); the task graph itself is byte-identical across both Scala legs
(`LEG-TASK-GRAPH-DIFF-LINES: 0`), so this one measurement covers both legs.

## Verdict: PASS

---

## SC2 — both legs run concurrently in separate git worktrees

**ROADMAP criterion (verbatim):** "Both Scala matrix legs run concurrently in two separate git worktrees,
confirmed by a real wall-clock transcript showing overlapping start/end timestamps, not sequential
execution."

### Before

The old ritual ran both legs strictly sequentially — confirmed by 41-05's own execution-discipline note:
"every Gradle invocation run strictly sequentially, never concurrently against this checkout."

### After

`scripts/blanket-gate.sh` backgrounds both `run_leg` calls back-to-back before its own supervise loop begins
polling (`scripts/blanket-gate.sh` lines 247-250), each leg in its own `git worktree add --detach` checkout.

### Measured

Quoted verbatim from `evidence/44-03-blanket-gate-run.txt`'s own `## Concurrency proof (SC2)` section
(attempt 1, the canonical run):

```
leg=lts     start=2026-09-17T15:49:54Z end=2026-09-17T16:53:22Z
leg=latest  start=2026-09-17T15:49:54Z end=2026-09-17T16:53:35Z
```

Both legs' `start=` timestamps are identical to the second; `latest.start (15:49:54Z) < lts.end (16:53:22Z)`
and `lts.start (15:49:54Z) < latest.end (16:53:35Z)` both hold — the two intervals overlap for their entire
duration. This exact overlapping-start pattern reproduced identically in all THREE real attempts recorded in
`44-03-blanket-gate-run.txt` (attempt 2: both start `17:03:13Z`; attempt 3: both start `17:32:18Z`) —
independent, repeated confirmation that concurrency is structural, not a one-off timing coincidence.
`evidence/44-02-smoke-green.txt` independently observed the identical pattern at smaller scale (a single
cheap task, both legs starting and ending within the same second), a second, earlier confirmation of the
same mechanism.

## Verdict: PASS

---

## SC3 — per-leg evidence-dir and derived-jar cache paths isolated, zero collision

**ROADMAP criterion (verbatim):** "Per-leg evidence-dir and derived-jar cache paths are isolated per
worktree, confirmed by a real concurrent run showing zero file collision or overwrite between the two
legs."

### Before

Every prior blanket-gate-touching phase (37-03 through 41-05) recorded the SAME recurring hazard: any
`:kettle-testkit:test` re-run silently overwrites historical `.planning/phases/*/evidence/*.txt` files in
the ONE shared main checkout, requiring a manual `git checkout --` revert every time a re-run was needed
(41-05 alone needed this twice, for 11+ files each time).

### After

Each leg builds inside its own ephemeral `git worktree`, its own `GRADLE_USER_HOME`
(`.gate-worktrees/gradle-home-{lts,latest}`), isolating every worktree-relative path (including the Gradle
`evidence.dir` properties) by construction.

### Measured

Quoted verbatim from `evidence/44-03-isolation-proof.txt`:

```
MAIN-CHECKOUT-DIRTY-FILES: 0
```

Confirmed empty before the first of the three real attempts and after every one of their own teardowns —
4/4 checks — despite two of the three attempts recording real test failures.

```
LTS-WORKTREE-REGENERATED-EVIDENCE-FILES: 4
LATEST-WORKTREE-REGENERATED-EVIDENCE-FILES: 4
LTS-GRADLE-USER-HOME: /Users/bartlomiejkozak/IdeaProjects/kettle/.gate-worktrees/gradle-home-lts
LATEST-GRADLE-USER-HOME: /Users/bartlomiejkozak/IdeaProjects/kettle/.gate-worktrees/gradle-home-latest
```

Cross-leg non-collision, quoted verbatim:

```
$ diff .gate-worktrees/lts/$F_LTS .gate-worktrees/latest/$F_LATEST
1,2c1,2
< Scala matrix leg: 3.3.8
< fixture jar: .../.gate-worktrees/lts/kettle-testkit/build/libs/kettle-testkit-...-companion-fixture.jar
---
> Scala matrix leg: 3.9.0
> fixture jar: .../.gate-worktrees/latest/kettle-testkit/build/libs/kettle-testkit-...-companion-fixture.jar
```

No single relative path was ever regenerated by both legs at all (the project's own pre-existing
evidence-filename convention bakes the Scala leg version into every filename, e.g. `-scala-3.3.8.txt` vs.
`-scala-3.9.0.txt`) — a stronger structural guarantee than a plain diff-and-compare. The chosen matched pair
above (same logical origin, leg-suffixed filenames) shows genuinely independent content per leg (differing
Scala-leg identity AND differing worktree-embedded fixture-jar path).

```
SHARED-CACHE-UNCHANGED: yes
```

`~/.kettle/consumer-cache` stayed at 14 files / unchanged mtime across all three real attempts —
`DerivedJarCache.defaultCacheRoot()` is confirmed empirically not exercised by the Gradle `check` suite.

## Verdict: PASS

The one class of shared resource this measurement does NOT cover — external network request-rate
contention against third-party Maven/Gradle-Plugin-Portal repositories — is a real, different finding
(see `## New findings` below); it does not implicate any local path this SC's own criterion is about, and
does not change this verdict.

---

## SC4 — real measured wall clock before and after, showing a real reduction

**ROADMAP criterion (verbatim):** "A real measured wall-clock time for the full blanket gate (both legs) is
quoted before and after this phase's change, showing a real reduction."

### Before

Quoted verbatim from `evidence/44-03-blanket-gate-run.txt`:

```
BEFORE-BOTH-LEGS-SEQUENTIAL-SECONDS: 7393
BEFORE-COMMAND-8-ONLY-SECONDS: 5522
```

(7393s = 2h 03m 13s, the full 8-command-per-leg ritual; 5522s = 1h 32m 02s, the redundancy-adjusted lower
bound — command 8 alone, since 44-01 proves commands 1-7 are a strict subset of its own graph.)

### After

```
AFTER-BOTH-LEGS-CONCURRENT-SECONDS: 3821
```

### Measured

None of the three real, full-scale attempts run for this plan reached `OVERALL: PASS` (full transcript:
`evidence/44-03-blanket-gate-run.txt`). Every failure across all three attempts, on both legs, traces to one
of exactly two classified, non-regression causes — the already-tracked `TargetNameSpikeTest` flake, or
concurrency-induced contention (a local `GradleRunner`-teardown race, or external Maven/Gradle-Plugin-Portal
`429` rate-limiting under doubled concurrent network load) — never a Kettle engine regression. The
`AFTER-BOTH-LEGS-CONCURRENT-SECONDS: 3821` figure is taken from attempt 1, the most complete of the three:
its LTS leg's own Gradle summary read `124 actionable tasks: 124 executed` — the identical task count 41-05's
own clean `BUILD SUCCESSFUL` command-8 run reported — meaning Gradle ran the ENTIRE task graph to
completion; it did not stop early. This is a real, substantial, measured approximation (7393/3821 = 1.94x
vs. the full ritual; 5522/3821 = 1.45x vs. the redundancy-adjusted lower bound), but it is NOT a clean
green-vs-green comparison, and it is explicitly disclosed as such rather than presented as a matched pair.

## Verdict: PARTIAL

A real, large, measured speedup is documented, and it is grounded in a run that executed (not skipped) the
full task graph — but per this plan's own instruction ("if the measured reduction... is small or absent, say
so plainly and render PARTIAL — the full-ritual comparison alone is not permitted to carry the verdict
silently"), the stronger honesty obligation here is different: no attempt achieved a clean, both-legs-green
completion in three real tries, two of which failed for a newly-discovered, concurrency-specific reason
(external network rate-limiting). A PASS verdict would overstate what was actually measured; PARTIAL is the
accurate rendering.

---

## Frozen boundary

Computed from commits, not from memory:

```
$ git log --oneline -1 9a54de5e^
c8642584 docs(state): record phase 42 context session

$ git diff --name-only 9a54de5e^..HEAD -- '*.gradle.kts' 'gradle.properties' 'kettle-*/src'
(empty)

$ git diff --name-only 9a54de5e^..HEAD | grep -v '^\.planning/' | grep -v '^docs/'
.gitignore
scripts/blanket-gate.sh
```

**Result: exactly ONE non-`.planning` production file added** — `scripts/blanket-gate.sh` — plus the
one-line `.gitignore` addition (`.gate-worktrees/`). Zero `build.gradle.kts`, zero `gradle.properties`, and
zero `kettle-*/src` files changed anywhere across the whole phase. (The `docs/*.md` files in the same commit
range belong to Phase 42's own concurrent, independent track — confirmed unrelated by `git diff`'s own
file-path scoping, not by assumption.) Phase 44 touches no build configuration at all, which is exactly
what keeps Phase 45 (which DOES touch `build.gradle.kts`/`gradle.properties`) conflict-free.

---

## New findings

Two real, concurrency-specific findings surfaced by this phase's own first full-scale use of the mechanism —
neither a Kettle engine regression, both named explicitly here rather than absorbed into another section's
prose:

1. **Local-resource-contention teardown race.** Running two full `check` legs concurrently (10 CPUs/16GB
   shared, `--max-workers=5` per leg) can cause a nested `GradleRunner`-spawned Gradle TestKit daemon's own
   `@TempDir` cleanup to race against the daemon's own file-lock release, intermittently failing JUnit's
   post-test extension-context teardown (`ConsumerTransformCachingTest`, attempt 1) even though the test's
   own assertions passed. Confirmed as contention-specific via a standalone diagnostic re-run (same test
   class, same worktree, no concurrent second leg): passed cleanly, all 4 methods, `BUILD SUCCESSFUL in
   5m 4s`.
2. **External network rate-limiting under concurrent legs.** kettle-gradle-plugin's sbt/mill/scala-cli
   fixture-probe cluster (~20 tests, each spinning up its own always-cold, `@TempDir`-isolated nested build
   by deliberate test design) resolves dependencies fresh from `repo.maven.apache.org`/`plugins.gradle.org`
   every run. Running both legs' full clusters concurrently doubles the burst of concurrent external HTTP
   requests against those same repositories, which twice (attempts 2 and 3) tripped transient upstream
   `429 Too Many Requests` rate-limiting that a strictly-sequential, one-leg-at-a-time run never triggers.
   Every failure in both attempts traces to this same external HTTP status code, never to a Kettle-derived
   artifact or assertion. Out of this phase's own scope to fix (candidate: Phase 45, which already touches
   test execution shape); flagged here as a real operational finding.

---

## The retired 37-03 hazard

Every one of this plan's own three real attempts produced test failures — historically, per 41-05's own
recorded experience, ANY snag in a blanket gate (interruption, flake, failure) has meant a subsequent
`:kettle-testkit:test`/`check` re-run silently overwriting historical `.planning/phases/*/evidence/*.txt`
files under other, already-CLOSED phases, requiring a manual `git checkout --` revert every time (41-05
alone needed this twice, 11+ files each time). This plan's three real attempts — each hitting genuine test
failures — needed ZERO `git checkout --` invocations in the main checkout. Every regenerated byte landed
inside a throwaway `.gate-worktrees/{lts,latest}` checkout and was discarded by `git worktree remove
--force` at each attempt's own teardown. This is proven here under REAL failure conditions across three
consecutive real runs, a stronger proof than a single clean run could offer. `44-CONTEXT.md`'s own
"Evidence-regeneration handling" decision predicted this structural retirement before any code was
written; this plan is the first real measurement confirming it held.

---

## Bookkeeping call

**SPEED-01 is ticked `[x]` Validated.** Gated (per this plan's own instruction) on SC1's verdict
(`TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0`, PASS) AND on the real run in
`44-03-blanket-gate-run.txt` having actually used a single `check` per leg — confirmed true in all three
real attempts, regardless of their own outcome (the `## Invocation` section of that file, and every one of
its three attempts' own summary blocks, show exactly one `check --rerun-tasks -PscalaTestVersion=<leg>`
per leg). SPEED-01's own literal wording is about the MECHANISM and COVERAGE ("runs as a single `check`
command per Scala leg instead of 8 module commands + root `check`, identical coverage") — not about
achieving a clean end-to-end green run — so SC4's own PARTIAL verdict does not gate this tick.

**SPEED-02 is ticked `[x]` Validated.** Gated on SC2 AND SC3's verdicts, both PASS. SPEED-02's own literal
wording ("both Scala matrix legs... run concurrently in separate git worktrees instead of strictly
sequentially, with per-leg evidence-dir/derived-jar paths isolated to avoid collision") is exactly SC2 +
SC3's claim, independent of SC4's own wall-clock outcome.

SC4 stays PARTIAL and is not silently folded into either tick — it is reported plainly in this document's
own `## SC4` section and is not one of the two requirements' own gating criteria per this plan's explicit
instruction. A future phase revisiting the mechanism (most plausibly Phase 45, already sequenced after this
one) inherits both the real 1.94x/1.45x-approximate speedup this plan measured AND the concrete,
named external-rate-limiting risk that currently prevents a guaranteed-clean concurrent run.
