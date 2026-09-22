---
phase: 47-junit5-parallel-wall-clock-gap-closure-speed-04
verified: 2026-09-22T16:37:33Z
status: passed
score: 10/11 goal truths verified, 1 PARTIAL (a compressed causal claim in three summary-level documents, contradicted by nothing except its own phase's more careful evidence)
re_verification:
  previous_status: none
  note: "First independent check. The phase ran its three plans directly via gsd-executor, not through
    execute-phase, so no prior VERIFICATION.md existed. Verified at f522efce, working tree carrying only
    the four pre-existing untracked 38/39/40/40.1 phase directories."
independent_reproduction:
  performed: yes
  what: "Re-ran the phase's own committed harness at f522efce on the native aarch64 JDK 21.0.11 with
    --no-parallel: 2 warmups + 4 order-balanced timed runs (2 SEQ / 2 PAR)."
  result: "SEQ 1.568 / 1.563 s, PAR 1.388 / 1.467 s -> ratio 1.097 (1.069 if the two warmups are folded
    in). Direction reproduces, both validity guards reproduce (SEQ ratio_max 0.978-0.989, PAR 7.521-7.744),
    counts reproduce exactly (45 classes / 481 tests every run), and zero sample overlap still holds in my
    own samples (max PAR 1.467 < min SEQ 1.563). Working tree clean afterwards."
  caveat: "My point estimate (1.07-1.10, N=2-3) sits below the phase's 1.143 (N=9). The SIGN and the
    separation replicate; the magnitude is at the optimistic end of what I could reproduce."
carried_forward:
  - item: "Under the repo's actual default (org.gradle.parallel=true) the committed JUnit5 configuration
      is still a ~3.6% slowdown (P45-COMPARABLE-SPEEDUP-RATIO 0.964) on a full three-module invocation"
    status: open_by_design
    bookkeeping: "Disclosed in 47-GATE-EVIDENCE.md (SC2 verdict paragraph, Scope of the claim #2,
      New findings #1, Carried-forward risks #3), in the SPEED-04 Validated note in REQUIREMENTS.md, in
      the ROADMAP Phase 47 entry and in STATE.md. Confirmed present in all four on disk."
  - item: "The os.arch recurrence guard (a doFirst assertion warning when the test JVM's arch != host arch)
      was deliberately skipped as scope creep"
    status: open_by_design
    bookkeeping: "47-GATE-EVIDENCE.md Carried-forward risks #2. It is also the single repo artifact that
      would have made SC2's 'implemented' clause unambiguous — see Judgment call below."
  - item: "Every number in this phase is host-local; nothing was measured on CI"
    status: open_by_design
    bookkeeping: "Stated in every evidence file's Scope of the claim and in the Validated note."
observations:
  - "PRECISION DEFECT (the one PARTIAL). Three summary-level documents lead with 'Phase 45's 0.95 was an
    artifact of an x86_64-under-Rosetta test JVM' as a bare causal claim: ROADMAP.md's Phase 47 checklist
    entry, REQUIREMENTS.md's Last-updated footer, and STATE.md's status field ('was never a property of the
    JUnit5 configuration -- it is a property of the JVM'). The phase's own 47-02 evidence states the
    opposite more precisely: 'holding Gradle parallelism at Phase 45's setting and changing only the JDK
    moves the ratio from 0.95 to 0.964 -- i.e. the JDK architecture alone does NOT flip the sign. What flips
    the sign is removing Gradle-level contention.' The flip is jointly caused by native arch AND
    --no-parallel. All three documents do disclose --no-parallel and/or the 0.964 later in the same
    paragraph, so no reader is misled who reads to the end; the defect is in the compressed lead clause."
  - "The A/B control (0.939 vs 1.143) is a clean single-variable experiment only WITHIN the --no-parallel
    condition; both its legs carried --no-parallel. That is correct experimental design and the evidence
    file says so, but it means ARCH-RATIO-FLIPS: yes is a conditional statement, not an unconditional one."
  - "47-GATE-EVIDENCE.md Scope of the claim #2 asserts the win 'is therefore realised on ... most
    concretely, a single module's test task, the inner-loop invocation'. That specific invocation was never
    run standalone. It is well-supported by the isolated leg's own per-task medians (metadata-frontend
    0.618 -> 0.477 s = 1.30x, mapper 0.545 -> 0.506, model 0.427 -> 0.407), so it is an inference from
    measured per-task data rather than an unmeasured leap — but it is an inference."
  - "Every spot-checked arithmetic claim is exact. All 18 native per-run SUMs equal their own three
    per-task columns; medians, min/max, 1.583/1.385 = 1.143, 0.198 s, 6.539/6.965 = 0.939,
    1.895/1.965 = 0.964, 1.042/1.583 = 0.658, 1.583/1.167 = 1.356, (21.614-1.583)/42 = 0.477,
    0.198/0.416 = 48%, 0.0644/0.0235 = 2.74, 21.614/1.583 = 13.65x, 5x45 = 225 classes / 5x481 = 2405
    executions — all reproduce from the evidence files' own recorded raw numbers."
  - "47-02-phase45-comparable.txt self-reports '## Verdict: PARTIAL' with its unmet gating condition named
    in a table. An overclaiming phase does not write that sentence about its own leg."
---

# Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04) — Verification Report

**Phase Goal (ROADMAP.md):** "A real, measured wall-clock reduction is achieved for `kettle-model`/
`kettle-mapper`/`kettle-metadata-frontend`'s test execution — either by finding a genuine lever that makes
JUnit5 class-level parallelism actually pay off at these three modules' current test-suite sizes, or by
conclusively determining (via a second, independently-designed measurement) that no such lever exists at
today's suite sizes, and recording that honestly rather than leaving SC2 unresolved. Does not expand the
three-module scope Phase 45 locked in, and does not touch `kettle-gradle-plugin`'s sequential exclusion."

**Verified:** 2026-09-22T16:37:33Z · **Status:** passed · **Re-verification:** No — initial, independent
**Verified at:** `f522efce`

This verification did not trust the SUMMARY or gate-evidence prose. Every load-bearing number was
re-derived: the per-run tables in the evidence files were re-summed and re-medianed arithmetically, the
scope and SC4 claims were recomputed from `git log`/`git blame` rather than read, the two JDKs' `os.arch`
was read off the JDKs themselves, and the phase's central measurement was **re-executed** with its own
committed harness at HEAD.

---

## Goal Achievement

The goal is disjunctive ("find a genuine lever OR conclusively rule one out, honestly"). What it forbids is
leaving SC2 unresolved or resolving it by assertion. The phase produced a third, harder outcome — a
conditional result where both branches are true under different, named conditions — so the verification
question becomes: *are both conditions really measured, and is the more inconvenient one disclosed at the
same volume as the flattering one?*

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A second, materially different measurement really exists and is re-runnable, not a re-run of 45-02's method | ✓ VERIFIED | Four init scripts + two parsers on disk under `harness/` (266 lines total), all committed. `47-seq.init.gradle.kts` registers its override from `gradle.projectsEvaluated {}` (the only point that wins over each project's own `tasks.test {}`); `47-par.init.gradle.kts` sets **no** property at all, so the parallel leg is the repository, not the harness — read and confirmed line by line. `parse-profile.py` exits non-zero if fewer than 3 target tasks are found (no silent 2-task sums); `parse-xml.py` computes `span` from real suite timestamps. **I re-ran the harness myself** at `f522efce` (see frontmatter). |
| 2 | The published numbers are derived from the evidence's own raw per-run data, not asserted | ✓ VERIFIED | All 18 native per-run SUMs re-summed from their three per-task columns: zero mismatches. SEQ median 1.583 (min 1.561 / max 1.612), PAR median 1.385 (min 1.360 / max 1.446), ratio 1.14296 → 1.143, saving 0.198 s — all reproduce exactly. Same for the control leg (6.539/6.965 = 0.939), the comparable leg (1.895/1.965 = 0.964), and every ceiling figure. |
| 3 | The "zero sample overlap" claim is literally true | ✓ VERIFIED | Slowest of 9 parallel runs 1.446 s < fastest of 9 sequential runs 1.561 s — a 0.115 s gap, 9v9. Not a median artifact. It also held in **my own independent 3v3** (max PAR 1.467 < min SEQ 1.563). |
| 4 | The claimed lever is established by an executed experiment, not by citation | ⚠️ PARTIAL | The A/B is real and single-variable: same commit, same harness, same host, same hour, only the JDK changed — 0.939 (x86_64) vs 1.143 (aarch64), both legs' validity guards holding, `SAME-CONFIG-BOTH-LEGS: yes`. I independently confirmed the two JDKs exist and report `os.arch = x86_64` (21.0.10, `/usr/local`) and `aarch64` (21.0.11, `/opt/homebrew`) on an `arm64` host. **But** the experiment holds the `--no-parallel` condition fixed in both legs, so `ARCH-RATIO-FLIPS: yes` is conditional. The phase's own 47-02 evidence says so explicitly; three *summary-level* documents (ROADMAP entry, REQUIREMENTS footer, STATE status) compress it to an unconditional "artifact of the Rosetta JVM". See Observations. |
| 5 | The inconvenient result (0.964 under the repo's real default) is disclosed prominently, not buried | ✓ VERIFIED | Present, with its mechanism, in: `47-02-phase45-comparable.txt` (which self-reports `## Verdict: PARTIAL`), `47-GATE-EVIDENCE.md` §SC2 *Measured* AND inside the SC2 verdict paragraph itself AND §Scope of the claim #2 AND §New findings #1 AND §Carried-forward risks #3, the SPEED-04 `[x]` note in REQUIREMENTS.md, the ROADMAP Phase 47 entry, and STATE.md. Confirmed on disk in all of them. The mechanism is measured, not guessed: `GRADLE-OVERLAP-START-SPREAD-MS: 52`. |
| 6 | The honest ceiling is measured with real instruments, not inferred from the win | ✓ VERIFIED | Two independent instruments: a one-class-per-module control (3 runs, median 1.042 s, `TOTAL classes=3 tests=12` each) and a `forkEvery=1` run (21.614 s / 45 forks). `CEILING-FIXED-COST-FRACTION: 0.658` = 1.042/1.583 ✓; the XML-span cross-check lands at 0.685 — two different instruments within 3 points. `CEILING-AMDAHL-MAX-RATIO: 1.356` ✓, `CEILING-REALISED-EXCEEDS-MODEL: no` (1.143 < 1.356) ✓. `forkEvery=1` is used only as an instrument and explicitly rejected as a setting. |
| 7 | The flake bar matches Phase 45's own, on the JVM named as the lever | ✓ VERIFIED | `REPEAT-N: 5`, `REPEAT-GREEN-RUNS: 5`, `REPEAT-FAILURES/ERRORS/NEW-FLAKES: 0`, counts identical (45/481 × 5 = 225 classes / 2405 executions ✓). Exit status read off the `./gradlew` invocation as the `if` condition (not through a pipe — the exact Phase-45 zsh defect avoided), failure counts read from JUnit XML `failures=`/`errors=` attributes, not console grep, and `test-results` deleted before each run so green is about *that* run. |
| 8 | SC4 — `kettle-gradle-plugin`'s sequential exclusion is genuinely byte-unchanged | ✓ VERIFIED (independently, more strongly than claimed) | `git log 7f19de51..HEAD -- kettle-gradle-plugin/build.gradle.kts` returns **nothing at all** — not merely nothing attributable to Phase 47, but no commit in the entire range touched the file. `git blame -L 301,301` → `d058be2c` (`feat(26-01)`, 2026-09-07), and `git merge-base --is-ancestor d058be2c 7f19de51` → YES. Line 301 today reads `    systemProperty("junit.jupiter.execution.parallel.enabled", "false")`. |
| 9 | The repo really is zero-diff outside `.planning/` — the "lever" is an environment fact, not an unrecorded code change | ✓ VERIFIED (independently, more strongly than claimed) | `git diff --stat 7f19de51..HEAD -- . ':(exclude).planning'` is **empty for the whole range**, so the zero-diff claim survives even without the attribution filter. Phase 47's own 24 touched paths are all under `.planning/`. `gradle/gradle-daemon-jvm.properties` confirmed absent (`ls` → No such file). `gradle.properties:2` still `org.gradle.parallel=true`, untouched. |
| 10 | Bookkeeping is confined to the closing plan and does not collide with concurrently-executing Phase 48 | ✓ VERIFIED | `REQUIREMENTS.md`, `ROADMAP.md`, `STATE.md` were touched by exactly one Phase 47 commit — `6d8009ef docs(47-03)` — plus `f604f309` (47's plan-creation, ROADMAP only) and `bb33170e docs(48)` (Phase 48's own plan-creation, ROADMAP only). No Phase 47 commit touched a Phase 48 artifact. In `6d8009ef`'s diff: SPEED-05's requirement bullet and its traceability row are untouched; the Phase-48 ROADMAP section is untouched; the progress table row still reads `48. ... 0/4  Planned  -`. Coverage recount 9→10 Validated, 1 Pending is arithmetically correct. |
| 11 | The SPEED-04 tick is a defensible reading of SC2/SC3's literal wording | ✓ VERIFIED (with a named dissent, see Judgment call) | See below. |

**Goal score: 10/11 verified, 1 PARTIAL.** The PARTIAL is a precision defect in compressed summary prose,
not a measurement, scope, or bookkeeping failure.

---

## Judgment call: is the SPEED-04 tick earned, or talked into?

I read SC2 and SC3 from ROADMAP.md myself before reading the phase's reasoning.

**SC2** reads: *"If a genuine reduction is found: the specific lever (worker count, `forkEvery`, JVM args, or
similar) is named, implemented, and re-verified with N=5 repeat-execution showing zero new flakes."* Its
precondition is "a genuine reduction is found" — not "a genuine reduction is found under the repository's
default invocation". A reduction was found: 1.143x, N=9 per leg, both validity guards holding, zero sample
overlap across 18 runs, causally attributed by an executed A/B, and reproducible (I reproduced its sign and
its zero-overlap separation myself). That is a genuine reduction by any ordinary reading, and the direction
is not noise.

**SC3** reads: *"If no genuine reduction is achievable: this is recorded as an honest, well-evidenced
finding..."*. Its precondition is the negation of SC2's. Since a reduction *was* achieved in a real,
named condition, N/A is the literally correct verdict — and, more importantly, the phase applied SC3's
*discipline* anyway: it priced the ceiling with two real instruments, published the win as 0.198 seconds
rather than as "1.143x", and wrote "no plan should spend further effort trying to close the remaining 0.2 s"
into its own evidence. A phase manufacturing a PASS does not volunteer that sentence.

**The strongest case against the tick**, which I want on the record because it is not frivolous: SC2's
verb is *"implemented"*, and its exemplars (`worker count`, `forkEvery`, `JVM args`) are all things that
land in the repository. Here nothing lands. A developer who pulls this commit and runs `./gradlew check`
gets exactly the speed they had before — the toolchain still auto-resolves the x86_64 JDK, and the default
`org.gradle.parallel=true` would absorb the win even if it didn't. On that reading SC2 is PARTIAL, not PASS,
and the honest verdict would have been "a reduction exists in a condition nobody runs".

**Why I still land on defensible.** Three reasons, in order of weight:

1. **Nothing is hidden behind the checkbox.** The `[x]` note in REQUIREMENTS.md itself carries the 0.198 s
   absolute size, the 0.658 fixed-cost fraction, the `--no-parallel` condition and the 0.964
   Phase-45-comparable result. The ROADMAP entry carries the same. A reader who disagrees with the call has
   every number needed to disagree, in the same sentence as the tick. That is the operative difference
   between a nuanced-but-honest tick and an overclaimed one.
2. **The requirement's own text was already true.** SPEED-04 says the configuration is enabled in three
   modules with the others excluded — factually true since Phase 45, and independently re-confirmed here
   (`SCOPE-PARALLEL-TRUE-FILES: 3`, `SCOPE-PARALLEL-FALSE-FILES: 1`, `kettle-testkit`/
   `kettle-compiler-plugin` carrying none). What kept it Pending was Phase 45's *gating criterion*, and that
   criterion's blocking claim — "the committed configuration is a slowdown" — is now measured to be
   condition-dependent rather than a property of the configuration. Keeping the requirement `[ ]` on the
   strength of a number now known to have been measured on a translated JVM would itself have been a
   bookkeeping error.
3. **The zero-diff implementation was argued, not assumed.** The one repo-level encoding of the lever
   (`gradle/gradle-daemon-jvm.properties`) is recorded as considered-and-rejected with reasons, and I
   confirmed the file does not exist. The rejection reasoning (it changes every developer's and every CI
   run's daemon JVM, and CI already runs native temurin) is sound — I read
   `.github/workflows/ci.yml` directly: `runs-on: ubuntu-latest`, `actions/setup-java@v4`,
   `distribution: temurin`, `java-version: '21'`, exactly as the gate evidence describes.

**Verdict on the tick: earned, at the edge, and correctly scoped.** A reviewer applying a stricter reading
of "implemented" could legitimately have rendered SC2 PARTIAL; no reviewer could legitimately call this
report's evidence base thin, evasive, or self-flattering.

---

## What would make it unambiguous next time

1. **One clause, three files.** Change the lead of the ROADMAP Phase 47 entry, the REQUIREMENTS footer and
   the STATE status from "Phase 45's 0.95 was an artifact of an x86_64-under-Rosetta test JVM" to
   "...an artifact of an x86_64-under-Rosetta test JVM *when Gradle project-level parallelism is held off*".
   The phase's own 47-02 evidence already says the arch change alone does not flip the sign (0.95 → 0.964);
   the compressed summaries should not say otherwise. Low effort, and it removes the single claim in this
   phase that its own evidence contradicts.
2. **Pick up carried-forward risk #2.** The skipped `os.arch` recurrence guard is the one small, portable
   repo artifact that would convert this lever from a document into an enforced fact — and would have made
   SC2's "implemented" clause unarguable. The phase was right to call it scope creep for a gap-closure
   phase; a future test-speed phase should not.

---

## Anti-Pattern Scan

| Check | Result |
|-------|--------|
| Numbers asserted in prose but absent from raw evidence | None found — every spot-checked figure re-derives from the evidence files' own per-run tables |
| Evidence files claiming a verdict their own gating table contradicts | None — 47-02's comparable leg self-reports `PARTIAL` with the unmet condition named |
| Discarded/re-rolled runs hidden | None — 3 + 2 + 2 discards disclosed with reasons, including one self-reported driver bug (`zsh` word-splitting) whose clean run was thrown away rather than spliced in |
| Scope claims resting on unfiltered git ranges that a concurrent phase could corrupt | None — every scope number is attribution-filtered; I re-verified the strongest ones unfiltered and they still hold |
| Requirement ticked with its limits stripped off | None — the limits travel with the tick in REQUIREMENTS.md, ROADMAP.md and STATE.md |
| Concurrent Phase 48 collision / corruption | None — Phase 48's two commits touched only `.planning/phases/48-*/` and `.planning/ROADMAP.md`'s own Phase 48 material; Phase 47's bookkeeping commit left SPEED-05, the Phase 48 section and the `0/4 Planned` progress row untouched |
| Working tree left dirty by measurement runs | None, including after my own 6 re-runs (`git status --porcelain --untracked-files=no` empty) |

---

_Verified: 2026-09-22T16:37:33Z at `f522efce`_
_Verifier: Claude (gsd-verifier), independent of the executing agent_
