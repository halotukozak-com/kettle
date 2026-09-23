---
phase: 48
slug: configuration-cache-full-gate-fix-speed-05
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-22
---

# Phase 48 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

**Reconciled to the committed plans, not to the research draft.** `48-RESEARCH.md`'s
`## Validation Architecture` section sketched this contract before the plans existed, and five of its
statements drifted from what 48-01/48-02/48-03/48-04 actually do. The corrections, so nobody executes
against the draft:

| Research draft | What the committed plans actually do |
|----------------|--------------------------------------|
| SC1's store-time harness is module-scoped: `git archive HEAD \| tar -x -C /tmp/p && (cd /tmp/p && ./gradlew :kettle-gradle-plugin:test --configuration-cache --dry-run)` | The harness is **whole-project**: `./gradlew check --configuration-cache --dry-run` on the pristine copy (48-01 Task 2). Module scoping would have proved the one task serializes while leaving SC2's "across the full project (not just `:kettle-gradle-plugin`)" clause untouched. The plan also adds two legs the draft has no row for: a second consecutive run proving **reuse**, and a third proving reuse **survives a real snapshot publish** that rewrites the fingerprinted `maven-metadata.xml` — the half Phase 45's deferred item 2 called impossible. |
| Wave 0 gap: "a test asserting the replacement resolver returns `kettle-consumer` + `asm` + `kotlin-metadata` — only required if fix (C) is chosen" | Fix (C) **is** chosen, and this is **not** a Wave 0 gap. It is 48-01 Task 1, the phase's first task, carrying `tdd="true"` and a `<behavior>` block that requires the test written and seen RED before `ConsumerToolClasspathResolver` exists. Four assertions, not one: >= 10 entries all existing on disk (excludes the measured `artifactView { lenient(true) }` silent-empty trap), exactly one `kettle-consumer-*.jar`, both FC-1.2 jars (`asm-*`, `kotlin-metadata-jvm-*`), and a bad coordinate throwing rather than returning empty. No task in any later wave references a test file that does not exist by the time it runs. |
| `SbtToolClasspathIsolationProbeTest` is SC1 coverage, run as `--tests '*SbtToolClasspathIsolationProbeTest*'` | Never run in isolation by any plan; it is covered by the full `check` in 48-02 and 48-03. It would not have been the coverage the draft claims in any case: `usedFallback=false` in every committed evidence file, so the fallback branch that calls the resolver has **never fired**. The new `ConsumerToolClasspathResolverTest` is the first and only real exercise of that path. |
| SC2's full-suite command runs in this checkout (`~40 min`) | Run in a throwaway `git worktree add --detach .gate-worktrees/sc2 HEAD`, for two load-bearing reasons the draft omits: (1) `build/kettle-test-repo` here is already populated, the warm-tree trap that earned plan 45-03 a PASS plan 45-04 had to revoke; (2) `tasks.test` wires `kettle.{spike,delivery,mill,scalaCli}Evidence.dir` to `rootProject.layout.projectDirectory`, so a real `:kettle-gradle-plugin:test` **rewrites** `.planning/phases/{26,27,28,29}-*/evidence/*`. |
| Sampling: "per task commit, the 3-second pristine-copy `--dry-run` store check" | That check is not a side sampler — it **is** 48-01 Task 2's deliverable, and its verify builds its own independent `git archive HEAD` copy and reproduces both `Configuration cache entry stored.` and `Reusing configuration cache.` rather than trusting the transcript. Per-task sampling is each task's own `<automated>` block, all eight of which re-derive their numbers. |

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 / `junit-platform-launcher` 1.14.4 (`gradle/libs.versions.toml:40`), driven by Gradle 9.6.1 `Test` tasks. `gradleTestKit()` is already a `testImplementation` dependency (`kettle-gradle-plugin/build.gradle.kts:164`) — the phase adds no dependency and no test-framework configuration. |
| **Config file** | `kettle-gradle-plugin/build.gradle.kts` `tasks.test { useJUnitPlatform() … }` (lines 213-341). 48-01 deletes six sites from this file; `dependsOn(kettleTestRepoPublishTasks)` and the four surviving `jvmArgumentProviders` entries are asserted byte-intact by that task's own verify. |
| **New test** | `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ConsumerToolClasspathResolverTest.kt` (48-01 Task 1, TDD, RED first). Quick run: `./gradlew :kettle-gradle-plugin:test --tests '*ConsumerToolClasspathResolverTest*' --rerun-tasks --console=plain`. Counts read from `build/test-results/test/TEST-dev.kettle.gradle.spike.ConsumerToolClasspathResolverTest.xml`, never from the log, with `skipped` gated at 0 — a skipped test proves nothing. |
| **CC store harness (cheapest signal)** | `P=…; rm -rf "$P"; git archive HEAD \| tar -x -C "$P"; (cd "$P" && ./gradlew check --configuration-cache --dry-run)`. ~3 s, a complete harness for **store-time** incompatibility and nothing else. `--dry-run` is sufficient there because the entry is written at the END of the configuration phase; forced *execution* is SC2's separate job. |
| **Full suite command** | `./gradlew check --configuration-cache --rerun-tasks --console=plain`, in a fresh worktree. `--rerun-tasks` is mandatory: `org.gradle.caching=true` is on repo-wide and without it Gradle serves tasks `FROM-CACHE` in seconds and the transcript proves nothing (this already bit plan 46-02 and 48's own research session). |
| **Gate command** | `KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --configuration-cache" KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 scripts/blanket-gate.sh`, both Scala legs, with `.gate-worktrees/logs/{lts,latest}.log` and `summary.txt` as the primary artifacts. |
| **Estimated runtime** | 48-01: seconds to a few minutes. 48-02 Task 1: >= 40 min (Phase 45's own forced-execution run took 40m 32s). 48-03 Task 1: ~55 min both legs; Task 2: the same again, run concurrently. The phase's wall clock is dominated by three full `check` runs, not by the fix. |

**Implausibility floors are part of the contract, not decoration.** A forced-execution whole-project run
that finishes in minutes did not force anything, so `SC2-WALL-CLOCK-SECONDS >= 600`,
`GATE-WALL-CLOCK-SECONDS >= 1800` and `CC-RUN2-WALL-CLOCK-SECONDS >= 1800` are enforced by the verifies
themselves. Each is paired with a structural check (`executed == actionable >= 100`, `tests >= 1000`,
`--dry-run` absent from the log) so no single number carries the claim alone.

**Every count extraction is chain-safe.** The success path for `grep -c 'Configuration cache entry
discarded'` and `grep -cE 'problems? (was\|were) found storing the configuration cache'` is ZERO MATCHES; a
bare `grep -c` inside a `&&` chain would abort the very run that proves success. Every such site in all four
plans carries `|| true` and an explicit `test "$N" = "0"`.

**Every git-derived guard is attribution-filtered.** Phase 47 executed concurrently with this phase's
planning and landed legitimate commits (`6d8009ef`, `db9daf68`) touching `.planning/REQUIREMENTS.md`,
`ROADMAP.md` and `STATE.md` inside Phase 48's own sha range. All seven bookkeeping guards, both scope guards
and the `## Scope` computation therefore filter to this phase's own commits by message
(`git log -E --grep='\((48|48-0[0-9])\)' --name-only --format= "$BK..HEAD" -- …`), and 48-04 Task 1's
"REQUIREMENTS untouched" check is content-anchored (SPEED-05 must still read `- [ ]`) rather than
diff-anchored. An unfiltered range form fails deterministically against this repo right now.

**`git grep`, never `grep -r`.** Nested agent worktrees under `.claude/worktrees/*/` are second full copies
of this repo; a recursive grep walks them and can mask a leftover or invent a scope file.

---

## Phase Requirements → Test Map

| Req / SC | Behavior | Test Type | Automated Command | File Exists? |
|----------|----------|-----------|-------------------|--------------|
| SPEED-05 / SC1 | The construct whose store-time resolution is the root cause is GONE from the build, not re-wrapped, and `dependsOn(kettleTestRepoPublishTasks)` plus the four unrelated `jvmArgumentProviders` survive | mechanical, recomputed | `grep -c` for `kettleConsumerTool` / `consumerTool.classpath` / `^repositories {` in `kettle-gradle-plugin/build.gradle.kts` (all 0, each cross-checked against the transcript's own `BUILDFILE-*` line), `dependsOn(kettleTestRepoPublishTasks)` == 1, `jvmArgumentProviders.add` == 4, and `git grep -l` for `CONSUMER_TOOL_CLASSPATH_PROPERTY` / `consumerToolClasspath(` == 0 tracked files | ✅ 48-01 Task 1 (wave 1) |
| SPEED-05 / SC1 | The replacement really resolves the same coordinate from the same published POM, and the closure is real — not the 9-jar directory glob | unit/integration (**new**, TDD RED-first) | `./gradlew :kettle-gradle-plugin:test --tests '*ConsumerToolClasspathResolverTest*' --rerun-tasks` re-executed by the verify from a cleared `test-results` dir; XML gated at `tests >= 4`, `failures/errors/skipped == 0`; `## Resolved tool classpath` must list >= 12 real `.jar` lines; `RESOLVER-HAS-{KETTLE-CONSUMER,ASM,KOTLIN-METADATA}` all `yes`; `lenient` must appear 0 times in the resolver source | ✅ created by 48-01 Task 1 (wave 1) |
| SPEED-05 / SC1 | A PRISTINE tree with an empty `build/` stores a whole-project entry, reuses it, and still reuses it after a real publish rewrites `maven-metadata.xml` | build-config smoke on a throwaway tree | the verify builds its **own** `git archive HEAD` copy, asserts `find build -name '*.jar'` == 0, then independently reproduces `Configuration cache entry stored.` and `Reusing configuration cache.` with zero `no cached configuration is available`; publish leg run under `--rerun-tasks` so the build cache cannot have served it | ✅ 48-01 Task 2 (wave 1) |
| SPEED-05 / SC2 | Zero CC problems under **forced execution**, **whole project**, on a **fresh tree** — the combination `48-RESEARCH.md` Open Question 2 flags as never performed | full suite (real Gradle) | the verify re-greps `.gate-worktrees/logs/48-02-sc2.log` for `BUILD SUCCESSFUL` + `Configuration cache entry stored.`, recomputes problems/discarded chain-safely (both 0), parses Gradle's own actionable-tasks line for `executed == total >= 100` with no `from cache`, asserts `--dry-run` appears 0 times, asserts `notCompatibleWithConfigurationCache` in 0 `*.gradle.kts` and 0 log lines, and gates `SC2-TESTS >= 1000` from the worktree's JUnit XML | ✅ existing `check` graph + `scripts`; 48-02 Task 1 (wave 2) |
| SPEED-05 / SC3 | `org.gradle.configuration-cache=true` is **persisted**, and a no-flag `./gradlew check` on a fresh checkout stores and then reuses instead of dying in 3 s | real Gradle on a second fresh worktree | each no-flag log is **seeded with its own real command line** before the run; the verify asserts `head -1` of both logs is byte-identical to `+ ./gradlew check --dry-run --console=plain`, that `--configuration-cache` appears 0 times in either, yet `Configuration cache entry stored.` appears in the first and `Reusing configuration cache.` in the second. Gradle never echoes its own command line, so the seeded line is what makes "no flag was passed" checkable rather than vacuous. Plus: `kettleScala{Lts,Latest}Version` / `kettleKotlinVersion` byte-compared against `git show d6ae7b49:gradle.properties` — `scripts/blanket-gate.sh` greps two of them at runtime (LTS_VERSION / LATEST_VERSION) | ✅ `gradle.properties`; 48-02 Task 2 (wave 2) |
| SPEED-05 / SC3 | The exact invocation that failed on BOTH legs in Phase 45 now reaches `OVERALL: PASS`, with the opt-in persistent rather than flag-only | gate (real, both legs) | `grep -qx 'OVERALL: PASS' .gate-worktrees/logs/summary.txt`; then **per leg, from the leg's own log**: entry stored >= 1, discarded == 0, storing-problems == 0, `is incompatible with the configuration cache` == 0, `BUILD SUCCESSFUL`, `executed == total >= 100`; per leg from the kept worktree's XML: >= 100 classes, >= 1000 tests, 0 failures, 0 errors. `GATE-ARGS` must be byte-identical to the summary's own `args=` line | ✅ `scripts/blanket-gate.sh`; 48-03 Task 1 (wave 3) |
| SPEED-05 / SC4 | A second consecutive invocation genuinely REUSES the entry — not a rejected-and-rebuilt one | gate follow-up, in the **kept** worktrees | both run-2 logs must contain `Reusing configuration cache.` AND zero `no cached configuration is available` (SC4's own parenthetical), zero discarded, zero storing problems, `BUILD SUCCESSFUL`, `executed == total >= 100`. Invocation parity is verified from the transcript: same `--max-workers` value the gate's summary reported, same `-PscalaTestVersion` per leg read out of `gradle.properties`, same `--rerun-tasks --configuration-cache` pair, each leg's own `gradle-home-*` | ✅ 48-03 Task 2 (wave 3) |
| SPEED-05 / SC1-SC4 | A written verdict per criterion exists and FOLLOWS the committed evidence in both directions | document + mechanical gate | the verify splits `48-GATE-EVIDENCE.md` on its four `## SCn` headings (order enforced), requires one `## Verdict:` per section, and **recomputes from the six transcripts' own machine-readable lines whether each PASS is permitted** — SC1 cannot be PASS with a non-zero `BUILDFILE-KETTLECONSUMERTOOL-OCCURRENCES` or any `RESOLVER-HAS-*: no`; SC2 not with non-zero `SC2-CC-PROBLEMS`/`SC2-EXIT`; SC3 not without `GATE-OVERALL: PASS` + `GATE-CC-OPTIN-MODE: persistent`; SC4 not with any `CC-RUN2-REUSED-CACHE-*: no`. Four distinguishing ROADMAP fragments must survive verbatim | ✅ 48-04 Task 1 (wave 4) |
| SPEED-05 | Bookkeeping: the tick follows the call, the call follows the verdicts, and withholding stays available | mechanical | `SPEED-05-CALL: tick` is rejected unless all four verdicts are `PASS`; `leave-pending` with all four PASS is accepted only when a `## Withheld because` section states why, so an evidence-argued NO-tick passes as cleanly as a tick. Then: requirement count still 11, SPEED-05's checkbox matches the call, a tick removes the `Pending:` note and cites `48-GATE-EVIDENCE.md`, ROADMAP shows `4/4 \| Complete` with no `0/TBD` survivor and all four Goal/SC fragments intact, STATE.md's frontmatter still parses with all four keys | ✅ 48-04 Task 2 (wave 4) |

*Justification for the document-shaped rows (the per-criterion verdicts, the bookkeeping call):* neither is
expressible as a JUnit assertion — one is prose about measurements, the other is a decision. Both are
nonetheless fully mechanised: every verdict is gated one-way against the committed machine-readable lines it
rests on, every `## Verdict:` line in all six evidence transcripts is cross-checked by `node -e` against
that transcript's own numbers (a verdict contradicting its own block is a hard failure), and the tick is
gated on all four verdicts. Neither is a manual-only verification.

---

## Sampling Rate

- **After every task commit:** the task's own `<automated>` block. Eight tasks across four plans, eight
  automated verifies, zero `MISSING` placeholders. Every one re-derives its numbers rather than reading
  them — 48-01 Task 1 re-runs the resolver test from a cleared `test-results` directory, 48-01 Task 2
  rebuilds its own pristine tree and reproduces store + reuse, 48-02/48-03 re-grep the real logs on disk.
- **Cheapest continuous signal:** the ~3-second pristine-copy `--dry-run` store check. It is the exact
  regression this phase exists to fix, so it is worth re-running by hand after any build-file edit, not only
  where a verify demands it.
- **After 48-01 (wave 1):** the build-side deletion recomputed by `grep`/`git grep` (not read from the
  transcript), the resolver test re-executed, and a fresh pristine tree independently reproducing store +
  reuse.
- **After 48-02 (wave 2):** `SC2-CC-PROBLEMS: 0` is re-read out of 48-02 Task 1's transcript **by Task 2's
  own verify** and must equal the value Task 2 recorded — the gate on persisting the opt-in is cross-file,
  not self-asserted. A non-zero value there is a hard stop with `OPTIN-PERSISTED: no` and
  `## Verdict: BLOCKED`, which is a legitimate phase outcome.
- **After 48-03 (wave 3):** both gate legs' logs and both run-2 logs re-grepped chain-safely; both kept
  worktrees' JUnit XML recounted; `GATE-MAX-WORKERS` carried from the gate's own `args=` line into Task 2's
  invocation-parity assertion.
- **After 48-04 (wave 4):** every SCn PASS re-permitted from the six transcripts, the phase's non-planning
  scope recomputed from git (attribution-filtered), and the SPEED-05 tick re-gated against the call.
- **Cross-plan sampling:** every number a later plan quotes from an earlier one is compared against the
  source file by the quoting plan's verify (`SC2-CC-PROBLEMS`, `GATE-MAX-WORKERS`, `GATE-ARGS`, the six
  evidence files' machine-readable blocks in 48-04), so a transcription error cannot survive a wave
  boundary.
- **Max feedback latency:** seconds for 48-01 and 48-04; 40-55 minutes for the three full `check` runs in
  48-02 and 48-03, which is irreducible — they ARE the criteria.

---

## Wave 0 Requirements

**None to resolve.** The research draft listed one Wave 0 gap — a test asserting the replacement resolver
returns `kettle-consumer` + `asm` + `kotlin-metadata`. In the committed plans that is 48-01 **Task 1**, the
phase's first task, in wave 1, written TDD RED-first: the test is created and seen failing (unresolved
reference counts as RED and its real output is recorded) before `ConsumerToolClasspathResolver` exists. No
verify in any wave references a test file that does not exist by the time it runs, and no `<automated>`
block carries a `MISSING` placeholder.

Framework install: none needed. JUnit 5, `gradleTestKit()`, Gradle 9.6.1, `node` and the blanket-gate script
are all already present; the phase adds no dependency.

---

## Manual-Only Verifications

*None.* Every behavior in this phase has an automated check: real Gradle invocations on pristine trees and
fresh worktrees, JUnit-XML attribute assertions, chain-safe recomputation of every configuration-cache
problem/discard/reuse count directly from the logs on disk, `grep`/`git grep` recomputation of every
build-file occurrence count, git-computed scope, and `node -e` re-derivation of every transcript's own
verdict from its own machine-readable block. The two document artifacts (`48-GATE-EVIDENCE.md` and the
bookkeeping edits) are gated mechanically against the evidence files they rest on — one-way where forcing an
outcome would be dishonest, with an explicit `## Withheld because` escape hatch so declining to tick on
all-PASS evidence remains a recordable call rather than an error.

---

## Validation Sign-Off

- [x] **8a** — all 8 tasks across 48-01/02/03/04 have a real `<automated>` verify; zero `MISSING` placeholders, because the phase's only new test is its own first task
- [x] **8b** — no watch-mode flags; every command is a one-shot `./gradlew` invocation, a `scripts/blanket-gate.sh` run, a `grep`/`git grep` recomputation or a `node -e` re-derivation. Latency is seconds except for the three full `check` runs, which are the criteria themselves
- [x] **8c** — sampling continuity: 2 / 2 / 2 / 2 tasks across the four plans, all eight automated — no window of three consecutive tasks without verification, and every wave boundary is additionally sampled by cross-file comparison of the quoted numbers (48-02 T2 reads 48-02 T1's `SC2-CC-PROBLEMS`; 48-03 T2 reads 48-03 T1's `GATE-MAX-WORKERS`; 48-04 reads all six transcripts)
- [x] **8d** — no Wave 0 references to resolve; the research's single named gap is 48-01 Task 1 itself, TDD RED-first in wave 1, validated against real output before anything consumes it
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
