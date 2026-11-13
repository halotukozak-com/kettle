---
phase: 135-ktyperef-sealed-hierarchy-remodel
plan: 02
subsystem: build-gate
tags: [gradle, baseline, before-after-gate, ktyperef, ci]

requires: ["135-01"]
provides:
  - "A per-testcase PASS/FAIL/SKIP baseline, captured at GATE_BASE in a detached worktree, for all 10 GATE_MODULES modules"
  - "Derived kotlin-stdlib and kotlinx-coroutines-core-jvm jar entry-name lists and CRC32 listings at GATE_BASE"
  - "Base w: warning counts for kettle-model and kettle-mapper"
affects: [135-04]

tech-stack:
  added: []
  patterns: []

key-files:
  created:
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-model.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-mapper.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-metadata-frontend.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-tasty-emitter.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-consumer.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-runtime.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-testkit.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-compiler-plugin.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-coroutines-runtime.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-gradle-plugin.cases
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-std.names
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-std.crc
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-co.names
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-co.crc
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-warnings.tsv
  modified:
    - .planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md

key-decisions:
  - "kettle-gradle-plugin has no `.cases` file (0 lines) by design, not a measurement gap: its test task never runs at GATE_BASE because `:kettle-consumer-support:compileKotlin` fails upstream on a pre-existing, already-disclosed (same-day Phase 141 STATE.md note) missing `kettle-util` dependency. Named in the evidence with the exact failing task, not worked around."
  - "The plan's own 'known pre-existing failures' decision note (kettle-runtime 4, kettle-gradle-plugin 22-cluster, kettle-testkit 1 SKIP) is stale relative to today's tree: kettle-gradle-plugin's real state is 0-tests-compile-blocked (not 22 failures), and kettle-tasty-emitter/kettle-consumer/kettle-compiler-plugin carry additional failure clusters the note never named. Documented as drift in the evidence rather than silently reconciled, corroborated independently by STATE.md's same-day Phase 141 closure note reporting byte-identical counts for the same modules."
  - "Did not attempt to diagnose or fix the kettle-compiler-plugin 149-failure cluster (a shared Scala-fixture-generation defect unrelated to KTypeRef) or the kettle-consumer-support compile break — both are out of this plan's files_modified scope and the fix for the latter is already in flight, uncommitted, in another session's foreign-dirty `kettle-consumer-support/build.gradle.kts`."

requirements-completed: []

duration: 28min
completed: 2026-11-07
---

# Phase 135 Plan 02: KTypeRef Sealed-Hierarchy Remodel — Pre-Remodel Baseline Summary

**Captured a real, per-testcase PASS/FAIL/SKIP baseline for all 10 GATE_MODULES modules at GATE_BASE (`2bac46b2`) in a detached worktree, plus derived-jar entry/CRC listings and base warning counts, so Plan 04's head run has an honest before-state to diff against — including one module (kettle-gradle-plugin) that is compile-blocked upstream, named rather than worked around.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-11-07T22:11:00Z (approx, immediately after 135-01's hand-off)
- **Completed:** 2026-11-07T22:39:00Z (approx)
- **Tasks:** 2/2 completed
- **Files modified:** 16 (15 created under `baseline/`, 1 evidence file appended)

## Accomplishments

- Preflighted the 4 guarded producer/decl files (`KotlinDecls.kt`, `IrModuleExtractor.kt`,
  `MetadataClassExtractor.kt`, `MetadataTypeMapperImpl.kt`); all clean, confirmed `GATE_BASE` is the
  `test(135-01)` pin commit with the pre-remodel invariant still present.
- Ran a real `./gradlew :$m:test --rerun --continue --no-build-cache --console=plain` per module, one
  invocation per module in `GATE_MODULES` order, as a single background job inside a brand-new detached
  worktree (`$S/wt-135-base` at `2bac46b2`) — never touching the main tree, cleared `~/.kettle/consumer-cache`
  first per `CACHE_SERIAL: yes`. All 10 modules produced a fresh `BUILD` line with a post-launch mtime; no
  module needed a rerun.
- Extracted one `base-<module>.cases` file per module via the plan's own `cases.py` helper (`python3 -I`),
  confirmed `KTypeRefTest#` count = 18 (10 pre-existing + Plan 01's 8 pins), all `PASS`.
- Found and fully root-caused why `kettle-gradle-plugin` produced zero test XML: `:kettle-consumer-support:
  compileKotlin` fails at `GATE_BASE` on an `UNRESOLVED_IMPORT` for `dev.kettle.util.ZipFile` because
  `kettle-consumer-support/build.gradle.kts` has never had a `kettle-util` project dependency (traced to
  commit `ef113982`, 23 commits before `GATE_BASE`, same day). Cross-checked this against `STATE.md`'s own
  same-day Phase 141 closure note, which independently names the identical gap and identical fix location
  (the live main tree's foreign-dirty, uncommitted `kettle-consumer-support/build.gradle.kts`) — confirming
  this is a real, known, pre-existing condition, not an artifact of this run.
- Captured both derived jars' (`kotlin-stdlib-derived.jar`, `kotlinx-coroutines-core-jvm-derived.jar`)
  entry-name lists and CRC32 listings, and both modules' `w:` warning counts (`kettle-model` 50,
  `kettle-mapper` 6) via a post-hoc `clean compileKotlin compileTestKotlin` run, in the correct order
  (after jar/case capture, since `clean` wipes test results).
- Removed the worktree (`git worktree remove --force`), confirmed with `git worktree list`, and documented
  the overlap with the concurrently-running Plan 03 (its 4 commits, all timestamped inside this baseline
  run's own window, left no dirty hunks on the 4 guarded files afterward).
- Appended one `## Baseline (GATE_BASE)` section to `135-GATE-EVIDENCE.md`: launch/finish times, a 10-row
  per-module table, the failing/skipped testcase names (quoted directly for the small clusters, named by
  root cause and count for the two large ones), the derived-jar and warning evidence, an explicit "drift
  from the plan's own decisions" note, and the Plan-03 overlap note.
- Committed by explicit pathspec; confirmed the foreign-dirty, already-staged `kettle-util/.../IO.kt` (`AM`)
  was left out of the commit and is unchanged.

## Task Commits

1. **Task 1: Full per-testcase baseline run at GATE_BASE in a detached worktree** — no commit (worktree-only
   work; nothing in the main tree changes until Task 2).
2. **Task 2: Record the baseline in 135-GATE-EVIDENCE.md and commit** — `4deecfcd` (docs)

## Files Created/Modified

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-<module>.cases` (10 files, one per
  `GATE_MODULES` module) — per-testcase `classname#name PASS|FAIL|SKIP` lines at `GATE_BASE`.
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-std.{names,crc}`,
  `base-co.{names,crc}` — derived kotlin-stdlib and kotlinx-coroutines-core-jvm jar entry listings and
  CRC32s at `GATE_BASE`.
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-warnings.tsv` — `kettle-model`/
  `kettle-mapper` `w:` counts at `GATE_BASE`.
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/135-GATE-EVIDENCE.md` — new `## Baseline
  (GATE_BASE)` section appended (no prior content edited).

## Deviations from Plan

### Auto-fixed Issues

None — this plan's own job is pure measurement; nothing was broken that this plan's scope allowed fixing.

### Notable findings (not deviations, documented per plan's own exception path)

**1. `kettle-gradle-plugin` has no `.cases` file — compile-blocked upstream, not a measurement failure.**
Per the plan's own acceptance-criteria exception ("or the evidence names a module as 'no XML, failing task
X' with the task"), `baseline/base-kettle-gradle-plugin.cases` is 0 lines and the evidence names the exact
failing task (`:kettle-consumer-support:compileKotlin`, `UNRESOLVED_IMPORT` on `dev.kettle.util.ZipFile`)
and its root commit (`ef113982`). Not fixed — out of this plan's `files_modified` scope, and the live fix
is already in flight, uncommitted, in a different session's foreign-dirty file.

**2. The plan's "known pre-existing failures" decision note is stale.** Measured today: `kettle-runtime`
4 `DoubleResumeWithTest` (matches), `kettle-testkit` 1 SKIP (matches) plus 10 unnamed FAILs,
`kettle-gradle-plugin` 0-tests-compile-blocked (does NOT match the named "22 `DerivedJarCache.Companion`
cluster"), and three modules not mentioned at all (`kettle-tasty-emitter` 4, `kettle-consumer` 3,
`kettle-compiler-plugin` 149 — the last traced to a shared Scala-fixture-generation defect, not a KTypeRef
issue). Documented as drift in the evidence, corroborated independently by `STATE.md`'s own same-day Phase
141 closure note reporting byte-identical counts for the overlapping modules. Does not block this plan or
Plan 04: the gate's actual pass criterion is a direct `base-<m>.cases` vs `head-<m>.cases` diff, not a match
against this now-stale decision text.

### Auth gates

None.

### Foreign-dirty disclosure

Same 40-entry foreign-dirty set already disclosed by Plan 01 (37 modified test/build files across 7+
modules, 2 `.planning/milestones/` doc edits, the staged `kettle-util/.../IO.kt` rename, plus Phase 137's
own untracked snapshot file), belonging to other concurrently-running sessions. None were staged, inspected
as ours, reverted, or committed. Confirmed `kettle-util/.../IO.kt` is still `AM`, unchanged, after this
plan's commit. Plan 03's own 4 commits (`e0501261`, `f4ca64ab`, `70f945c6`, `8cb5a69f`) landed on `master`
during this plan's baseline run but left no dirty hunks on the 4 guarded producer/decl files afterward
(confirmed by a clean preflight-pattern re-check after the worktree was removed).

## Self-Check: PASSED

- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-model.cases` — FOUND, 177 lines
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-compiler-plugin.cases` — FOUND, 666 lines (non-empty, real producer measured)
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-metadata-frontend.cases` — FOUND, 152 lines (non-empty, real producer measured)
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-kettle-gradle-plugin.cases` — FOUND, 0 lines (documented exception, failing task named in evidence)
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-std.names` / `base-std.crc` — FOUND, 1584 lines each
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-co.names` / `base-co.crc` — FOUND, 1088 lines each
- `.planning/phases/135-ktyperef-sealed-hierarchy-remodel/baseline/base-warnings.tsv` — FOUND, exactly 2 lines (`kettle-model	50`, `kettle-mapper	6`)
- `grep -c "KTypeRefTest#" base-kettle-model.cases` = 18, 0 non-`PASS` lines — matches acceptance criteria
- `grep -c "^## Baseline (GATE_BASE)" 135-GATE-EVIDENCE.md` = 1 — exactly one heading
- Commit `4deecfcd` (docs(135-02): record pre-remodel per-testcase baseline) — FOUND in `git log --oneline --all`
- `git show --name-only --format= HEAD | grep -vc "^.planning/phases/135-ktyperef-sealed-hierarchy-remodel/"` = 0 — only this phase's own paths touched
- `git show --stat --format=%s HEAD | grep -v "/baseline/"` — shows only the commit subject and the evidence-file stat line, no `src/` paths
- `git worktree list` — shows only the main tree, no leftover `wt-135-base`
- `git status --short -- kettle-util/src/main/kotlin/dev/kettle/util/IO.kt` — `AM`, unchanged from plan start
- No `gsd-tools.cjs` write subcommand was invoked (grep of this session's own tool calls confirms only `git`/`gradlew`/`python3`/file tools were used)
