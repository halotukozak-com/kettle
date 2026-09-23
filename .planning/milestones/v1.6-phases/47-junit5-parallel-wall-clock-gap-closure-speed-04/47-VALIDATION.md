---
phase: 47
slug: junit5-parallel-wall-clock-gap-closure-speed-04
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-22
---

# Phase 47 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

**Reconciled to the committed plans, not to the research draft.** `47-RESEARCH.md`'s
`## Validation Architecture` section sketched this contract before the plans existed, and five of its
statements drifted from what 47-01/47-02/47-03 actually do. The corrections, so nobody executes against the
draft:

| Research draft | What the committed plans actually do |
|----------------|--------------------------------------|
| The harness should be "materialised under the phase's own scratch/evidence area, **not** committed" | It IS committed, under `.planning/phases/47-.../harness/` — `47-seq.init.gradle.kts`, `47-par.init.gradle.kts`, `parse-profile.py`, `parse-xml.py` (47-01 Task 1) and `47-oneclass.init.gradle.kts`, `47-forkevery1.init.gradle.kts` (47-02 Task 3). That is not "build logic": nothing under a module changes, every variant is applied with `-I`, and a committed harness is what makes the numbers re-runnable by a later phase. |
| `45 classes / 481 tests on every run` as a fixed count check | The plans explicitly FORBID hardcoding an expected count. `RUN-CLASSES` / `RUN-TESTS` are recorded from the real runs, and the assertion is `COUNTS-IDENTICAL-ACROSS-RUNS` plus cross-file agreement between 47-01's and 47-02's counts. |
| Per-wave sampling via `./gradlew check`, phase gate via `scripts/blanket-gate.sh` | Neither is run anywhere in this phase. The phase changes **zero** build and source files, so `check`/blanket-gate would be proving something no change can have broken. The phase's real gate is 47-03 Task 1's three-module green run on the **default auto-detected toolchain** — the JDK a developer gets when they set no `JAVA_HOME`, which is precisely the case every other run in the phase does not cover. |
| Wave 0 gap: "measurement harness (init scripts + profile/XML parser)" | Not a Wave 0 gap. 47-01 Task 1 (wave 1) IS the harness-building task, and its own `<automated>` verify executes both parsers against a real profile report and real JUnit XML before any measurement consumes them. Nothing downstream references a test that does not yet exist. |
| SC4 static check via `git diff --name-only <base> HEAD -- '*.gradle.kts'` | Replaced in all three plans by a whole-diff form filtered with `grep -v '^\.planning/'`, and filtered again to Phase 47's OWN commits by message. A wildcarded pathspec (`kettle-*/src`) is a silent false negative on this machine's git, and Phase 48 may land its own `kettle-gradle-plugin/build.gradle.kts` / `gradle.properties` / `.planning/ROADMAP.md` commits inside the same sha range. |

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4 (`gradle/libs.versions.toml`), driven by Gradle 9.6.1 `Test` tasks via `useJUnitPlatform()` |
| **Config file** | The committed `tasks.test { }` blocks in `kettle-model/build.gradle.kts:14`, `kettle-mapper/build.gradle.kts:18`, `kettle-metadata-frontend/build.gradle.kts:25`. No `junit-platform.properties` anywhere. **This phase adds, removes and edits none of it** — the four `systemProperty` lines are the object under measurement, not a deliverable. |
| **Quick run command** | `./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun :kettle-metadata-frontend:test --rerun --console=plain` |
| **Measurement command** | The same, plus `--profile [--no-parallel]` and `-I .planning/phases/47-.../harness/47-{seq,par,oneclass,forkevery1}.init.gradle.kts`, with `JAVA_HOME` pointing at the leg's JDK |
| **Parsers** | `python3 harness/parse-profile.py <profile.html>` (per-Test-task seconds + `SUM`) and `python3 harness/parse-xml.py <module>...` (classes / tests / `suite_sum` / `span` / ratio). `python3` is confirmed present and is hardcoded on purpose — six `<verify>` blocks invoke it by that name, so 47-01 Task 1 stops rather than swapping runtimes if the Step 0 probe fails. |
| **Full suite command** | Not used. Zero build files and zero source files change in this phase, so `./gradlew check` and `scripts/blanket-gate.sh` have nothing to regress against. The gate is 47-03 Task 1's default-toolchain three-module run. |
| **Estimated runtime** | One three-module `--rerun` invocation: ~1.9 s on a native aarch64 test JVM, ~8.7 s on the x86_64/Rosetta JDK (47-RESEARCH.md's measured figures, to be re-established by 47-01). Per task: 47-01 T2 ≈ 20 invocations, 47-01 T3 ≈ 12 + a no-Gradle microbenchmark, 47-02 T1 ≈ 12, 47-02 T2 = 5 + 1 in the verify, 47-02 T3 = 4, 47-03 T1 = 1 + 1 in the verify. Daemon forks after each `JAVA_HOME` switch dominate the wall clock, not the tests. |

**Every check in this phase is a real Gradle invocation or a git computation.** There are no new `*Test.kt`
files and none should be written: Phase 47's assertions are about *numbers in committed evidence files* and
about *the git history*, not about product behaviour.

**Idle-machine precondition is part of the contract.** Phase 48 may be executing Gradle in this same
checkout. Every timed block opens with `./gradlew --status` (no BUSY daemon) and a process-list check; a run
killed by daemon/project-lock contention is discarded and replaced, recorded under `## Discarded runs`, and
is never reported as a measurement finding.

**No `--configuration-cache` anywhere in this phase** — `GATE-CC-OPTIN-MODE: flag-only` after Phase 45, and
Phase 48 owns that subsystem.

---

## Phase Requirements → Test Map

| Req / SC | Behavior | Test Type | Automated Command | File Exists? |
|----------|----------|-----------|-------------------|--------------|
| SPEED-04 / SC1 | The harness is real, committed and re-runnable, and the JDK that actually executed the tests is captured from the Test task's own `javaLauncher` | mechanical + real Gradle probe | `test -f` on all four harness files, `grep -qF projectsEvaluated`, then the verify RUNS `python3 parse-profile.py` on the newest `build/reports/profile/profile-*.html` (must find 3 tasks + a `SUM`) and `python3 parse-xml.py` on the three modules (must report 3 modules), and independently reads `os.arch` out of the recorded `NATIVE-JDK-HOME` | ✅ built + verified by 47-01 Task 1 (wave 1) |
| SPEED-04 / SC1 | A second, materially different measurement exists: native-arch test JVM, per-task `--rerun`, `--no-parallel`, N=9 per leg, order-balanced | measurement + arithmetic re-derivation | 18 real `JAVA_HOME=<native> ./gradlew … --profile --no-parallel` runs; the verify's `node -e` recomputes both medians, both min/max pairs, `NATIVE-ISOLATED-SPEEDUP-RATIO` and `ZERO-SAMPLE-OVERLAP` from the 18 recorded per-run values and rejects any mismatch > 0.002 s / 0.005 | ✅ produced by 47-01 Task 2 (wave 1) |
| SPEED-04 / SC1 | The sequential leg is genuinely sequential, and the parallel leg is genuinely parallel | invariant check on real JUnit XML | `parse-xml.py`'s `suite_sum/span` per module per run: `SEQ-SUITESUM-OVER-SPAN-MAX <= 1.15` and `PAR-SUITESUM-OVER-SPAN-MAX > 1.15`, both recorded as numbers and both re-read by 47-01 T2's, 47-03 T2's and 47-03 T3's verifies | ✅ 47-01 Task 2 (wave 1); re-gated in 47-03 Tasks 2 and 3 (wave 3) |
| SPEED-04 / SC1 | The lever is identified by an executed A/B, not by citing research: same commit, same config, two JDKs | measurement (control) | 10 real runs on the default auto-detected toolchain + a no-Gradle `java -version`/compute microbenchmark; the verify recomputes `CONTROL-ISOLATED-SPEEDUP-RATIO` from its own medians, recomputes `JVM-STARTUP-RATIO`, and checks `ARCH-RATIO-FLIPS` against both measured ratios and both architectures **in both directions** | ✅ produced by 47-01 Task 3 (wave 1) |
| SPEED-04 / SC1 | The result is comparable with 45-02's own invocation conditions (`org.gradle.parallel=true`, no `--no-parallel`) | measurement | 10 real runs, same JDK as 47-01's primary (the verify compares the two files' `*-JDK-HOME` and class counts), ratio recomputed from its own medians by `node -e` | ✅ produced by 47-02 Task 1 (wave 2) |
| SPEED-04 / SC2 | The named lever is re-verified at Phase 45's own flake bar: N=5, zero new flakes | repeat-execution | 5 real runs with Gradle's exit status captured directly (never through a pipe), failures/errors read from `*/build/test-results/test/TEST-*.xml`; then the verify **executes one further real green run** from a cleared `test-results` directory and confirms 0 failures and the same class count the transcript claims | ✅ produced by 47-02 Task 2 (wave 2) |
| SPEED-04 / SC3 | The honest ceiling is measured, not asserted, and the win is published in seconds | measurement (2 instruments) | one-class control × 3 (`filter { includeTestsMatching(...) }` via init script) + one `forkEvery = 1` run; the verify recomputes `CEILING-FIXED-COST-FRACTION`, `CEILING-AMDAHL-MAX-RATIO`, `CEILING-PER-FORK-SECONDS` and `CEILING-REALISED-SAVING-SECONDS` from this file's own inputs and checks `CEILING-REALISED-EXCEEDS-MODEL` in both directions | ✅ produced by 47-02 Task 3 (wave 2) |
| SPEED-04 / SC4 | `kettle-gradle-plugin`'s sequential exclusion is byte-unchanged, and the whole phase changed nothing outside `.planning/` | mechanical git computation | `git log <base>..HEAD -E --grep='\((47\|47-0[0-9])\)' --format= --name-only \| grep -v '^\.planning/'` (empty), the same filtered log with `-p -- kettle-gradle-plugin/build.gradle.kts \| wc -l` (0), `grep -n` for the exclusion line with its number RECORDED not hardcoded and its text asserted byte-identical, `git grep -l` for the `"true"`/`"false"` file counts (3 / 1) and for `kettle-testkit`/`kettle-compiler-plugin` (0) — the verify recomputes every `SCOPE-*`/`SC4-*` number and compares it to the transcript | ✅ rendered + verified by 47-03 Task 1 (wave 3) |
| SPEED-04 / SC4 | The three modules are green on the JDK a developer gets with no `JAVA_HOME` set | integration (real Gradle) | `./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun :kettle-metadata-frontend:test --rerun`, exit status read directly, per-module counts from the XML; the verify reproduces the run from a cleared `test-results` directory | ✅ 47-03 Task 1 (wave 3) |
| SPEED-04 / SC1-SC4 | A written verdict per criterion exists and FOLLOWS the committed evidence | document + mechanical gate | one `## Verdict:` line per `## SCn` section, each section extracted by `indexOf("\n## SCn")` range; SC1 cannot be `PASS` with `SEQ-SUITESUM-OVER-SPAN-MAX > 1.15` or `COUNTS-IDENTICAL-ACROSS-RUNS: no`; SC2 cannot be `PASS` without ratio > 1.00 **on a valid baseline** plus 5/5 green and 0 new flakes; SC4's verdict must equal the git-computed proof; SC3 cannot be `N/A` when no reduction was measured | ✅ 47-03 Task 2 (wave 3) |
| SPEED-04 | Bookkeeping: the tick agrees with the traceability row, coverage recounts, ROADMAP/STATE consistent, SPEED-05 untouched | mechanical | `TICK == ROW` agreement (chain-safe, so an evidence-argued NO-tick passes as cleanly as a tick), `node -e` coverage recount against the real `- [x] **` count, an awk range over the whole SPEED-04 bullet for the `47-GATE-EVIDENCE.md` citation, `git show HEAD` diff-check that SPEED-05's line and row are byte-untouched, ROADMAP/STATE structural greps | ✅ 47-03 Task 3 (wave 3) |

*Justification for the document-shaped rows (SC4's git proof, the per-criterion verdicts, the bookkeeping
call):* none is expressible as a JUnit assertion — one is a property of the git history and the others are
prose. All three are nonetheless fully mechanised: every `SCOPE-*`/`SC4-*` number is recomputed by the
verify and compared to the transcript, every verdict is gated one-way against the committed
machine-readable evidence lines, and the requirement tick is gated on ratio > 1.00 with a valid baseline,
5/5 green, 0 new flakes, SC4 intact **and** SC1 + SC2 both recorded `PASS`. None is a manual-only
verification.

---

## Sampling Rate

- **After every task commit:** the task's own `<automated>` block, which in every case re-derives the
  numbers rather than reading them. Nine tasks across three plans, nine automated verifies, zero
  `MISSING` placeholders.
- **After 47-01 (wave 1):** both parsers executed against real artifacts; the 18-run and 10-run transcripts'
  medians, min/max, ratios and overlap claims recomputed arithmetically by `node -e`.
- **After 47-02 (wave 2):** one further real green three-module run executed by the verify itself from a
  cleared `test-results` directory (47-02 Task 2); the ceiling decomposition recomputed from its own
  inputs (47-02 Task 3).
- **After 47-03 (wave 3):** the whole scope proof recomputed from git, one further real green
  default-toolchain run executed by the verify, and the SPEED-04 tick re-gated against the committed
  evidence files and against `47-GATE-EVIDENCE.md`'s own SC1/SC2 verdicts.
- **Cross-plan sampling:** every number quoted from an earlier plan is compared byte-for-byte against the
  source file by the quoting plan's verify (`NATIVE-ISOLATED-SPEEDUP-RATIO`, `RUN-CLASSES`,
  `MEASUREMENT-JDK-HOME`, `SEQ-/PAR-TESTTASK-SECONDS-MEDIAN`), so a transcription error cannot survive a
  wave boundary.
- **Max feedback latency:** seconds to a couple of minutes per check. The longest single verify is 47-02
  Task 2's, which executes a real three-module test run (~2 s native) on top of the file assertions.

---

## Wave 0 Requirements

**None to resolve.** The instrument this phase needs is its own first deliverable: 47-01 Task 1 (wave 1)
builds the two init scripts and the two parsers and validates them against real output in the same task, and
every later task's verify runs against those committed files. No task's `<automated>` carries a `MISSING`
placeholder, and no verify references a test file that does not exist by the time it runs.

Framework install: none needed. JUnit 5, Gradle 9.6.1, `python3` and `node` are all present; the phase adds
no dependency and no test-framework configuration.

---

## Manual-Only Verifications

*None.* Every phase behavior has an automated check: real Gradle invocations, JUnit-XML attribute
assertions, `suite_sum/span` invariants computed from that run's own XML, arithmetic re-derivation of every
published median/ratio/saving, git-computed scope numbers, and greps over the committed evidence
transcripts. The two document artifacts (`47-GATE-EVIDENCE.md` and the bookkeeping edits) are gated
mechanically against the machine-readable lines in the evidence files they rest on, in both directions where
the claim is symmetric and one-way where forcing an outcome would be dishonest.

---

## Validation Sign-Off

- [x] **8a** — all 9 tasks across 47-01/02/03 have a real `<automated>` verify; zero `MISSING` placeholders, because 47-01 Task 1 builds the harness the later tasks run
- [x] **8b** — no watch-mode flags; every command is a one-shot `./gradlew` invocation, a `python3` parser run, a git computation or a `node -e` re-derivation. Latency is seconds to a couple of minutes per check
- [x] **8c** — sampling continuity: 3 / 3 / 3 tasks across the three plans, all nine automated — no window of three consecutive tasks without verification, and every wave boundary is additionally sampled by cross-file byte-comparison of the quoted numbers
- [x] **8d** — no Wave 0 references to resolve; the measurement harness is the phase's own first task and is validated against real output before anything consumes it
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
