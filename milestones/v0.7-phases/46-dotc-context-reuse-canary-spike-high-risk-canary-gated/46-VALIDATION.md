---
phase: 46
slug: dotc-context-reuse-canary-spike-high-risk-canary-gated
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-09-22
---

# Phase 46 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

**Reconciled to the committed plans, not to the research draft.** `46-RESEARCH.md`'s
`## Validation Architecture` section sketched this contract before the plans existed and its names drifted
from what 46-01 actually builds. The three corrections, so nobody executes against the draft:

| Research draft | What the plans actually build |
|----------------|-------------------------------|
| `dev.kettle.testkit.ContextReuseCanaryTest` | `dev.kettle.testkit.spike.ContextReuseCanaryTest` — a new `spike` package |
| `-Dkettle.spike.contextReuse=true` | Gradle properties `-PkettleContextReuseMode=isolated\|reuse` and `-PkettleContextReuseBench=true`, forwarded by `kettle-testkit/build.gradle.kts` as `kettle.spike.contextReuse.mode` / `.bench` / `.out` |
| A separate `ContextReuseBenchmarkTest` class | The timing method lives in the SAME class, gated by `@EnabledIfSystemProperty(named = "kettle.spike.contextReuse.bench", matches = "true")` — SC2 says "that one test class", so a second class would violate the phase's own scope criterion |

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4 (`gradle/libs.versions.toml`), via `useJUnitPlatform()` in `kettle-testkit/build.gradle.kts` |
| **Config file** | None, and none is being added. `kettle-testkit` carries no `junit-platform.properties` and no parallel configuration after Phase 45 — which plan 46-01 depends on, because a shared `Contexts$ContextBase` asserts `thread == Thread.currentThread()`. All of this phase's JUnit configuration is three `systemProperty` lines in `tasks.test { }`. |
| **Quick run command** | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.spike.ContextReuseCanaryTest' --console=plain` |
| **Mode / benchmark switches** | `-PkettleContextReuseMode=reuse` (default `isolated`), `-PkettleContextReuseBench=true` (default `false`), `-PscalaTestVersion=3.3.8` (default: the latest leg) |
| **Full suite command** | `./gradlew :kettle-testkit:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test --rerun-tasks`, run once per Scala leg. NOT `scripts/blanket-gate.sh` — see the scope note below. |
| **Estimated runtime** | Canary class alone: tens of seconds (real dotc, ~5 s of class loading plus real compiles). Benchmark run: minutes (4 warm-up + 32 measured compiles). Three-module gate with `--rerun-tasks`: 2 m 38 s – 3 m 7 s per leg, per Phase 45's measured baseline. |

**The canary cannot be run outside Gradle.** `ScalaOracle.classpathEntries` hard-errors without
`kettle.scalaOracle.classpath` (`ScalaOracle.kt:32-35`), which `kettle-testkit/build.gradle.kts` supplies
through `jvmArgumentProviders`. Every command in this contract is a real `./gradlew` invocation for that
reason; there is no direct-`java` shortcut.

**Gate scope.** Phase 45 needed `scripts/blanket-gate.sh` (~54 min/leg) because it changed six
`build.gradle.kts` files plus `gradle.properties`. This phase's build change adds `systemProperty` lines to
the `:kettle-testkit:test` task ONLY — no other module's test task is reconfigured — and its two new files
sit in `kettle-testkit`'s own test source set, which no other module compiles against. The three-module gate
is belt-and-braces over the heaviest real consumers of `kettle-testkit`'s published test surface. (Several
other modules do consume `:kettle-testkit` — `:kettle-compiler-plugin`, `:kettle-gradle-plugin`,
`:kettle-consumer` — so the justification is reach, not consumer count.) Plan 46-03 escalates to the full
blanket gate if its own git-computed scope proof finds any file outside that boundary.

**No `--configuration-cache` anywhere in this phase** — `GATE-CC-OPTIN-MODE: flag-only` after Phase 45, and
the SC3 timing methodology explicitly requires plain Gradle invocations.

---

## Phase Requirements → Test Map

| Req / SC | Behavior | Test Type | Automated Command | File Exists? |
|----------|----------|-----------|-------------------|--------------|
| SPEED-06 / SC1 | Both `Context` strategies really compile, really route `-d` output, and really report dotc diagnostics (the smoke proof that makes every later assertion trustworthy) | integration (real dotc via reflection) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.spike.ContextReuseCanaryTest'` + XML assertions on `testcase name=` / `failures` / `errors` / `skipped` | ✅ created by 46-01 Task 1 (wave 1) |
| SPEED-06 / SC1 | Canary 1: a later compile in an unrelated package must NOT resolve `c1lib.Leaked`, whose defining compile's output is not on `-classpath` | integration | same command; verify greps `c1lib`/`c1useA`/`c1useB` + `Not found` in the test source and asserts 2 green testcases | ✅ created by 46-01 Task 2 (wave 1) |
| SPEED-06 / SC1 | Canary 2: a consumer must typecheck against the two-arg `c2kf.Sample` artifact on `extraClasspath`, not a stale one-arg source symbol | integration | same command; verify asserts 3 green testcases and the `c2*` fixture shapes | ✅ created by 46-01 Task 3 (wave 1) |
| SPEED-06 / SC1 | The red/green pair is RUN and recorded: isolated × reuse × latest × LTS | integration + evidence transcript | four real `./gradlew ... [-PkettleContextReuseMode=reuse] [-PscalaTestVersion=3.3.8]` runs, then a verification re-run that recomputes `CANARY-REUSE-LATEST-RESULT` from the XML (`failures="0"` AND `errors="0"`) and compares it to the committed evidence | ✅ produced by 46-02 Task 1 (wave 2) |
| SPEED-06 / SC2 | Exactly one test class changed; `ScalaOracle.kt` byte-unchanged; zero production files changed | mechanical git diff (evidence, not an assertion) | `git diff --name-only 82b72a2b..HEAD -- 'kettle-*/src/main'` (empty), `git diff 82b72a2b..HEAD -- .../ScalaOracle.kt \| wc -l` (0), `grep -rl ContextReuseOracle kettle-testkit/src` (2) — the verify recomputes every `SCOPE-*` number and compares it to the transcript's claim | ✅ 46-01 checks it per task; 46-03 Task 1 renders it (wave 3) |
| SPEED-06 / SC3 | Order-balanced, warmed, single-JVM, unique-package-per-compile wall-clock comparison on both legs | integration (assertion-free timing method; records numbers) | `./gradlew :kettle-testkit:test --tests '...spike.ContextReuseCanaryTest' -PkettleContextReuseBench=true [-PscalaTestVersion=3.3.8]`; verify regenerates the report and checks 4 `window=` lines, 4 `series window=` lines and all five `BENCH-*` keys | ✅ created + run by 46-02 Task 2 (wave 2) |
| SPEED-06 / SC3 | The benchmark is genuinely OFF by default (the committed suite pays nothing) | integration | delete `build/reports/context-reuse/bench-<ver>.txt`, run with no flag, assert `test ! -f` on it AND `skipped="1"` in the XML | ✅ 46-02 Task 2's verify (wave 2) |
| SPEED-06 / SC3 | The "canary green on both configurations" clause is carried into the verdict | mechanical cross-file check | `TIMING-CANARY-GREEN-UNDER-REUSE` is recomputed from `46-02-canary-modes.txt`'s two reuse-arm results and compared to what `46-02-timing.txt` claims | ✅ 46-02 Task 2's verify (wave 2) |
| SPEED-06 / SC2+SC4 | The phase's own gate is green on both Scala legs over every module the one changed build file can reach | integration (real Gradle, both legs) | `./gradlew :kettle-testkit:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test --rerun-tasks` and the same with `-PscalaTestVersion=3.3.8`, counts read from JUnit XML not console grep | ✅ 46-03 Task 1 (wave 3) |
| SPEED-06 / SC4 | A written GO / NO-GO / GO-with-caveats verdict exists, explicitly not repo-wide, and FOLLOWS the evidence | document + mechanical gate | exactly one `## Verdict: (GO\|NO-GO\|GO-with-caveats)` line; `NOT applied repo-wide` present; `GO` impossible unless `TIMING-CANARY-GREEN-UNDER-REUSE: yes`; SC1 not `PASS` when the reuse arm was `GREEN`; SC3 not a bare `PASS` when the timing gate is `no` | ✅ 46-03 Task 2 (wave 3) |
| SPEED-06 | Bookkeeping: the tick decision agrees with the traceability row, coverage counts recompute, ROADMAP/STATE consistent | mechanical | `TICK == ROW` agreement check (chain-safe, so a no-tick passes), `node -e` coverage recount, ROADMAP/STATE structural greps | ✅ 46-03 Task 3 (wave 3) |

*Justification for the two document-shaped rows (SC2's diff, SC4's verdict):* neither is expressible as a
JUnit assertion — one is a property of the git history, the other is prose. Both are nonetheless fully
mechanised here: the SC2 numbers are recomputed by the verify and compared against the transcript, and the
SC4 verdict is gated one-way against the committed machine-readable evidence lines. Neither is a
manual-only verification.

---

## Sampling Rate

- **After every task commit:** `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.spike.ContextReuseCanaryTest' --console=plain` — every one of the eight tasks across the three plans carries exactly this (or a superset) in its `<automated>` verify.
- **After wave 1 (46-01):** the same command with a fresh JUnit XML, asserting the exact testcase count the wave should have reached (1 → 2 → 3 as the three tasks land) plus `failures="0" errors="0" skipped="0"`.
- **After wave 2 (46-02):** the four mode × leg runs, plus the benchmark on both legs, plus the no-flag gate-off proof.
- **After wave 3 (46-03):** the three-module gate on both Scala legs, `--rerun-tasks`, no `--configuration-cache`.
- **Max feedback latency:** tens of seconds for the per-task canary-class check; minutes for the benchmark and the both-legs gate. That latency is inherent — every check drives a real `dotc` through a real Gradle invocation, and a faster proxy would not be proving what SC1 and SC3 ask about.

---

## Wave 0 Requirements

**None to resolve.** The mechanism under test IS this phase's own deliverable — nothing pre-exists for a
Wave 0 task to reference, and no task's `<automated>` carries a `MISSING` placeholder. Plan 46-01 (wave 1) is
the phase's own Wave 0 equivalent: it creates `ContextReuseOracle.kt` and `ContextReuseCanaryTest.kt` and
wires the three `systemProperty` lines, and every later plan's verify runs against those real files.

Framework install: none needed — JUnit 5, the oracle classpath and both Scala legs are already wired for
`kettle-testkit`.

---

## Manual-Only Verifications

*None.* Every phase behavior has an automated check: real Gradle invocations, JUnit-XML attribute
assertions, git-computed scope numbers, and greps over the committed evidence transcripts. The two
document artifacts (`46-VERDICT.md`, `46-GATE-EVIDENCE.md`) are gated mechanically against the
machine-readable lines in the evidence files they rest on.

---

## Validation Sign-Off

- [x] **8a** — every task across 46-01/02/03 has a real `<automated>` verify; zero `MISSING` placeholders, because wave 1 builds the tests the later waves run
- [x] **8b** — no watch-mode flags; every command is a one-shot `./gradlew` invocation. Latency is tens of seconds to minutes per check, inherent to driving real `dotc` through real Gradle
- [x] **8c** — sampling continuity: 3 / 2 / 3 tasks across the three plans, all eight automated — no window of three consecutive tasks without verification
- [x] **8d** — no Wave 0 references to resolve; the mechanism is the phase's own deliverable and nothing pre-exists to reference
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
