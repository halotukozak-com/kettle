# Phase 44: Blanket Gate Consolidation & Worktree Parallelism - Context

**Gathered:** 2026-09-17
**Status:** Ready for planning

<domain>
## Phase Boundary

Make the milestone-end blanket gate faster without losing coverage: a single root `./gradlew check`
invocation per Scala leg (replacing 8 module commands + root `check`, strictly sequential today), both legs
running concurrently in separate git worktrees with isolated evidence-dir/derived-jar cache paths, and a
real measured wall-clock before/after comparison. This phase touches `build.gradle.kts`/`gradle.properties`/
a new orchestration script only — it does not touch test source (that's Phase 45's job) or attempt the
`dotc` Context-reuse spike (Phase 46, separately canary-gated).

</domain>

<decisions>
## Implementation Decisions

### Orchestration / automation level
- Build a real, committed wrapper script: `scripts/blanket-gate.sh`. Today this gate is a fully manual
  ritual — a human or executor agent runs 8 literal `./gradlew` commands per leg copy-pasted from a
  PLAN.md, with no script anywhere in the repo. This phase changes that.
- The script is run by hand (invoked directly by whoever is closing a milestone) — not wired into any
  Gradle task (`./gradlew blanketGate` was considered and rejected) and not wired into CI.

### Worktree lifecycle
- Ephemeral, script-managed: `scripts/blanket-gate.sh` creates both worktrees fresh at the start of each
  run (`git worktree add` against current HEAD), runs both legs, and removes them at the end — no
  persistent worktree setup step, no drift/reset logic to maintain. Matches the milestone-end-only cadence;
  teardown cost doesn't matter at this frequency.
- Worktree directories live under a gitignored subdirectory at the repo root: `.gate-worktrees/lts` and
  `.gate-worktrees/latest` (named for the Scala leg each runs, not numbered). Add `.gate-worktrees/` to
  `.gitignore`.

### Evidence-regeneration handling
- No special revert logic needed. Because each leg's worktree is a separate, ephemeral git checkout, the
  known recurring hazard (any `:kettle-testkit:test` run overwrites 11+ historical
  `.planning/phases/*/evidence/*.txt` files with fresh output — first logged Phase 37-03, recurring every
  phase since) is structurally sidestepped: those overwrites happen only inside the disposable worktree
  copy and never reach the main checkout. The script does NOT need to `git checkout --` anything in the
  main repo before or after a run.
- This is a genuinely new resolution to a previously-manual recurring pain point — call it out explicitly
  in this phase's own evidence/summary, since it removes a class of cleanup discipline every prior
  blanket-gate-touching phase has had to perform by hand.

### Per-leg failure / concurrency handling
- Both legs launch concurrently unconditionally (per SC2). If one leg fails while the other is still
  running, the still-running leg is cancelled early (not left to run to completion) — optimizes for fast
  feedback over a complete two-leg picture on a failing run. This deliberately diverges from CI's own
  `fail-fast: false` matrix behavior; that divergence is intentional for this local, faster-turnaround tool
  and should be noted as such, not treated as an inconsistency to fix.
- Worktree preservation on exit:
  - A leg that ran to completion and genuinely failed on its own: its worktree is KEPT (not removed) so its
    actual failure state/logs can be inspected; the script prints its path.
  - A leg that was cancelled early because the OTHER leg failed first: its worktree is REMOVED — it was
    cancelled, not failed, so there's nothing failure-specific in it worth preserving.
  - Both legs green: both worktrees removed.
- Final script summary: a two-line per-leg PASS/FAIL summary (leg name, verdict, wall-clock duration, and —
  if kept — the preserved worktree path), and the script exits non-zero if either leg failed. This is the
  artifact SC4's "real measured wall-clock time... quoted before and after" should be grounded in.

### Claude's Discretion
- Exact shell/orchestration mechanism for launching two concurrent subprocesses and cancelling one on the
  other's failure (background jobs + wait + kill, GNU parallel, etc.) — whatever is simplest and portable to
  the project's existing bash-script conventions (none exist yet to match against; use plain POSIX-ish bash).
- Exact `GRADLE_USER_HOME` isolation mechanism per worktree (separate directory per leg, to avoid daemon/
  cache contention between the two concurrent invocations) — confirmed necessary by prior research, exact
  wiring left to planning/implementation.
- Exact wording/format of the printed per-leg summary lines and the SC4 evidence file.
- Whether root `check`'s task-list coverage needs a one-time before/after diff artifact, or can be verified
  inline during planning/execution — SC1 requires the diff exist and be confirmed, not a specific format.

</decisions>

<specifics>
## Specific Ideas

No specific visual/output-format references beyond what's captured above — this is a build-tooling/
automation phase, not a user-facing feature.

</specifics>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements and scope
- `.planning/REQUIREMENTS.md` §Test Suite Speed — SPEED-01/02 exact wording, traceability table
- `.planning/ROADMAP.md` §"Phase 44: Blanket Gate Consolidation & Worktree Parallelism" — Goal, Success
  Criteria (4 SCs), Depends-on (none — parallel to the Documentation track)
- `.planning/PROJECT.md` — current project state and evolution narrative through v1.5

### Research grounding (read before planning — this phase's whole rationale is already investigated)
- Memory `project_kettle_test_speed_research_findings` (also readable via prior session context) —
  concrete findings: the 16-invocation structure is confirmably redundant (commands 1-7 are a strict subset
  of command 8's own dependency graph), CI already proves both single-invocation `./gradlew build
  --continue` and parallel-legs shapes are safe, `--rerun-tasks` is a self-imposed blanket-gate-only
  convention with no underlying caching bug, and the real bottleneck is genuine CPU-bound compiler work
  (`ScalaOracle.compile()`, kctfork), not JVM/daemon startup. Prioritized recommendations #1 and #2 in that
  memory are exactly this phase's SPEED-01/SPEED-02 scope.
- `.planning/milestones/v1.5-phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-05-blanket-gate-scala-default.txt`
  and its `...-scala-3.3.8.txt` sibling — the real, most recent (2026-09-17) 8-command-per-leg blanket gate
  transcript this phase is replacing; also documents the historical evidence-dir regeneration hazard firing
  for real during that run (the exact hazard this phase's ephemeral-worktree decision resolves).
- `.planning/phases/40.1-query-facade-supertype-fix/deferred-items.md` — first full write-up of the
  `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake this phase must NOT be made worse by (worktree
  parallelism itself doesn't touch test source, but planning should confirm this flake's risk profile is
  unchanged by running the existing suite twice-concurrently rather than twice-sequentially)
- `.github/workflows/ci.yml` — proves the `fail-fast: false` parallel-legs-as-CI-matrix-jobs shape already
  works safely today; this phase's local script deliberately diverges from that pattern only in the
  early-cancel-on-failure behavior (see decisions above), not in running the legs concurrently at all

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- None directly reusable — no orchestration script of any kind exists in the repo yet (`find . -iname
  "*.sh"` at repo root returns nothing). This phase creates the first one.
- `gradle.properties` already carries `kettleScalaLtsVersion=3.3.8` / `kettleScalaLatestVersion=3.9.0` as
  the single source of truth for which two Scala versions the two legs target — the script should read
  these rather than hardcoding version strings, mirroring `.github/workflows/ci.yml`'s own
  `grep -E '^kettleScalaLtsVersion='`-style extraction.

### Established Patterns
- `org.gradle.parallel=true` and `org.gradle.caching=true` are already on in `gradle.properties`;
  `org.gradle.configuration-cache`/`org.gradle.workers.max` are unset (Phase 45's concern, not this one).
- The project's existing per-construct evidence-dir properties (`kettle.corruptEvidence.dir`,
  `kettle.varargEvidence.dir`, etc. in `kettle-testkit/build.gradle.kts`) are all wired via
  `rootProject.layout.projectDirectory.dir(".planning/phases/NN-.../evidence")` — i.e. paths relative to
  each worktree's OWN root, which is exactly why the ephemeral-worktree decision above naturally isolates
  them without any extra wiring change.
- `DerivedJarCache.defaultCacheRoot()` (`kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/
  support/DerivedJarCache.kt:76`) defaults to `<user.home>/.kettle/consumer-cache` — a real,
  worktree-independent shared path. Confirmed NOT exercised by the Gradle `check` test suite itself (the
  only two test call sites, `SbtPluginCacheNoOpTest`/`MillPluginCacheNoOpTest` in
  `kettle-gradle-plugin/src/test/`, both override it via JUnit `@TempDir`) — so this shared-home-directory
  path is not actually a collision risk for THIS phase's scope (`./gradlew check` per leg), only for a real
  end-to-end `examples/consumer-showcase` run, which the blanket gate doesn't invoke.
- CI (`.github/workflows/ci.yml`) already runs both Scala legs as parallel matrix jobs, each a single
  `./gradlew build --continue`, on separate runners with separate `GRADLE_USER_HOME` implicitly (separate
  machines) — proof this shape works, though the local script needs to construct that isolation explicitly
  since both legs share one machine.

### Integration Points
- Root `check` lifecycle task already depends on all ten subprojects' own `:<module>:check` tasks
  (confirmed in `41-05-blanket-gate-scala-default.txt`'s own "ROOT check WIRING" note) — SC1's before/after
  task-list diff should confirm this is still true at time of planning, not assume it's unchanged.
- `.gitignore` needs a new entry for `.gate-worktrees/` before the script is usable.

</code_context>

<deferred>
## Deferred Ideas

- Wiring the gate into a Gradle task or CI — explicitly rejected for this phase, stays a hand-run script.
- Fixing `TargetNameSpikeTest`/`DerivedTastyLoadSweep`'s root cause, JUnit5 parallel execution, and
  configuration-cache — all Phase 45's scope (SPEED-03/04/05), sequenced after this phase since both touch
  `build.gradle.kts`/`gradle.properties`.
- `dotc` Context-reuse — Phase 46's own dedicated, canary-gated scope (SPEED-06), fully independent of this
  phase's worktree-parallelism mechanism.

</deferred>

---

*Phase: 44-blanket-gate-consolidation-worktree-parallelism*
*Context gathered: 2026-09-17*
