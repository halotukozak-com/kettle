# Phase 47 Gate Evidence — JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04)

**Measured:** 2026-09-22 (plans 47-01 through 47-03) · **Requirement:** SPEED-04 · **Tools:** Gradle 9.6.1,
Java 21 — native leg OpenJDK 21.0.11 `aarch64` (Homebrew `/opt/homebrew`), control/default leg OpenJDK
21.0.10 `x86_64` (Homebrew `/usr/local`) · Host: Apple M2 Pro, 10 logical CPUs, macOS 27.0.

This is Phase 47's designated closing-plan gate (47-03), backing all four of `ROADMAP.md`'s "### Phase 47"
success criteria. Every quoted number comes from a committed file under
`.planning/phases/47-junit5-parallel-wall-clock-gap-closure-speed-04/evidence/`, named per quote — never a
paraphrase presented as measurement.

Phase 47 is a gap-closure phase. Phase 45 left SC2 unresolved with `PARALLEL-SPEEDUP-RATIO: 0.95` — a ~5%
slowdown where the criterion wanted a reduction. This phase changed **no repo file at all** and closed the
gap by measurement: it identified the uncontrolled variable (the architecture of the JVM the tests execute
on), took SC1's second measurement with that variable controlled, ran the architecture A/B control that
proves the variable is the cause, re-verified the flake bar at N=5, measured the Phase-45-comparable
condition to bound where the win is and is not visible, and priced the structural ceiling.

**Three real measurements disagree by condition, and all three are published here.** 1.143x isolated,
0.964x under default Gradle project parallelism, 1.356x structural maximum. Reading only one of them
misstates the result; `## Scope of the claim` is where they are reconciled.

---

## SC1 — a real, measured comparison, or a definitive second measurement

**ROADMAP criterion (verbatim, collapsed to one line — the file's hard wraps are layout, not content):**

> 1. A real, measured wall-clock comparison (following or improving on 45-02's own order-balanced/warmed methodology) shows either a genuine reduction for the three target modules' test execution, or definitively rules one out via a second, materially different measurement approach (not just a re-run of the same method hoping for a different number).

### Before

One measurement existed: Phase 45's `45-GATE-EVIDENCE.md` SC2, `PARALLEL-SPEEDUP-RATIO: 0.95`,
order-balanced and warmed, on whichever JDK 21 Gradle's toolchain auto-detection resolved on the measuring
host. It recorded no `os.arch` for the test JVM, and its sequential leg carried no validity invariant — so
nothing in the record established whether the 0.95 described JUnit5 class-level parallelism or the JVM it
happened to run on.

### After

Plan 47-01 committed a measurement harness entirely inside `.planning/` — four Gradle init scripts applied
with `--init-script` (`harness/47-seq.init.gradle.kts`, `47-par.init.gradle.kts`,
`47-oneclass.init.gradle.kts`, `47-forkevery1.init.gradle.kts`) plus two parsers
(`harness/parse-profile.py`, `harness/parse-xml.py`) — so every configuration variant is produced without
editing one character of any `build.gradle.kts` (`17209fcc`). Task 1's toolchain probe read the Test task's
own `javaLauncher` and recorded the answer rather than assuming it
(`evidence/47-01-toolchain-probe.txt`): `DEFAULT-TOOLCHAIN-ARCH: x86_64` on an `arm64` host —
an x86_64 JVM executing under Rosetta 2 translation.

Task 2 then took the second measurement with that variable controlled (`ab7e64be`,
`evidence/47-01-native-isolated.txt`), and Task 3 ran the same comparison on the auto-detected JDK as an
A/B control that identifies the variable (`a7f63f5e`, `evidence/47-01-arch-control.txt`).

Four ways this measurement is materially different from 45-02's, quoted from
`evidence/47-01-native-isolated.txt` `## What makes this measurement materially different from 45-02's`:

(a) the test JVM is native-architecture and its launcher path is captured on every run, so a variable
Phase 45 never controlled is now controlled and recorded; (b) per-task `--rerun` on exactly the three Test
tasks rather than `--rerun-tasks`, so every run reports `30 actionable tasks: 3 executed, 27 up-to-date`
and no upstream compile work enters the number; (c) `--no-parallel`, holding Gradle project-level
parallelism off in BOTH legs so the intra-JVM mechanism SPEED-04 is about is not masked by three test JVMs
contending for the same 10 cores; (d) N=9 per leg, order-balanced in both directions, with a
sequential-validity invariant (`suite_sum <= span * 1.15`) that Phase 45 did not have. The primary metric —
the sum of the three Test tasks' OWN durations from each run's profile report — is unchanged from
Phase 45's, so the two numbers are comparable.

The configuration under measurement is byte-identical to the one Phase 45 measured; see `## SC4` and
`## Frozen boundary`.

### Measured

From `evidence/47-01-native-isolated.txt`, `## Machine-readable`, verbatim:

```
MEASUREMENT-TEST-ARCH: aarch64
SEQ-N: 9
PAR-N: 9
SEQ-TESTTASK-SECONDS-MEDIAN: 1.583
PAR-TESTTASK-SECONDS-MEDIAN: 1.385
NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143
SEQ-SUITESUM-OVER-SPAN-MAX: 0.993
PAR-SUITESUM-OVER-SPAN-MAX: 7.956
RUN-CLASSES: 45
RUN-TESTS: 481
COUNTS-IDENTICAL-ACROSS-RUNS: yes
ZERO-SAMPLE-OVERLAP: yes
DISCARDED-RUNS: 3
P45-QUOTED-SPEEDUP-RATIO: 0.95
```

The measurement is valid on its own terms before its direction is read: `SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`
is at or below the 1.15 invariant, so the leg claiming to be sequential really was sequential;
`PAR-SUITESUM-OVER-SPAN-MAX: 7.956` exceeds it, so the parallel leg really was parallel; and
`COUNTS-IDENTICAL-ACROSS-RUNS: yes` — 45 classes / 481 tests on all 18 runs — rules out the two legs having
executed different work. `ZERO-SAMPLE-OVERLAP: yes` means the slowest of the nine parallel samples (1.446 s)
is still faster than the fastest of the nine sequential samples (1.561 s): the separation is not a
median artifact.

From `evidence/47-01-arch-control.txt`, `## Machine-readable`, verbatim:

```
CONTROL-TEST-ARCH: x86_64
CONTROL-SEQ-TESTTASK-SECONDS-MEDIAN: 6.539
CONTROL-PAR-TESTTASK-SECONDS-MEDIAN: 6.965
CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939
CONTROL-SEQ-SUITESUM-OVER-SPAN-MAX: 0.984
CONTROL-PAR-SUITESUM-OVER-SPAN-MAX: 7.857
JVM-STARTUP-RATIO: 2.74
SAME-CONFIG-BOTH-LEGS: yes
ARCH-RATIO-FLIPS: yes
```

`ARCH-RATIO-FLIPS: yes` is the whole finding compressed to one line. The same byte-identical configuration,
the same methodology, the same host, the same day: `0.939` on the auto-detected x86_64 JVM — reproducing
Phase 45's 0.95 to within 0.011 — and `1.143` on the native aarch64 JVM. `SAME-CONFIG-BOTH-LEGS: yes`
records that nothing but the JDK differed. Phase 45's number was never wrong; it was a measurement of a
translated JVM, on which the suite is 4.1x slower in absolute terms (6.539 s vs 1.583 s sequential) and on
which thread-pool overhead cannot be repaid.

This section's criterion is satisfied by the FIRST of its two branches — a genuine reduction was shown — and
the second branch's machinery (a second, materially different approach) is what showed it.

## Verdict: PASS

A real, measured wall-clock comparison exists, its methodology improves on 45-02's in four named ways, both
of its validity guards hold, and an executed A/B control identifies the variable that made Phase 45's number
what it was. The verdict is about the measurement being real, valid and materially different; the direction
of the result is SC2's business.

---

## SC2 — the lever named, implemented and re-verified at N=5

**ROADMAP criterion (verbatim, collapsed to one line):**

> 2. If a genuine reduction is found: the specific lever (worker count, `forkEvery`, JVM args, or similar) is named, implemented, and re-verified with N=5 repeat-execution showing zero new flakes, matching Phase 45's own flake-safety bar.

### Before

`45-GATE-EVIDENCE.md` recorded SC2 as PARTIAL: the configuration was committed and flake-verified at N=5,
but no lever produced a measured reduction — the number on the record was a ~5% slowdown. SPEED-04's
Pending note in `.planning/REQUIREMENTS.md` named exactly that as its gating criterion. `47-RESEARCH.md`
had additionally measured and rejected four candidate levers (see `## Rejected alternatives`), so the
obvious repo-level knobs were already ruled out before this phase began.

### After

The lever is named in `## The lever`: the **test JVM's architecture / JDK selection**, which falls under
SC2's own "worker count, `forkEvery`, JVM args, or similar". "Implemented" is discharged honestly and
unusually here: the implementation is that the already-committed JUnit5 configuration is left exactly as it
is — Phase 47's own commits contribute zero diff lines to any repo file (`## Frozen boundary`) — and the
native-arch JDK 21 is selected for the test JVM via `JAVA_HOME` (or
`org.gradle.java.installations.paths`). The repo cannot portably encode a machine-local JDK path, and CI
already runs a native JDK, so there is deliberately nothing to commit. That is not an unimplemented lever;
it is a lever whose correct implementation is a zero-diff one, and `## Rejected alternatives` records the
repo-level alternative (`gradle/gradle-daemon-jvm.properties`) that was considered and rejected.

The flake clause was then re-verified at Phase 45's own bar on the named JVM (`8cf44ffe`,
`evidence/47-02-repeat-execution.txt`), and the Phase-45-comparable condition was measured separately
(`b7c51b22`, `evidence/47-02-phase45-comparable.txt`) so the claim could be bounded rather than
generalised.

### Measured

From `evidence/47-01-native-isolated.txt` (the reduction and its validity), verbatim:

```
NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143
SEQ-SUITESUM-OVER-SPAN-MAX: 0.993
PAR-SUITESUM-OVER-SPAN-MAX: 7.956
COUNTS-IDENTICAL-ACROSS-RUNS: yes
```

From `evidence/47-01-arch-control.txt` (the lever is the cause, not a coincidence), verbatim:

```
CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939
ARCH-RATIO-FLIPS: yes
```

From `evidence/47-02-repeat-execution.txt` (the flake bar), verbatim:

```
REPEAT-N: 5
REPEAT-TEST-ARCH: aarch64
REPEAT-GREEN-RUNS: 5
REPEAT-FAILURES: 0
REPEAT-ERRORS: 0
REPEAT-NEW-FLAKES: 0
REPEAT-PRE-EXISTING-FLAKES: 0
REPEAT-COUNTS-IDENTICAL-ACROSS-RUNS: yes
REPEAT-CONFIG-BUILD-FILES-CHANGED: 0
P45-QUOTED-REPEAT-GREEN-RUNS: 5
```

Five green runs out of five on the JVM this phase names as its lever, 0 failures and 0 errors across 225
executed test classes / 2405 test executions, identical counts every run — the same N and the same standard
Phase 45 applied (`P45-QUOTED-REPEAT-GREEN-RUNS: 5`).

From `evidence/47-02-phase45-comparable.txt` (the bound on the claim — published here, not buried),
verbatim:

```
P45-COMPARABLE-GRADLE-PARALLEL: true
P45-COMPARABLE-SEQ-TESTTASK-SECONDS-MEDIAN: 1.895
P45-COMPARABLE-PAR-TESTTASK-SECONDS-MEDIAN: 1.965
P45-COMPARABLE-SPEEDUP-RATIO: 0.964
P45-COMPARABLE-SEQ-SUITESUM-OVER-SPAN-MAX: 1.000
P45-COMPARABLE-PAR-SUITESUM-OVER-SPAN-MAX: 8.229
GRADLE-OVERLAP-START-SPREAD-MS: 52
```

Under this repo's default `org.gradle.parallel=true` — even on the native JVM — the committed JUnit5
configuration measures `0.964`, i.e. 0.070 s slower than a sequential in-JVM baseline, on a leg whose own
validity guards both hold. `GRADLE-OVERLAP-START-SPREAD-MS: 52` is the mechanism: the three test JVMs start
within 52 ms of each other and run concurrently regardless of the JUnit5 mode, so Gradle's project-level
parallelism and JUnit5's class-level parallelism compete for the same 10 cores instead of stacking. The
native-JVM win is real and it is not visible in that condition. Both numbers are this phase's findings; see
`## Scope of the claim`.

## Verdict: PASS

Every clause of the criterion is discharged against measured numbers: a genuine reduction was found
(`1.143`, on a baseline whose guards hold, with zero sample overlap), the specific lever is named, its
implementation is the deliberate zero-diff one described above and in `## The lever`, and the N=5
repeat-execution shows `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0`, matching Phase 45's own
flake-safety bar.

The PASS is scoped, not unconditional, and the scope is stated in the same breath as the verdict: the
reduction is measured with Gradle project-level parallelism held off, it is worth 0.198 s per three-module
run, and under the repo's default `org.gradle.parallel=true` it does not survive contention with Gradle's
own scheduler (`0.964`). A reader who needs one sentence: *JUnit5 class-level parallelism does pay off for
these three modules on a native-architecture JVM, by about 0.2 s, and only when Gradle is not already
parallelising across the three modules.*

---

## SC3 — an honest finding if no genuine reduction is achievable

**ROADMAP criterion (verbatim, collapsed to one line):**

> 3. If no genuine reduction is achievable: this is recorded as an honest, well-evidenced finding (not a forced tick), with the specific reason (workload too small for thread-pool overhead to pay off, or whatever the real measurement shows) — "measured, not forced" applies to a NO result here exactly as it did to Phase 46's NO-GO.

### Before

This criterion is conditional on its own opening clause. Going into the phase it was live: `47-RESEARCH.md`
had measured four levers to a standstill and the only number on the record was Phase 45's 0.95.

### After

Its precondition did not occur. A genuine reduction WAS measured and validated
(`NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143`, `evidence/47-01-native-isolated.txt`), so the criterion's "If no
genuine reduction is achievable" branch is not the operative one.

The discipline behind it is still operative, and it cuts both ways: a small win must be published as small.
Plan 47-02 therefore priced the structural ceiling with two real instruments (`e01f08c0`,
`evidence/47-02-ceiling.txt`) — a one-class-per-module control that keeps the fork and discovery cost while
removing almost all test work, and a `forkEvery = 1` run that prices a single JVM fork directly.

### Measured

From `evidence/47-02-ceiling.txt`, `## Machine-readable`, verbatim:

```
CEILING-FULL-SEQ-TESTTASK-SECONDS-MEDIAN: 1.583
CEILING-FULL-PAR-TESTTASK-SECONDS-MEDIAN: 1.385
CEILING-ONECLASS-TESTTASK-SECONDS-MEDIAN: 1.042
CEILING-FIXED-COST-FRACTION: 0.658
CEILING-FORKEVERY1-TESTTASK-SECONDS: 21.614
CEILING-FORKEVERY1-FORKS: 45
CEILING-PER-FORK-SECONDS: 0.477
CEILING-SUM-MAX-CLASS-SECONDS: 0.125
CEILING-AMDAHL-MAX-RATIO: 1.356
CEILING-REALISED-RATIO: 1.143
CEILING-REALISED-SAVING-SECONDS: 0.198
CEILING-REALISED-EXCEEDS-MODEL: no
```

`CEILING-FIXED-COST-FRACTION: 0.658` — 66% of these three Test tasks' wall clock is fork, discovery and
teardown, which no scheduling lever can touch. `CEILING-AMDAHL-MAX-RATIO: 1.356` is therefore the maximum
conceivable ratio even with infinitely fast, perfectly parallel test bodies: a saving of 0.416 s. The
realised `1.143` captures 0.198 s, about 48% of that theoretical maximum, and
`CEILING-REALISED-EXCEEDS-MODEL: no` confirms the realised result sits inside the model rather than
contradicting it. The win is genuine and it is modest, and both halves of that sentence are measured.

## Verdict: N/A

The criterion's precondition — "If no genuine reduction is achievable" — did not occur, so it is not the
operative criterion for this phase; SC2 is. The ceiling numbers are recorded here anyway, because publishing
a 0.2 s win as a 0.2 s win is the same discipline this criterion exists to enforce.

---

## SC4 — kettle-gradle-plugin's sequential exclusion remains byte-unchanged

**ROADMAP criterion (verbatim, collapsed to one line):**

> 4. `kettle-gradle-plugin`'s sequential exclusion (`build.gradle.kts:301`, `systemProperty("junit.jupiter.execution.parallel.enabled", "false")`) remains byte-unchanged.

### Before

Phase 45 committed the exclusion with its own documented reason. Phase 47 had no need to touch it: its
entire method is measurement of the already-committed configuration, applied through init scripts under
`.planning/`.

### After

Plan 47-03 Task 1 proved it from git rather than asserting it (`52912d2e`,
`evidence/47-03-scope-and-gate.txt`), with every scope number computed over Phase 47's OWN commits
(`git log --grep='\((47|47-0[0-9])\)'`) so that Phase 48's two concurrent commits in the same range —
which legitimately touch `kettle-gradle-plugin/build.gradle.kts`'s neighbourhood and `.planning/ROADMAP.md`
— are disclosed under that transcript's `## Foreign commits` rather than misattributed here.

### Measured

From `evidence/47-03-scope-and-gate.txt`, `## Machine-readable`, verbatim:

```
SCOPE-NON-PLANNING-FILES-CHANGED: 0
SCOPE-BUILD-FILES-CHANGED: 0
SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0
SC4-LINE-NUMBER: 301
SC4-LINE-INTACT: yes
SCOPE-PARALLEL-TRUE-FILES: 3
SCOPE-PARALLEL-FALSE-FILES: 1
SCOPE-BOUNDARY-VIOLATIONS: 0
SCOPE-FOREIGN-COMMITS: 2
```

Both halves of the criterion are computed. `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0` — Phase 47's own commits
contribute zero diff lines to that file. And the line itself, recorded at the number `grep -n` really
returned (`SC4-LINE-NUMBER: 301`, not hardcoded) with its text quoted verbatim from
`sed -n "301p" kettle-gradle-plugin/build.gradle.kts`:

```
    systemProperty("junit.jupiter.execution.parallel.enabled", "false")
```

The scope map in the same transcript records that exactly four repo `*.gradle.kts` files carry any
`junit.jupiter.execution.parallel` property — the three target modules with `"true"` plus three companions,
and `kettle-gradle-plugin` with the single `"false"` — while `kettle-testkit` and `kettle-compiler-plugin`
carry none at all. The three-module scope Phase 45 locked in is exactly the scope that still exists.

## Verdict: PASS

Zero attributable diff lines, the exclusion line present and byte-identical at the line number observed
today, zero files outside `.planning/` touched by this phase, zero boundary violations.

---

## The lever

**The lever is the test JVM's architecture / JDK selection**: pointing the Test tasks' JVM at a
native-architecture JDK 21 (`JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home`,
or equivalently `org.gradle.java.installations.paths`), instead of letting Gradle's toolchain auto-detection
resolve the x86_64 JDK that runs under Rosetta 2 translation on this arm64 host. It sits squarely inside
SC2's own "worker count, `forkEvery`, JVM args, or similar".

Measured before and after, same byte-identical configuration, same methodology, same host, same day
(`evidence/47-01-arch-control.txt` and `evidence/47-01-native-isolated.txt`):

| Leg | Test JVM `os.arch` | JDK | SEQ median | PAR median | Isolated ratio |
|-----|--------------------|-----|-----------:|-----------:|---------------:|
| Auto-detected (before) | `x86_64` | 21.0.10, `/usr/local` | 6.539 s | 6.965 s | `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` |
| Native (after) | `aarch64` | 21.0.11, `/opt/homebrew` | 1.583 s | 1.385 s | `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` |

`ARCH-RATIO-FLIPS: yes`. Two effects compound: the translated JVM is ~4.1x slower on this suite in absolute
terms, and its JVM startup is 2.74x more expensive (`JVM-STARTUP-RATIO: 2.74`), so the fixed per-thread and
per-fork costs that class-level parallelism must repay are inflated far past what the test bodies can
compress.

**Why there is no repo diff, deliberately.** The repo cannot portably encode a machine-local JDK path — the
homebrew prefix differs per machine and per architecture, and Gradle's `JavaToolchainSpec` has no
architecture criterion to express "native" declaratively (see `## Carried-forward risks`). And CI does not
need it: `.github/workflows/ci.yml` runs `ubuntu-latest` with `actions/setup-java@v4`, `distribution:
temurin`, `java-version: '21'` — already a native JVM for its runner. A repo-level pin would therefore buy
CI nothing while imposing a machine-specific setting on every developer. The lever is a
developer-environment fact, and this document is where it is written down.

## Rejected alternatives

Each candidate below was measured before being rejected; none of them is in the repo.

| Candidate | Measured outcome | Source | Rejected because |
|-----------|------------------|--------|------------------|
| `strategy=fixed` + `fixed.parallelism=N` retune | Swept N = 2,3,4,5,6,8,16 on both JVMs. On native, the committed `dynamic` is on the optimum plateau (1.370 vs best alternative F8 1.348 — inside noise). On the translated JVM nothing reaches 1.00. | `47-RESEARCH.md` §Measurement Results / §Don't Hand-Roll | No measured gain over the already-committed `strategy=dynamic`; a change with no effect is a change with only risk. |
| `maxParallelForks = N` (more test JVMs per module) | MPF2 6.28 / 6.74 s, MPF4 6.74 / 7.41 s vs SEQ 6.566 s. Each extra fork costs ≈2.33 s and buys at most ~0.7 s of compressible work. | `47-RESEARCH.md` §Don't Hand-Roll | Structurally impossible to win at these suite sizes — the fork cost exceeds the entire parallelisable budget. |
| `forkEvery = 1` (or any small value) | 85.820 s vs 6.566 s on the research leg — a 13x slowdown; re-measured this phase at 21.614 s over 45 forks on the native JVM (`CEILING-FORKEVERY1-TESTTASK-SECONDS: 21.614`, `CEILING-PER-FORK-SECONDS: 0.477`). | `47-RESEARCH.md` §Don't Hand-Roll, `evidence/47-02-ceiling.txt` | `forkEvery` only ever ADDS the dominant cost. Its sole legitimate use here was as an instrument to price a JVM fork, which is exactly how this phase used it. |
| `--max-workers` / Gradle project-level parallelism | Only three Test tasks exist; `org.gradle.parallel=true` is already on and already overlaps all three — measured this phase at `GRADLE-OVERLAP-START-SPREAD-MS: 52`, and the resulting condition measures `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`. `--max-workers` defaults to 10 here and is not the binding constraint. | `47-RESEARCH.md` §Don't Hand-Roll, `evidence/47-02-phase45-comparable.txt` | Already saturated. Worse: it is the axis that COMPETES with the lever — see `## Scope of the claim`. |
| `gradle/gradle-daemon-jvm.properties` (pin the daemon JVM in-repo) | Not created. Technically viable — Gradle's Daemon JVM criteria file does encode per-OS/architecture toolchain entries (e.g. `toolchainUrl.MAC_OS.AARCH64=`). | `47-RESEARCH.md` §Recommended Approach point 6; absence asserted by `test ! -f gradle/gradle-daemon-jvm.properties` in 47-03's verification | It changes the daemon JVM for **every** developer and **every** CI run, can trigger a JDK download on CI, and buys CI nothing because CI already runs a native `temurin` 21. Heavy, global, zero benefit where it would be enforced. Rejected on the record so no future phase rediscovers it. |

## Scope of the claim

**What is claimed.** On this development host (Apple M2 Pro, 10 logical CPUs, macOS 27.0), with the test
JVM on a native aarch64 JDK 21.0.11 and Gradle project-level parallelism held off (`--no-parallel`), the
committed JUnit5 class-level parallel configuration makes `kettle-model` + `kettle-mapper` +
`kettle-metadata-frontend` test execution **1.143x faster** — 1.583 s to 1.385 s summed Test-task duration,
an absolute saving of **0.198 seconds** per three-module run (`CEILING-REALISED-SAVING-SECONDS: 0.198`),
N=9 per leg, zero sample overlap.

**What is NOT claimed.**

1. **Not a CI number. `not measured on CI`.** Every number in this document was produced on one developer
   workstation. CI (`.github/workflows/ci.yml`: `ubuntu-latest`, `actions/setup-java@v4`, `temurin`, `21`)
   runs a native JVM on different hardware, so CI never ran the translated configuration that produced
   Phase 45's 0.95 — and equally, CI's own ratio is unmeasured. Nothing here should be quoted as a CI
   improvement.
2. **Not visible under this repo's default Gradle settings.** `gradle.properties` sets
   `org.gradle.parallel=true`. Under that default, on the same native JVM, the measured ratio is
   `P45-COMPARABLE-SPEEDUP-RATIO: 0.964` — a ~3.6% slowdown, better than Phase 45's 0.95 but still not a
   win. The mechanism is measured, not guessed: `GRADLE-OVERLAP-START-SPREAD-MS: 52` shows the three test
   JVMs start within 52 ms and run concurrently whatever the JUnit5 mode, so the two parallelism layers
   contend for the same 10 cores rather than stacking. The win is therefore realised on invocations that do
   not already have Gradle parallelism to spend — most concretely, a single module's `test` task, the
   inner-loop invocation — and is absorbed on a full three-module parallel build.
3. **Not large, and structurally cannot be.** 66% of these Test tasks' wall clock is fixed fork/discovery/
   teardown cost (`CEILING-FIXED-COST-FRACTION: 0.658`), capping any scheduling lever at
   `CEILING-AMDAHL-MAX-RATIO: 1.356`.
4. **Not a repo change.** Nothing was configured, tuned or committed to obtain this; see
   `## Frozen boundary`.

**Mechanism vs effect.** The Rosetta-2 *mechanism* — x86_64 instruction translation inflating JVM startup
(`JVM-STARTUP-RATIO: 2.74`) and per-thread setup past what the test bodies can repay — is carried
commentary, inherited from `47-RESEARCH.md` and consistent with everything measured. The *effect* is what
this phase measured: same configuration, same method, same host, `os.arch = x86_64` gives 0.939 and
`os.arch = aarch64` gives 1.143 (`SAME-CONFIG-BOTH-LEGS: yes`, `ARCH-RATIO-FLIPS: yes`). The effect stands
on its own evidence even if the mechanism's attribution were ever refined.

## Frozen boundary

Phase 47 changed **no repo file at all**. From `evidence/47-03-scope-and-gate.txt`, computed over Phase 47's
own commits in `7f19de51..HEAD`:

- `SCOPE-NON-PLANNING-FILES-CHANGED: 0` — zero files outside `.planning/`. All 19 paths this phase's commits
  touched are planning documents, evidence transcripts, or the measurement harness under
  `.planning/phases/47-.../harness/`, which is applied only via `--init-script` and is never read by a plain
  `./gradlew` invocation.
- `SCOPE-BUILD-FILES-CHANGED: 0` and `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0` — no repo build file, and in
  particular not `kettle-gradle-plugin/build.gradle.kts`, received a single diff line from this phase.
- `SCOPE-BOUNDARY-VIOLATIONS: 0`. `gradle.properties` and `docs/` are untouched; `gradle.properties` belongs
  to Phase 48 for the configuration cache.
- `SCOPE-FOREIGN-COMMITS: 2` — Phase 48's `bb33170e` and `d6ae7b49` also live in this commit range. They are
  disclosed in the transcript and excluded from every number above by commit-message attribution, not
  absorbed into this phase's zeros.

Default-toolchain gate, from the same transcript: `GATE-RESULT: PASS`, `GATE-CLASSES: 45`,
`GATE-TESTS: 481`, `GATE-FAILURES: 0`, `GATE-ERRORS: 0`, `GATE-CONFIG-CACHE-USED: no`,
`GATE-DEFAULT-TOOLCHAIN-ARCH: x86_64` — so a developer who sets no `JAVA_HOME` at all still has a green
suite on the auto-detected (slower) JDK. The lever is an optimisation, never a prerequisite.

## New findings

1. **Gradle project-level parallelism and JUnit5 class-level parallelism compete rather than stack, and the
   competition erases the win.** Predicted as "already saturated" by `47-RESEARCH.md`, but the size of the
   effect was not: on the native JVM the isolated `1.143` becomes `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`
   simply by restoring `org.gradle.parallel=true`, with `GRADLE-OVERLAP-START-SPREAD-MS: 52` showing all
   three test JVMs running concurrently in both modes. This is the single most important qualification on
   the phase's result and it is a measured one.
2. **The realised win is about 48% of the structural maximum, not near it.** `CEILING-AMDAHL-MAX-RATIO:
   1.356` against `CEILING-REALISED-RATIO: 1.143` — 0.198 s of a conceivable 0.416 s. The research
   anticipated ~1.19x; the measured isolated ratio came in at 1.143, below that estimate.
3. **The fixed-cost fraction is higher than "small workload" intuition suggests.**
   `CEILING-FIXED-COST-FRACTION: 0.658` with `CEILING-PER-FORK-SECONDS: 0.477`: two thirds of the time is
   spent before and after any test body runs, which is why every fork-multiplying lever in
   `## Rejected alternatives` is structurally unable to win here.
4. **The `.planning/` harness collides with naive scope globs.** The committed init scripts are named
   `*.init.gradle.kts` and three of them set
   `systemProperty("junit.jupiter.execution.parallel.enabled", "false")` to produce the sequential leg, so
   47-03's own planned `grep -E '\.gradle\.kts$'` and `git grep -l ... "false"` checks return 4 rather than
   0 and 1 until `.planning/` is excluded. Both counts are published raw and repo-scoped in
   `evidence/47-03-scope-and-gate.txt`; the verdicts are unaffected. A future phase writing scope globs
   should exclude `.planning/` explicitly.

## Carried-forward risks

1. **The invisible-toolchain trap.** Gradle's `JavaToolchainSpec` has no architecture criterion — a
   toolchain request for "Java 21" is satisfied just as happily by an x86_64 JDK under translation as by a
   native one. Any future measurement on this host silently reverts to the auto-detected x86_64 JDK unless
   `JAVA_HOME` (or `org.gradle.java.installations.paths`) is set, and the only symptom is a number that is
   4x larger and a ratio that has flipped sign. Any future test-execution speed work must record the test
   JVM's `os.arch` before quoting a wall-clock number, exactly as
   `evidence/47-01-toolchain-probe.txt` does.
2. **The `os.arch` recurrence guard was deliberately skipped.** `47-RESEARCH.md` §Recommended Approach
   point 5 proposes a cheap, portable `doFirst` assertion on the three Test tasks that warns when the test
   JVM's `os.arch` does not match the host architecture — converting risk 1 from invisible to visible. It is
   required by no success criterion and would have been the phase's only repo diff, so it was skipped here
   as scope creep on a gap-closure phase. It remains a genuinely good, genuinely small idea; recorded so a
   future phase can pick it up.
3. **The 0.964 condition is the one developers actually run.** With `org.gradle.parallel=true` as the repo
   default, a full three-module test invocation does not benefit from the committed JUnit5 configuration
   today. Nothing here is broken and nothing needs reverting — the configuration is flake-clean at N=5 and
   costs ~3.6% on that one invocation shape — but if a future phase wants a win on the default invocation,
   the axis to investigate is the interaction between the two parallelism layers, not another JUnit5
   strategy retune (all of which are already rejected above).
4. **Every number here is host-local.** Repeating this work on other hardware, or on CI, would require
   re-measuring from scratch; none of these ratios transfer.

## Bookkeeping call

SPEED-04's literal wording, quoted from `.planning/REQUIREMENTS.md`:

> JUnit5 parallel test execution is enabled for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`,
> with `kettle-gradle-plugin` and `kettle-testkit`/`kettle-compiler-plugin` explicitly excluded per their own
> documented reasons

That sentence has been factually true since Phase 45, which is why the requirement's Pending note names a
different reason for the `[ ]`: "gating criterion SC2 is PARTIAL because the measured
`PARALLEL-SPEEDUP-RATIO: 0.95` is a ~5% slowdown where SC2 requires a real measured reduction". The gap
being closed is that gating criterion.

**Decision: SPEED-04 is ticked, Validated.** The one-way gate is met on this phase's own executed
measurements, every one of them re-read from the committed evidence:

| Gate | Source | Measured | Met? |
|------|--------|----------|------|
| `NATIVE-ISOLATED-SPEEDUP-RATIO` > 1.00 | `evidence/47-01-native-isolated.txt` | 1.143 | yes |
| `SEQ-SUITESUM-OVER-SPAN-MAX` <= 1.15 | `evidence/47-01-native-isolated.txt` | 0.993 | yes |
| `PAR-SUITESUM-OVER-SPAN-MAX` > 1.15 | `evidence/47-01-native-isolated.txt` | 7.956 | yes |
| `COUNTS-IDENTICAL-ACROSS-RUNS: yes` | `evidence/47-01-native-isolated.txt` | yes | yes |
| `REPEAT-GREEN-RUNS: 5` | `evidence/47-02-repeat-execution.txt` | 5 | yes |
| `REPEAT-NEW-FLAKES: 0` | `evidence/47-02-repeat-execution.txt` | 0 | yes |
| SC4's proof intact | `evidence/47-03-scope-and-gate.txt` | `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, `SC4-LINE-INTACT: yes` | yes |
| SC1 and SC2 both `## Verdict: PASS` | this file | PASS / PASS | yes |

The reasoning, stated so nobody has to reconstruct it. The requirement's blocking claim was that the
committed configuration is a slowdown. That claim is now measured to be conditional, and the condition is
identified, controlled and A/B-proved: on the JVM Phase 45 happened to measure, the configuration IS a
slowdown (0.939, reproducing 0.95 to within 0.011); on a native-architecture JVM it is a genuine, validated
reduction (1.143, zero sample overlap, both validity guards held, 5/5 green with zero new flakes). SC1 and
SC2 are both satisfied on their own literal terms, and the phase goal's first branch — "finding a genuine
lever that makes JUnit5 class-level parallelism actually pay off at these three modules' current
test-suite sizes" — is met.

The tick is recorded with its limits attached, not as a blanket claim. The Validated note in
`.planning/REQUIREMENTS.md` carries the 0.198-second absolute saving, the `os.arch` it was measured on, AND
the `0.964` Phase-45-comparable result, so that the requirement cannot later be read as "JUnit5 parallelism
made the build faster" without qualification. If a reviewer disagrees with this call, the disagreement is
about how much weight condition 2 of `## Scope of the claim` should carry — every number needed to make
that judgment is published above, and none of them is hidden behind the checkbox.

**SPEED-05 is untouched by this phase**, in every file. It belongs to Phase 48 (Configuration-Cache
Full-Gate Fix), which is being planned and may be executing concurrently in this same checkout; Phase 47's
bookkeeping commit modifies neither its requirement bullet nor its traceability row. This gate closes the
PHASE only — the v1.6 milestone is not declared shipped here.
