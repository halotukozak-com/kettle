# Requirements: Kettle v1.6 — Docs & Test Speed

**Defined:** 2026-09-17
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.

## v1 Requirements

Two independent tracks, intended to run in parallel — neither touches the other's files.

### Documentation

- [x] **DOCS-01**: A reader can understand Kettle's module architecture and how the pieces fit together via
  `docs/ARCHITECTURE.md`, current through v1.5 — Validated: names all three generation paths and all 12
  real modules with zero omissions against `settings.gradle.kts`/`ls -d kettle-*/` (42-GATE-EVIDENCE.md,
  SC1).
- [x] **DOCS-02**: A reader can adopt Kettle in a Gradle/sbt/Mill/scala-cli project by following
  `docs/USAGE.md`, current through v1.5 — Validated: all four delivery layers documented with real,
  copy-pasteable, current coordinate snippets (42-GATE-EVIDENCE.md, SC2).
- [x] **DOCS-03**: A reader can see Kettle's current module inventory and each module's responsibility via
  `docs/MODULES.md`, current through v1.5 — Validated: all 12 real module directories listed with a
  one-sentence responsibility each, zero set-diff against the real directory listing
  (42-GATE-EVIDENCE.md, SC3).
- [x] **DOCS-04**: A reader can see, at a glance, every supported Kotlin construct and the one-sentence
  mechanism behind it, via a table in `docs/FEATURE_PARITY.md` — Validated: 57 grounded rows across six
  subsections, every citation resolving to a real evidence file or source path (43-GATE-EVIDENCE.md, SC1).
- [x] **DOCS-05**: A reader can see, at a glance, every unsupported/deferred/out-of-scope Kotlin construct
  and the one-sentence reason why, via a table in `docs/FEATURE_PARITY.md` — Validated: 38 grounded rows
  across two sub-buckets, every reason citing a real located source, zero bare requirement IDs
  (43-GATE-EVIDENCE.md, SC2).

### Test Suite Speed

- [x] **SPEED-01**: The milestone-end blanket gate runs as a single `check` command per Scala leg instead of
  8 module commands + root `check`, identical coverage — Validated: 0 tasks missing from root `check`'s
  268-task graph vs. the old 8-command union's 187 tasks, byte-identical graph on both Scala legs, and the
  real mechanism (`scripts/blanket-gate.sh`) invokes exactly one `check` per leg
  (44-GATE-EVIDENCE.md, SC1).
- [x] **SPEED-02**: Both Scala matrix legs of the blanket gate run concurrently in separate git worktrees
  instead of strictly sequentially, with per-leg evidence-dir/derived-jar paths isolated to avoid collision
  — Validated: real overlapping start/end timestamps measured across three real attempts, zero cross-leg
  collision, zero main-checkout mutation even under real test failures
  (44-GATE-EVIDENCE.md, SC2/SC3).
- [x] **SPEED-03**: The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake is fixed at its root cause
  (lazy-singleton reader scoped per test class, not per JVM)
  — Validated: 5 of 5 consecutive real green runs of the exact
  `:kettle-tasty-emitter:test :kettle-testkit:test` combination that reproduced it
  (`FLAKE-REPEAT-GREEN-RUNS: 5`, `FLAKE-REPEAT-TARGETNAME-FAILURES: 0`), plus
  `GATE-TARGETNAME-FAILURES: 0` across a full both-legs blanket gate — the first gate in this project's
  history in which that class is green on both legs with no re-run (45-GATE-EVIDENCE.md, SC1).
- [x] **SPEED-04**: JUnit5 parallel test execution is enabled for `kettle-model`/`kettle-mapper`/
  `kettle-metadata-frontend`, with `kettle-gradle-plugin` and `kettle-testkit`/`kettle-compiler-plugin`
  explicitly excluded per their own documented reasons
  — Validated (47-GATE-EVIDENCE.md, SC1 PASS / SC2 PASS / SC3 N/A / SC4 PASS): Phase 45's blocking
  `PARALLEL-SPEEDUP-RATIO: 0.95` was measured to be conditional on the architecture of the JVM the tests
  execute on, and the condition was controlled and A/B-proved. On a native aarch64 JDK 21 with Gradle
  project-level parallelism held off, `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` (N=9 per leg,
  `ZERO-SAMPLE-OVERLAP: yes`, both validity guards held: `SEQ-SUITESUM-OVER-SPAN-MAX: 0.993`,
  `PAR-SUITESUM-OVER-SPAN-MAX: 7.956`), against `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the
  auto-detected x86_64-under-Rosetta JDK — `ARCH-RATIO-FLIPS: yes`, same byte-identical configuration both
  legs. Flake bar re-verified at Phase 45's own N: `REPEAT-GREEN-RUNS: 5`, `REPEAT-NEW-FLAKES: 0`. The
  lever is the test JVM's `os.arch`/JDK selection (`JAVA_HOME`), so the repo carries zero diff —
  `SCOPE-NON-PLANNING-FILES-CHANGED: 0`, `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, `SC4-LINE-INTACT: yes`.
  Scoped honestly and not to be over-read: the absolute saving is 0.198 s per three-module run,
  `CEILING-FIXED-COST-FRACTION: 0.658` caps any scheduling lever at `CEILING-AMDAHL-MAX-RATIO: 1.356`,
  and under this repo's default `org.gradle.parallel=true` the win is absorbed by Gradle's own scheduler
  (`P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, `GRADLE-OVERLAP-START-SPREAD-MS: 52`). Measured on one
  development host; not measured on CI.
- [x] **SPEED-05**: Gradle `configuration-cache` is enabled and verified compatible with the project's
  custom purity-check tasks and `jvmArgumentProviders`/`systemProperty` blocks
  — Validated (48-GATE-EVIDENCE.md, SC1 PASS / SC2 PASS / SC3 PASS / SC4 PASS): the deeper incompatibility
  Phase 45 navigated around is fixed at its root — `kettleConsumerTool`, which resolved
  `dev.kettle:kettle-consumer` by Maven coordinate from `build/kettle-test-repo` at configuration-cache
  store time, is deleted from the build; the same coordinate is now resolved lazily at test-execution time
  via a GradleRunner-backed resolver. `GATE-CC-OPTIN-MODE: flag-only` is replaced by `persistent`:
  `org.gradle.configuration-cache=true` is back in `gradle.properties`, earned only after a zero-problem
  forced-execution run, and a fresh-checkout no-flag `./gradlew check` stores and then reuses
  (`OPTIN-NOFLAG-STORED: yes`). `GATE-CC-PROBLEMS-LTS: 1` / `GATE-CC-PROBLEMS-LATEST: 1` is replaced by `0` /
  `0`: a real forced-execution `check --configuration-cache --rerun-tasks` across the whole project on a
  fresh tree reported zero problems (`SC2-CC-PROBLEMS: 0`), and the exact both-legs
  `scripts/blanket-gate.sh --configuration-cache` invocation that failed on both legs under Phase 45 now
  reaches `GATE-OVERALL: PASS`. `CC-RUN2-REUSED-CACHE: no` is replaced by
  `CC-RUN2-REUSED-CACHE-LTS: yes` / `CC-RUN2-REUSED-CACHE-LATEST: yes`: a byte-identical second invocation
  inside the gate's own kept worktrees genuinely reused the stored entry on both legs. Fix (D)
  (`project(":kettle-consumer")`) was measured working and considered but rejected on 48-CONTEXT.md's own
  isolation constraint, not for failing.
- [x] **SPEED-06**: `dotc` `Context` reuse is spiked for `ScalaOracle`, scoped to a single
  `@TestInstance(PER_CLASS)` test class, gated by a canary test proving no cross-compile symbol-table
  leakage before being trusted
  — Validated (46-GATE-EVIDENCE.md, SC1 PASS / SC2 PASS / SC4 PASS, SC3 PARTIAL on its viability clause
  only): all three of this requirement's own clauses are satisfied by committed measurement. Spiked:
  a real `ContextBase`-reuse driver measured at `TIMING-LATEST-RATIO: 5.06` / `TIMING-LTS-RATIO: 5.79` on an
  order-balanced, warmed, single-JVM benchmark. Scoped: proved from git, `SCOPE-SCALAORACLE-DIFF-LINES: 0`
  (`ScalaOracle.kt` byte-unchanged), `SCOPE-MAIN-SRC-FILES-CHANGED: 0`, `SCOPE-TEST-SRC-FILES-CHANGED: 2`,
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`, all seven other `@TestInstance(PER_CLASS)` classes named and
  shown absent from the phase diff. Canary-gated before being trusted: two canaries, GREEN under isolation
  and RED under reuse on BOTH Scala legs with dotc's own `[E007] Found: (Int, String) / Required: Int` on
  record (`CANARY-REUSE-LATEST-RESULT: RED`, `CANARY-REUSE-LTS-RESULT: RED`, `LTS-MATCHES-LATEST: yes`) —
  so `TIMING-CANARY-GREEN-UNDER-REUSE: no` and the recorded verdict is `## Verdict: NO-GO`
  (`46-VERDICT.md`), with the mechanism NOT applied repo-wide and nothing adopted. The requirement asks for
  a canary-gated spike, not for reuse to work; the gate fired and the mechanism was refused.

## v2 Requirements

Deferred to a future milestone. Tracked but not in this roadmap.

### Engine Findings (from v1.5 Phase 41's own Wave-0 spike)

- **PATHOF-01**: `org.http4k.lens.Path$.of(...)`'s own construction throws `NoSuchMethodError` at real JVM
  execution — a companion-backing-family defect, no owning phase yet
- **JSONCOMPLETION-01**: `json(WsMessage$Companion)`'s any-candidate-forces-completion crash blocks
  `http4k-format-jackson`'s non-inline alternative — a new manifestation of the already-tracked
  `okio.ByteString` mechanism, no owning phase yet

### Suspend Functions

- **SUSPEND-01**: Kotlin `suspend` function support — user requested 2026-09-16, deliberately deferred to
  its own milestone/phase; see `project_kettle_suspend_functions_deferred` memory for context

### Example Wiring

- **QUERYFACADE-WIRE-01**: QUERYFACADE-01's own fix (constructed, proven via `lensProof`) wired into
  `examples/consumer-showcase`'s live request-dispatch path (`EventApi.handleList` still uses
  `Option(req.query(...))` instead of `statusLens.extract(req)`) — a deliberate Phase 41 scope choice,
  worth revisiting if a future phase touches this example again

## Out of Scope

| Feature | Reason |
|---------|--------|
| Fixing PATHOF-01/JSONCOMPLETION-01 themselves | Real engine fixes, not documentation or test-infra work — belongs in a future milestone, not v1.6 |
| Rewriting `.planning/FEATURE-PARITY.md` (the internal, per-construct planning tracker) | That file serves a different audience (phase/requirement tracking) than the user-facing `docs/FEATURE_PARITY.md` this milestone targets; out of scope unless it blocks grounding the docs work |
| Compiler-invocation-count reduction (item 7 of the test-speed research, batching assertions per compile call) | Diffuse, higher-risk, touches test design across dozens of files — its own future effort per the research's own recommendation, not a v1.6 quick win |

## Traceability

Which phases cover which requirements. Filled during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| DOCS-01 | Phase 42 | Validated |
| DOCS-02 | Phase 42 | Validated |
| DOCS-03 | Phase 42 | Validated |
| DOCS-04 | Phase 43 | Validated |
| DOCS-05 | Phase 43 | Validated |
| SPEED-01 | Phase 44 | Validated |
| SPEED-02 | Phase 44 | Validated |
| SPEED-03 | Phase 45 | Validated |
| SPEED-04 | Phase 47 | Validated |
| SPEED-05 | Phase 48 | Validated |
| SPEED-06 | Phase 46 | Validated |

**Coverage:**
- v1 requirements: 11 total
- Validated: 11/11 (DOCS-01, DOCS-02, DOCS-03, DOCS-04, DOCS-05, SPEED-01, SPEED-02, SPEED-03, SPEED-04,
  SPEED-05, SPEED-06)
- Pending: 0/11
- Mapped to phases: 11/11 ✓
- Unmapped: 0

---
*Requirements defined: 2026-09-17*
*Last updated 2026-09-23 after Phase 48 (Configuration-Cache Full-Gate Fix) closed — SPEED-05 ticked
Validated in `48-GATE-EVIDENCE.md` (SC1 `## Verdict: PASS`, SC2 `## Verdict: PASS`, SC3 `## Verdict: PASS`,
SC4 `## Verdict: PASS`). The gap Phase 45 left Pending — a deeper, structural configuration-cache
incompatibility in `:kettle-gradle-plugin:test` beyond the original 18-problem fix set — is closed at its
root: `kettleConsumerTool`, which resolved `dev.kettle:kettle-consumer` by Maven coordinate from
`build/kettle-test-repo` at configuration-cache STORE time, is deleted from the build entirely and the same
coordinate is resolved lazily at test-execution time instead (fix (C); fix (D),
`project(":kettle-consumer")`, was measured working and is on the record as considered-and-rejected on
48-CONTEXT.md's own isolation constraint, not as failing). `GATE-CC-OPTIN-MODE: flag-only` -> `persistent`
(`org.gradle.configuration-cache=true` in `gradle.properties`, surviving a real fresh-checkout no-flag
`./gradlew check`); `GATE-CC-PROBLEMS-LTS: 1` / `GATE-CC-PROBLEMS-LATEST: 1` -> `0` / `0` (a real
forced-execution whole-project `check --configuration-cache --rerun-tasks` on a fresh tree, and the exact
both-legs `scripts/blanket-gate.sh --configuration-cache` invocation Phase 45 failed now reaching
`GATE-OVERALL: PASS`); `CC-RUN2-REUSED-CACHE: no` -> `CC-RUN2-REUSED-CACHE-LTS: yes` /
`CC-RUN2-REUSED-CACHE-LATEST: yes` (a byte-identical second invocation inside the gate's own kept worktrees,
both legs). `[x]` count: 10 -> 11, exactly the one requirement this plan intentionally ticked — this closes
the v1.6 milestone's last Pending requirement, but this phase closes the PHASE only; declaring v1.6 shipped
is the milestone-close lifecycle's own call. All three planning files were hand-edited; no `gsd-tools`
state/roadmap/requirements-mutating subcommand was invoked. Previously updated 2026-09-22 after Phase 47
(JUnit5 Parallel Wall-Clock Gap Closure) closed — SPEED-04 ticked
Validated in `47-GATE-EVIDENCE.md` (SC1 `## Verdict: PASS`, SC2 `## Verdict: PASS`, SC3 `## Verdict: N/A`
— its "if no genuine reduction is achievable" precondition did not occur — SC4 `## Verdict: PASS`). The
gap that kept it Pending was its gating criterion SC2, not its own wording: Phase 45's
`PARALLEL-SPEEDUP-RATIO: 0.95` is now measured to be an artifact of an x86_64-under-Rosetta test JVM
COMBINED WITH Gradle's own project-level parallelism contending for the same cores
(`CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` reproduces it; `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native
aarch64 JDK with `--no-parallel` flips it, `ARCH-RATIO-FLIPS: yes` — but the JDK swap ALONE does not flip
it, `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`), with `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0` at
Phase 45's own flake bar. The phase changed no repo file at all
(`SCOPE-NON-PLANNING-FILES-CHANGED: 0`). The tick is scoped, and the scope travels with it in the
requirement's own note: 0.198 s absolute, `CEILING-FIXED-COST-FRACTION: 0.658`, and
`P45-COMPARABLE-SPEEDUP-RATIO: 0.964` under the repo's default `org.gradle.parallel=true`, where Gradle's
project-level parallelism and JUnit5's class-level parallelism contend for the same cores. `[x]` count:
9 -> 10, exactly the one requirement this plan intentionally ticked. SPEED-05 is untouched by this phase —
neither its requirement bullet nor its traceability row — and remains Phase 48's. All three planning files
were hand-edited; no `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked. Previously
updated: 2026-09-22 after the v1.6 milestone audit (`v1.6-MILESTONE-AUDIT.md`, status `tech_debt`)
— user chose to close the debt rather than accept it before completing the milestone. SPEED-04's and
SPEED-05's traceability rows re-pointed from Phase 45 to two new dedicated gap-closure phases (Phase 47:
JUnit5 Parallel Wall-Clock Gap Closure; Phase 48: Configuration-Cache Full-Gate Fix) added to
`ROADMAP.md`. Both requirements remain `[ ]`/Pending — no checkbox change, only the owning phase changed;
Coverage counts unchanged (9/11 Validated, 2/11 Pending) until those phases close.*
*Last updated 2026-09-22 after Phase 46 (dotc Context-Reuse Canary Spike — High-Risk, Canary-Gated)
closed — SPEED-06 ticked Validated in `46-GATE-EVIDENCE.md` (SC1 `## Verdict: PASS`, SC2 `## Verdict: PASS`,
SC3 `## Verdict: PARTIAL`, SC4 `## Verdict: PASS`), with the spike's own recorded verdict being
`## Verdict: NO-GO` (`46-VERDICT.md`). The requirement's own literal wording asks for a canary-gated spike,
correctly scoped, gated "before being trusted" — not for reuse to work; the canary fired RED under reuse on
both Scala legs, the mechanism was refused, `ScalaOracle.kt` is byte-unchanged and nothing is applied
repo-wide. SC3's PARTIAL is its viability clause ("with the canary green on both configurations"), which is
the gate working as designed, not a phase failure. `[x]` count: 8 -> 9, exactly the one requirement this
plan intentionally ticked. SPEED-04 and SPEED-05 stay Pending exactly as Phase 45 left them, untouched by
this phase. Previously updated 2026-09-22 after Phase 45 (Test Execution Speedups — Flake Fix, JUnit5 Parallel,
Configuration Cache) closed — SPEED-03 ticked Validated in `45-GATE-EVIDENCE.md` (SC1 `## Verdict: PASS`).
`[x]` count: 7 -> 8, exactly the one requirement this plan intentionally ticked. SPEED-04 stays Pending
(its gating SC2 is PARTIAL: `PARALLEL-SPEEDUP-RATIO: 0.95`, a slowdown, where SC2 requires a measured
reduction) and SPEED-05 stays Pending (its gating SC3 is PARTIAL and SC4 is FAIL; the configuration cache
was reverted to flag-only after this phase's own gate proved a repo-wide opt-in breaks `./gradlew check`
on every fresh checkout). SPEED-06 untouched, still Pending, still Phase 46's. Previously updated
2026-09-18 after Phase 43 (Feature Parity Tables, Grounded Audit) closed — DOCS-04/05 ticked
Validated in `43-GATE-EVIDENCE.md` (SC1/SC2/SC3 all `## Verdict: PASS`; SC4 also PASS, five caught
discrepancies plus four repaired stale citation paths). `[x]` count: 5 -> 7 (exactly the two requirements
this plan intentionally ticked; SPEED-03/04/05/06 untouched, still Pending). Previously updated 2026-09-17
after Phase 44 (Blanket Gate Consolidation & Worktree Parallelism) closed — SPEED-01/02 ticked Validated in
`44-GATE-EVIDENCE.md` (SC1/SC2/SC3 PASS; SC4 PARTIAL, not gating either tick per that plan's own explicit
bookkeeping instruction).*
