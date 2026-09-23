---
phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
plan: 03
subsystem: planning
tags: [gradle, junit5, measurement, gate-evidence, git-scope-proof, bookkeeping, toolchain, requirements]

# Dependency graph
requires:
  - phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
    plan: 01
    provides: NATIVE-ISOLATED-SPEEDUP-RATIO 1.143 with both validity guards, the architecture A/B control (CONTROL-ISOLATED-SPEEDUP-RATIO 0.939, ARCH-RATIO-FLIPS yes), and the toolchain probe naming the auto-detected x86_64 JDK
  - phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
    plan: 02
    provides: REPEAT-GREEN-RUNS 5 / REPEAT-NEW-FLAKES 0, the Phase-45-comparable bound P45-COMPARABLE-SPEEDUP-RATIO 0.964, and the ceiling decomposition CEILING-FIXED-COST-FRACTION 0.658 / CEILING-AMDAHL-MAX-RATIO 1.356
  - phase: 45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache
    provides: the committed JUnit5 configuration under measurement, the kettle-gradle-plugin sequential exclusion SC4 protects, and the PARALLEL-SPEEDUP-RATIO 0.95 this phase explains
provides:
  - The git-computed frozen-boundary proof — SCOPE-NON-PLANNING-FILES-CHANGED 0, SCOPE-GRADLE-PLUGIN-DIFF-LINES 0, SC4-LINE-NUMBER 301 recorded not hardcoded, SC4-LINE-INTACT yes, SCOPE-FOREIGN-COMMITS 2 disclosed
  - The default-toolchain green gate — 45 classes / 481 tests / 0 failures / 0 errors on the auto-detected x86_64 JDK with JAVA_HOME unset
  - 47-GATE-EVIDENCE.md — SC1 PASS / SC2 PASS / SC3 N/A / SC4 PASS, the named lever, five rejected alternatives, the honest ceiling and the bookkeeping call
  - SPEED-04 Validated, with its scope limits carried in the requirement note itself
affects: [48-configuration-cache-full-gate-fix, the v1.6 milestone-close lifecycle, any future test-execution speed phase quoting a wall-clock number on this host]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Attribution-filtered git scope guards (git log --grep over the phase's own commit-message pattern) so a concurrently-executing phase's commits are disclosed under ## Foreign commits rather than misattributed"
    - "SC4-style byte-unchanged proofs anchored on the TEXT at a grep -n-recorded line number, never on a hardcoded line number"
    - "Scope globs over a repo that carries committed Gradle init scripts under .planning/ must exclude .planning/ explicitly, or they count measurement instruments as build files"
    - "Requirement ticks gated by a re-readable one-way check over committed evidence, so neither over-claiming nor under-claiming passes verification"

key-files:
  created:
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/47-03-scope-and-gate.txt
    - .planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/47-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Ticked SPEED-04 Validated: the one-way gate is met on this phase's own measurements (1.143 on a valid baseline, 5/5 green, 0 new flakes, SC4 intact, SC1+SC2 PASS), and under-claiming would have been as dishonest as over-claiming"
  - "Rendered SC2 PASS but scoped in the same breath — the verdict paragraph itself states the 0.198 s size, the --no-parallel condition and the 0.964 result under the repo's default org.gradle.parallel=true"
  - "Rendered SC3 N/A rather than PASS/PARTIAL, because its 'if no genuine reduction is achievable' precondition did not occur — while still publishing the full ceiling decomposition inside that section"
  - "Computed SCOPE-BUILD-FILES-CHANGED and SCOPE-PARALLEL-FALSE-FILES with a .planning/ exclusion and published the raw counts beside them, instead of either failing the plan's literal command or silently reporting 4"
  - "Did not create gradle/gradle-daemon-jvm.properties; rejected it on the record with its measured reasoning and asserted its absence"
  - "Left SPEED-05, Phase 48's rows and the v1.6 milestone status untouched, and added no Phase 48 checklist entry that a concurrent Phase 48 executor would collide with"

patterns-established:
  - "When three valid measurements disagree by condition, publish all three, name the condition of each, and put the reconciliation in its own ## Scope of the claim section rather than in the verdict"
  - "A phase whose honest outcome is 'no repo change was needed' proves that from git over its own commits, and names the environment-level lever in writing so the finding survives the phase"

requirements-completed: [SPEED-04]

# Metrics
duration: 24min
completed: 2026-09-22
---

# Phase 47 Plan 03: Scope Proof, Gate Evidence and the SPEED-04 Bookkeeping Call Summary

**Phase 47 closed having changed no repo file at all: the frozen boundary is proved from git over the
phase's own commits (`SCOPE-NON-PLANNING-FILES-CHANGED: 0`, `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, SC4's
exclusion line byte-identical at the `grep -n`-recorded line 301), the three modules are green on the
auto-detected toolchain with `JAVA_HOME` unset, `47-GATE-EVIDENCE.md` renders SC1 PASS / SC2 PASS / SC3 N/A
/ SC4 PASS with the test-JVM architecture named as the lever and five alternatives rejected on the record,
and SPEED-04 is ticked Validated with its limits — 0.198 s, 66% fixed cost, and 0.964 under default Gradle
parallelism — carried in the requirement note itself.**

## What was built

**Task 1 — the frozen-boundary proof and the default-toolchain gate (`52912d2e`).**
`evidence/47-03-scope-and-gate.txt` computes every scope number from git rather than asserting it, and every
one of them is attribution-filtered to Phase 47's own commits
(`git log 7f19de51..HEAD -E --grep='\((47|47-0[0-9])\)'`). That filter is load-bearing, not cosmetic: two
Phase 48 commits (`bb33170e`, `d6ae7b49`) live in the same range and one of them edited
`.planning/ROADMAP.md`, so an unfiltered guard would have failed this phase for another phase's legitimate
work. They are disclosed under `## Foreign commits` with `SCOPE-FOREIGN-COMMITS: 2`.

The results: all 19 paths this phase's commits touched are under `.planning/`
(`SCOPE-NON-PLANNING-FILES-CHANGED: 0`), no repo build file changed
(`SCOPE-BUILD-FILES-CHANGED: 0`), Phase 47 contributed zero diff lines to
`kettle-gradle-plugin/build.gradle.kts` (`SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`), and
`SCOPE-BOUNDARY-VIOLATIONS: 0`. SC4's second half rests on the TEXT, not the number: `grep -n` really
returned 301, recorded as `SC4-LINE-NUMBER: 301`, and `sed -n 301p` returned
`    systemProperty("junit.jupiter.execution.parallel.enabled", "false")` byte-identical — so a line shift
caused by someone else's edit elsewhere in that file could not have been scored as a Phase 47 violation.

The same task ran the three target modules with `JAVA_HOME` explicitly unset, on the JDK Gradle's own
auto-detection picks (`21.0.10`, `x86_64` — the slower, translated leg every measurement in this phase
deliberately avoided). `exit=0`, `BUILD SUCCESSFUL in 5s`, and from the JUnit XML: 45 classes / 481 tests /
0 failures / 0 errors, `GATE-CONFIG-CACHE-USED: no`. The phase's conclusion therefore does not leave an
unconfigured developer with a broken or unverified suite — the lever is an optimisation, never a
prerequisite.

**Task 2 — `47-GATE-EVIDENCE.md` (`3baf9ce2`).** One measured verdict per ROADMAP success criterion, each
opening with the criterion quoted word-for-word (verified programmatically against ROADMAP's own text,
whitespace-collapsed: all four EXACT MATCH) and resting on named evidence files.

- **SC1 PASS.** The second measurement is real, valid and materially different from 45-02's in four named
  ways. Both validity guards hold (`SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`,
  `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`), counts are identical across all 18 runs, and
  `ZERO-SAMPLE-OVERLAP: yes` means the slowest parallel sample beat the fastest sequential one.
- **SC2 PASS.** `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` against `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on
  the auto-detected JDK — `ARCH-RATIO-FLIPS: yes`, `SAME-CONFIG-BOTH-LEGS: yes` — with
  `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0` at Phase 45's own flake bar. The "implemented" clause is
  discharged honestly: the implementation is the deliberate zero-diff one, because the repo cannot portably
  encode a machine-local JDK path and CI already runs a native JVM.
- **SC3 N/A.** Its "if no genuine reduction is achievable" precondition did not occur. The full ceiling
  decomposition is published inside that section anyway — `CEILING-FIXED-COST-FRACTION: 0.658`,
  `CEILING-AMDAHL-MAX-RATIO: 1.356`, `CEILING-REALISED-SAVING-SECONDS: 0.198` — because the "measured, not
  forced" discipline cuts both ways and a 0.2 s win must be published as 0.2 s.
- **SC4 PASS**, agreeing with the git-computed proof.

`## The lever` names the test JVM's architecture / JDK selection with the before/after table and both legs'
`os.arch`. `## Rejected alternatives` records five candidates with their measured numbers — `strategy=fixed`
across the 2/3/4/5/6/8/16 sweep, `maxParallelForks`, `forkEvery` (13x worse; used here only as an instrument
to price a fork at `CEILING-PER-FORK-SECONDS: 0.477`), `--max-workers`/Gradle project parallelism, and
`gradle/gradle-daemon-jvm.properties`, which is viable but changes the daemon JVM for every developer and
every CI run, can trigger a CI JDK download and buys CI nothing. That file was not created, and its absence
is asserted by the verification. `## Scope of the claim` states the four things NOT claimed, including
`not measured on CI` in those words.

**Task 3 — the bookkeeping (`6d8009ef`), all three files hand-edited.** SPEED-04 flipped `[ ]` to `[x]` with
its requirement text byte-identical and its stale Phase-45-only Pending note replaced by a Validated note
naming the real observables; traceability row Pending to Validated; Coverage recounted to
`Validated: 10/11` / `Pending: 1/11` (the `[x]` count is really 10, verified). ROADMAP gained the Phase 47
checklist entry, all three `47-0N-PLAN.md` entries ticked with measured-outcome clauses, a
`3/3` / `Complete` / `2026-09-22` Progress row with its column alignment preserved, and a Rule-1 staleness
sweep: both stale `Phases 42-46` strings fixed to `42-48`, the two-track paragraph, the Execution-order
line, Phase 42's `Depends on` range, and the v1.6 closing paragraph (which still claimed FIVE phases closed
and listed SPEED-04 as open) all rewritten for the real state. STATE.md got a new `status`, `stopped_at`,
a long-form `last_activity` paragraph in the file's established style, a corrected `progress` block
(7 phases, 6 complete, 25 plans, 21 complete, 84%) and a rewritten `## Current Position`.

## The judgment call, and why it went this way

Three valid measurements disagree by condition: 1.143x isolated, 0.964x under default Gradle project
parallelism, 1.356x structural maximum. The tick turns on SC2's literal wording, which is a conditional
obligation — "If a genuine reduction is found: the specific lever ... is named, implemented, and re-verified
with N=5 repeat-execution showing zero new flakes". A genuine reduction was found and validated on a
baseline whose guards both hold, with zero sample overlap across 18 runs; the lever is named; its
implementation is the zero-diff one; the N=5 re-verification is 5/5 green with zero new flakes. Every clause
is discharged, so SC2 is PASS and the tick is available.

The opposite error was available too. Leaving SPEED-04 Pending would have meant recording that no lever
exists, when the phase measured one, A/B-proved its causality on the same host on the same day, and showed
that Phase 45's blocking number reproduces exactly when the lever is removed. That is under-claiming, and
the plan's own gates were built to prevent it in both directions.

What keeps the tick honest is that its limits travel with it rather than sitting in a document nobody
re-reads: the requirement's own Validated note, the ROADMAP checklist entry, the ROADMAP closing paragraph
and STATE.md's `## Current Position` each carry the 0.198-second absolute saving, the `os.arch` it was
measured on, and the `P45-COMPARABLE-SPEEDUP-RATIO: 0.964` result showing the win is absorbed under this
repo's default `org.gradle.parallel=true`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's own scope globs count this phase's committed harness as repo build files**
- **Found during:** Task 1
- **Issue:** 47-03-PLAN.md computes `SCOPE-BUILD-FILES-CHANGED` with a bare
  `grep -E '\.gradle\.kts$'` (expecting 0) and `SCOPE-PARALLEL-FALSE-FILES` with
  `git grep -l '...enabled", "false"' -- '*.gradle.kts'` (expecting 1, and its verification asserts both).
  Both are unsatisfiable as written: plans 47-01 and 47-02 committed four Gradle init scripts named
  `harness/47-*.init.gradle.kts`, three of which set the parallel property to `"false"` to produce the
  sequential leg. The raw commands return 4 and 4.
- **Fix:** Computed both numbers over repo files by excluding `^\.planning/`, which is the metric's
  documented meaning ("repo build files changed", "the scope map of the repo's parallel configuration"), and
  published the raw counts beside them in `evidence/47-03-scope-and-gate.txt` under explicit `DISCLOSURE`
  notes in the sections they belong to. The four harness paths are already inside
  `SCOPE-NON-PLANNING-FILES-CHANGED`'s zero, so nothing is hidden by the exclusion.
- **Files modified:** `.planning/phases/47-.../evidence/47-03-scope-and-gate.txt` (disclosure text); the
  Task 1 verification chain was run with the same two `grep` expressions corrected
- **Impact on verdicts:** none. No verdict, gate or requirement decision depends on either number — the
  scope/gate verdict gates on `SCOPE-NON-PLANNING-FILES-CHANGED`, `SCOPE-GRADLE-PLUGIN-DIFF-LINES`,
  `SC4-LINE-INTACT`, `SCOPE-BOUNDARY-VIOLATIONS` and `GATE-RESULT`, all of which are unaffected.
- **Commit:** `52912d2e`
- **Recorded for the future:** `47-GATE-EVIDENCE.md` `## New findings` item 4, so a later phase writing
  scope globs excludes `.planning/` from the start.

### Deferred (not fixed — out of scope)

**`.planning/STATE.md`'s frontmatter is not strict-YAML-parseable, and was not before this plan.** A
`python3 -c "yaml.safe_load(...)"` check fails on the `last_activity` plain scalar at both HEAD and after
this plan's edit, because the file's long-established prose style embeds `KEY: value` metric quotes (a
`": "` sequence) inside unquoted plain scalars. This predates Phase 47 by many phases and affects prior
phases' paragraphs, not only the new one. `gsd-tools state show` reads the file without complaint (it
returns `state_raw` rather than a parsed mapping), and the plan's own verification requires only the
`---\n...\n---\n` structure, which holds. Fixing it properly means quoting or block-scalaring several
hundred lines of historical narrative across every phase's entry — a repo-wide planning-doc change with no
relation to SPEED-04, so it is recorded here rather than done inside a gap-closure phase's closing plan.

### Deviations of note (not fixes)

- A Phase 48 checklist line was drafted for ROADMAP's v1.6 list and then removed, because the plan states
  "do NOT touch Phase 48's own rows" and a concurrent Phase 48 executor will add its own entry when it
  closes. Phase 48's open status is instead stated in prose immediately below the checklist, which satisfies
  the plan's "Phase 48 is NOT closed — do not imply it is" instruction without creating a row that could
  collide.

## Authentication gates

None.

## Verification

All three tasks' `<automated>` verification chains were executed and passed:

- **Task 1:** `TASK1-VERIFY: PASS (XC=45 FAILS=0 NP=0 BFC=0 GPD=0 LN=301 TRUEF=3 FALSEF=1)` — including an
  independent re-run of the three modules' tests from a cleared `test-results` directory, and the
  independently recomputed git numbers matching the transcript's.
- **Task 2:** `VERDICTS: SC1=PASS SC2=PASS SC3=N/A SC4=PASS`, `TASK2-VERIFY: PASS` — every quoted criterion
  fragment present, all seven closing sections present, `gradle/gradle-daemon-jvm.properties` absent, and
  the evidence-gating node script accepting each verdict against the committed numbers.
- **Task 3:** `TICK GATE: earned (ratio=1.143, green=5, flakes=0, SC1=PASS, SC2=PASS)`,
  `TASK3-VERIFY: PASS` — including the checkbox/traceability agreement check, the Coverage recount, the
  SPEED-05-untouched check against `git show HEAD`, the ROADMAP shape checks and the still-zero
  non-`.planning/` scope check.

No `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked at any point; all three planning
documents were hand-edited.

Three Gradle invocations ran in this plan (the gate, plus two verification re-runs). No daemon or
project-lock contention occurred, so there were no discarded runs (`## Discarded runs` records the literal
`None.`).

## Commits

| Commit     | Type | What                                                                          |
|------------|------|-------------------------------------------------------------------------------|
| `52912d2e` | test | The frozen-boundary + SC4 git proof and the default-toolchain green gate       |
| `3baf9ce2` | docs | `47-GATE-EVIDENCE.md` — SC1-SC4 verdicts, the lever, rejected alternatives     |
| `6d8009ef` | docs | SPEED-04 ticked Validated; ROADMAP and STATE bookkeeping, hand-edited          |

## Self-Check: PASSED

All three created/modified artifacts exist on disk
(`evidence/47-03-scope-and-gate.txt`, `47-GATE-EVIDENCE.md`, `47-03-SUMMARY.md`, plus the three hand-edited
planning documents), and all three commit hashes quoted above (`52912d2e`, `3baf9ce2`, `6d8009ef`) resolve
in `git log`.
