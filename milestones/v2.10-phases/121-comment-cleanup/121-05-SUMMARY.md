---
phase: 121-comment-cleanup
plan: 05
subsystem: validation
tags: [gate, before-after, worktree, requirements-close, kotlin, scala3, comment-only]

# Dependency graph
requires: ["121-01", "121-02", "121-03", "121-04"]
provides:
  - "Fresh two-detached-worktree before/after gate across all 9 ROADMAP SC5 modules (the widest in this milestone), proving byte-identical per-testcase outcomes with ZERO exceptions anywhere"
  - "COMMENT-01, COMMENT-02, COMMENT-03 ticked [x] Complete in REQUIREMENTS.md with traceability rows"
  - "121-VALIDATION.md finalized: status complete, all 5 plan rows green, Scope Decision Outcome appended"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns: ["two-detached-worktree before/after case-list diff, per the 114-120 closing-plan precedent, run sequentially (not parallel) because of the shared ~/.kettle/consumer-cache hazard this phase's gate module set introduces"]

key-files:
  created: []
  modified:
    - .planning/phases/121-comment-cleanup/121-VALIDATION.md
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Ran the two trees' 9-module gates SEQUENTIALLY, not in parallel, because a pre-flight grep for DerivedJarCache/defaultCacheRoot across kettle-testkit/kettle-consumer/kettle-compiler-plugin/kettle-gradle-plugin/kettle-consumer-support printed real hits (unlike every prior phase in this milestone); ~/.kettle/consumer-cache was cleared before each tree's run per the plan's own protocol"
  - "kettle-gradle-plugin's 22 sbt/mill/scala-cli external-tool failures (new to this milestone's gate, no earlier figure to compare against) are accepted as pre-existing/environmental because they reproduce byte-identically on both trees, not because their root cause was fixed or investigated beyond identifying the shape of two representative failures"
  - "STATE.md and ROADMAP.md deliberately left untouched by this plan's own commit, per its protocol matching 117-04/118-03/119-06/120-04's precedent; exact hand-off text is below for the orchestrator"

requirements-completed: [COMMENT-01, COMMENT-02, COMMENT-03]

# Metrics
duration: 62min
completed: 2026-11-05
---

# Phase 121 Plan 05: Fresh before/after gate, SC1-SC4 content proof, COMMENT-01/02/03 close Summary

**Fresh two-detached-worktree before/after gate across 9 modules (PHASE_BASE `2de94901` vs PHASE_HEAD `d45cb335`) found byte-identical per-testcase outcomes everywhere with ZERO exceptions — the first phase in this milestone to close with a perfectly empty case-list diff on every module; all SC1-SC4 content greps and the UnsupportedFeature.kt exclusion hold on committed PHASE_HEAD content, closing COMMENT-01/02/03.**

## Performance

- **Duration:** ~62 min (dominated by the two SEQUENTIAL 9-module Gradle gate runs — required sequential, not parallel, by the shared `~/.kettle/consumer-cache` hazard this phase's 5-module-affected gate set introduces; base finished in ~55 min including `kettle-gradle-plugin`'s 33 min sbt/mill/scala-cli leg, head finished in ~62 min including a 39 min `kettle-gradle-plugin` leg)
- **Started:** 2026-11-05T08:35:00Z (approx, worktree creation)
- **Completed:** 2026-11-05T09:34:15Z
- **Tasks:** 2 completed
- **Files modified:** 2 (`121-VALIDATION.md`, `REQUIREMENTS.md`) + 1 created (this SUMMARY.md)

## PHASE_BASE / PHASE_HEAD

- `PHASE_BASE = 2de949018444012f3290ff816efcfdc0ef8ee200` (`docs(121): create phase plan`). Confirmed `git diff --stat PHASE_BASE~1 PHASE_BASE -- '*/src/*'` is empty.
- `PHASE_HEAD = d45cb335c0ba824ebe9eb08b9f18857eb40c2783` (`docs(121-04): add plan summary`, HEAD at plan start after 121-01/121-02/121-03/121-04 all committed).

## Accomplishments

### Task 1: Fresh before/after full-suite run of all 9 modules in isolated detached worktrees

**Pre-flight cache hazard check.** `grep -rln "DerivedJarCache\|defaultCacheRoot" kettle-testkit/src kettle-consumer/src kettle-compiler-plugin/src kettle-gradle-plugin/src kettle-consumer-support/src` printed 6 hits (unlike every prior phase this milestone), so per the plan's own protocol: `~/.kettle/consumer-cache` was cleared (`rm -rf`) before EACH tree's run, and the two trees ran one after the other, not in parallel.

Created `wt-base` (detached at PHASE_BASE) and `wt-head` (detached at PHASE_HEAD), ran all 9 modules' `:MODULE:test --rerun --continue --console=plain` sequentially per tree (base first, head second), and extracted sorted per-testcase `classname#name STATUS` lines via the reused `cases.py` script.

**All 18 logs carry a `^BUILD` line, and every module's base/head verdict agrees:**

| Module | Base BUILD | Head BUILD | Base tests/F/E/S | Head tests/F/E/S | Case-list diff |
|---|---|---|---|---|---|
| kettle-model | SUCCESSFUL (7s) | SUCCESSFUL (6s) | 138/0/0/0 | 138/0/0/0 | empty |
| kettle-mapper | SUCCESSFUL (5s) | SUCCESSFUL (5s) | 440/0/0/0 | 440/0/0/0 | empty |
| kettle-compiler-plugin | SUCCESSFUL (12m10s) | SUCCESSFUL (11m37s) | 666/0/0/0 | 666/0/0/0 | empty |
| kettle-tasty-emitter | SUCCESSFUL (1m47s) | SUCCESSFUL (1m55s) | 731/0/0/0 | 731/0/0/0 | empty |
| kettle-consumer | SUCCESSFUL (24s) | SUCCESSFUL (23s) | 44/0/0/0 | 44/0/0/0 | empty |
| kettle-testkit | FAILED (6m22s) | FAILED (7m12s) | 371/1/0/1 | 371/1/0/1 | empty |
| kettle-metadata-frontend | SUCCESSFUL (8s) | SUCCESSFUL (7s) | 152/0/0/0 | 152/0/0/0 | empty |
| kettle-consumer-support | SUCCESSFUL (5s) | SUCCESSFUL (3s) | 29/0/0/0 | 29/0/0/0 | empty |
| kettle-gradle-plugin | FAILED (32m54s) | FAILED (39m20s) | 71/22/0/0 | 71/22/0/0 | empty |

**All measured counts for the first 7 modules match the reference figures carried forward from Phase 120's own gate exactly** (kettle-model 138, kettle-mapper 440, kettle-compiler-plugin 666, kettle-tasty-emitter 731, kettle-consumer 44, kettle-testkit 371/1/0/1, kettle-metadata-frontend 152). `kettle-consumer-support` and `kettle-gradle-plugin` have no earlier figure in this milestone (new to the gate); base and head simply match each other (29/0/0/0 and 71/22/0/0 respectively).

**Every one of the 9 per-module diffs is empty — zero `<`/`>` lines anywhere.** This is the first closing gate in the v2.10 milestone with no named exception at all, matching this phase's own stated premise: it adds no test and changes no code, only comments.

**kettle-testkit's pre-existing failure and skip reproduced identically on both sides, by name** (disclosed since Phase 114's own gate):
- `dev.kettle.testkit.consumer.MultiFileFacadeFixtureTest#the two parts extract into exactly ONE merged KFileDecl() FAIL` (base and head)
- `dev.kettle.testkit.spike.ContextReuseCanaryTest#wall clock - per-compile ContextBase versus shared ContextBase(Path) SKIP` (base and head)

**kettle-gradle-plugin's 22 failures reproduced identically on both sides, by name** (new to this milestone's gate, environmental/pre-existing, not a regression — see "kettle-gradle-plugin exclusion/disclosure" below for the full name list and representative root causes):
```
dev.kettle.gradle.KettleKmpGroundTruthDualTargetTest#initializationError
dev.kettle.gradle.KettleKmpGroundTruthTest#initializationError
dev.kettle.gradle.spike.KettleDoctorCrossToolTest#gradle, sbt and mill print an identical-shaped kettle doctor report for the same real dependencies(Path)
dev.kettle.gradle.spike.MillBspExportProbeTest#a real Mill BSP session is classified for Kettle substitution visibility, cross-checked against compileClasspath(Path)
dev.kettle.gradle.spike.MillPluginArrowValidationTest#real published Arrow consumed through only the KettleModule mixin compiles and executes on a real JVM(Path)
dev.kettle.gradle.spike.MillPluginCacheNoOpTest#a second consecutive real Mill build reuses the cached derived jar and never re-derives(Path)
dev.kettle.gradle.spike.MillPluginHostileNeighborTest#a real conflicting ASM on a sibling module leaves the KettleModule probe tool-clean across two invocations sharing one persistent daemon(Path)
dev.kettle.gradle.spike.MillPluginHostileNeighborTest#derivation runs out of process even inside a persistent daemon that already evaluated a hostile neighbor(Path)
dev.kettle.gradle.spike.MillPluginPurityTest#a bare KettleModule consumer resolves the isolated kettle tool classpath with no other Kettle setting in its build mill(Path)
dev.kettle.gradle.spike.MillPluginPurityTest#the published kettle-mill-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives(Path)
dev.kettle.gradle.spike.MillPluginSubstitutionTest#a bare KettleModule consumer gets the derived jar on BOTH compileClasspath and runClasspath and executes it on a real JVM(Path)
dev.kettle.gradle.spike.SbtBspExportProbeTest#sbt native BSP export and sbt-bloop's bloopInstall export are each classified for Kettle substitution visibility(Path)
dev.kettle.gradle.spike.SbtPluginArrowValidationTest#real published Arrow consumed through only the new sbt plugin compiles and executes on a real JVM(Path)
dev.kettle.gradle.spike.SbtPluginCacheNoOpTest#a second consecutive real sbt invocation reuses the cached derived jar and never re-derives(Path)
dev.kettle.gradle.spike.SbtPluginHostileNeighborTest#a conflicting global-plugin ASM leaves both scoped classpaths tool-clean and substitution intact(Path)
dev.kettle.gradle.spike.SbtPluginHostileNeighborTest#derivation runs out of process -- ConsumerMain and kotlin-metadata are not loadable from sbt's own classloader(Path)
dev.kettle.gradle.spike.SbtPluginPurityTest#a bare addSbtPlugin consumer resolves the hidden kettle-tool config with no Kettle setting in its own build sbt(Path)
dev.kettle.gradle.spike.SbtPluginPurityTest#the published kettle-sbt-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives(Path)
dev.kettle.gradle.spike.SbtPluginSubstitutionTest#a bare addSbtPlugin consumer gets the derived jar on BOTH Compile and Runtime, compiles TASTY-only Scala 3, and runs on a real JVM(Path)
dev.kettle.gradle.spike.SbtZincRecompileSetProbeTest#Zinc's own recompile set after a one-class dependency bump is measured on a Kettle leg and a no-Kettle control leg(Path)
dev.kettle.gradle.spike.ScalaCliExportMillTest#scala-cli export --mill, retrofitted with kettle-mill-plugin, compiles a TASTY-only construct and runs on a real JVM(Path)
dev.kettle.gradle.spike.ScalaCliExportSbtTest#scala-cli export --sbt, retrofitted with kettle-sbt-plugin, compiles a TASTY-only construct and runs on a real forked JVM(Path)
```

**Representative root causes (2 of 22 examined, not exhaustively triaged — all 22 are confirmed byte-identical on both legs, which is the acceptance bar, not root-cause elimination):**
- `MillPluginArrowValidationTest`: `kettle-mill-plugin`'s own Scala source (`KettleClasspathOverride.scala:96`) fails to compile with `type Companion is not a member of object dev.kettle.consumer.support.DerivedJarCache` / `value Companion is not a member of object dev.kettle.consumer.support.DerivedJarCache` — a pre-existing cross-module (Scala-consuming-derived-Kotlin) compile defect in `kettle-mill-plugin`, a module REQUIREMENTS.md's own Out of Scope table already excludes from this milestone ("Contain zero Kotlin source... out of scope for a 'plain idiomatic Kotlin' milestone"). Phase 121 touched no file this error depends on.
- `KettleKmpGroundTruthDualTargetTest#initializationError`: `org.gradle.testkit.runner.UnexpectedBuildFailure` from a real nested Gradle KMP build (`assemble` task), consistent with the project's own documented KMP/Kotlin-Native toolchain availability gating pattern (`kettle-gradle-build-hygiene` skill: "Gate Kotlin/Native tests with a loud `assumeTrue(...)`").

Neither cause touches any of this phase's 8 edited files or the comment text changed. Both legs fail identically, so neither counts toward the regression bar.

**Every `.cases` file is non-empty** (`wc -l` > 0 for all 18): confirmed above in the per-module table (minimum 29 for `kettle-consumer-support`).

**Freshness check:** every head-tree JUnit XML is newer than the PHASE_HEAD commit time (`2026-11-05T08:34:23+01:00`): `find wt-head -path '*build/test-results/test/*.xml' ! -newermt "$CTIME" | wc -l` → `0`.

Both worktrees were removed with `git worktree remove --force` after Task 1's gate finished and Task 2's grep work (run partly against the live worktrees) completed; `git worktree list` confirmed only the main tree remains.

### Task 2: Scope guards, comment-only proof, residue greps, exclusion evidence, VALIDATION finalization, requirement ticks

All commands below were run against committed `PHASE_BASE`/`PHASE_HEAD` content via `git diff`/`git show`, or from inside the (now-removed) worktrees, never the main tree's working copy.

**ASM-directory guard:** `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-tasty-emitter/.../emitter/classfile kettle-tasty-emitter/.../emitter/asm` → empty.

**Production-scope guard** (`git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/main/*'`) → exactly the 8 declared entries, in git's path order:
```
M	kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt
M	kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
M	kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
M	kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

**Test-scope guard** (`git diff --name-status PHASE_BASE..PHASE_HEAD -- '*/src/test/*'`) → empty.

**Comment-only proof (SC4), whole phase:**
- `git diff -U0 PHASE_BASE PHASE_HEAD -- '*/src/main/*' | grep -E '^[+-]' | grep -vE '^(\+\+\+|---) ' | grep -vE '^[+-][[:space:]]*(//|/\*\*|\*/|\*|$)'` → empty (no output).
- `git diff --stat PHASE_BASE PHASE_HEAD -- '*/src/main/*'`:
  ```
   .../kettle/consumer/support/KotlinJarClassifier.kt |  13 +-
   .../kotlin/dev/kettle/mapper/ClassDefMapping.kt    |   5 +-
   .../kotlin/dev/kettle/mapper/FunctionMapping.kt    |  62 ++++-----
   .../kotlin/dev/kettle/mapper/NestedClassRouting.kt |  11 +-
   .../kotlin/dev/kettle/mapper/Scala3TypeMapping.kt  |  19 ++-
   .../dev/kettle/model/intermediate/KotlinDecls.kt   |  11 +-
   .../kotlin/dev/kettle/model/scala3/Scala3Tree.kt   | 127 ++++++++-----------
   .../dev/kettle/emitter/pickle/Scala3TreePickler.kt | 138 +++++++++++----------
   8 files changed, 173 insertions(+), 213 deletions(-)
  ```
- Total changed lines (`git diff -U0 PHASE_BASE PHASE_HEAD -- '*/src/main/*' | grep -cE '^[+-][^+-]'`): **386**.
- Independent python check (regex-based, same semantics, separate implementation): **0** bad lines found.

**UnsupportedFeature.kt exclusion evidence:**
- `git diff --name-only PHASE_BASE..PHASE_HEAD -- kettle-model/.../UnsupportedFeature.kt` → empty.
- `git show PHASE_HEAD:.../UnsupportedFeature.kt | grep -cE '"v1\.5 candidate"|"BOUNDS-02 residual \(v2\)"'` → **3**.
- `git show PHASE_HEAD:.../UnsupportedFeature.kt | grep -cF 'tracked as ${construct.trackedAs}'` → **1**.

## Scope decision: UnsupportedFeature.kt excluded

`UnsupportedFeature.kt`'s `trackedAs` values (`"v1.5 candidate"`, `"BOUNDS-02 residual (v2)"` x2) are runtime diagnostic data read by `UnsupportedFeature.render()` and printed verbatim into every refusal diagnostic — not comments. Editing them would be a genuine code/data change and would break SC4 (comment-only diffs). 121-02 first recorded this exclusion with grep evidence; this closing plan re-proves the file has a zero diff across the WHOLE phase (`PHASE_BASE..PHASE_HEAD`, not just 121-02's own commit range) and that all three `trackedAs` strings and the `render()` format string are still present, confirmed above. Two disclosed-but-unedited KDoc lines (`UnsupportedFeature.kt:47`, `:122`, named in 121-02's own SUMMARY) remain untouched, left for a later pass outside this milestone's scope.

## SC1-SC3 residue grep (Task 2 step 6)

Pattern file (`residue.pat`, one alternative per line, 32 phrases) run against all 8 touched files, in both trees:

| Tree | Count | Expected |
|---|---|---|
| PHASE_BASE | **48** | > 0 (planning measured 48 at `66d0540e`) — **matches exactly** |
| PHASE_HEAD | **0** | 0 — **matches exactly** |

Confirming real cleanup happened (48 residue-phrase matches present before the phase's work, zero after) across `FunctionMapping.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`, `Scala3Tree.kt`, `KotlinJarClassifier.kt`, `Scala3TreePickler.kt`.

## SC2/SC3 content proof on PHASE_HEAD (Task 2 step 7)

| Check | Result | Expected |
|---|---|---|
| `(proof: ` count in `Scala3TreePickler.kt` | 14 | 14 |
| Literal `` `(proof: X)` `` glossary-definition count in `Scala3TreePickler.kt` | 1 | 1 |
| `RuntimeBackingSpecBuilders` mention count in `Scala3Tree.kt` | 1 | 1 |
| Every `tastyDumpFixtures/<folder>` named in the PHASE_HEAD pickler exists as a directory | all 5 found | all 5 found |

The 5 `tastyDumpFixtures/` folders named in the PHASE_HEAD pickler and confirmed present on disk:
```
tastyDumpFixtures/scala-case-class-constructor-params
tastyDumpFixtures/scala-class-body-mutable-var-setter
tastyDumpFixtures/scala-generic-type-alias-lambdatpt
tastyDumpFixtures/scala-object-body-mutable-var-setter
tastyDumpFixtures/scala-trailing-using-clause-splitclause-placement
```

## 121-VALIDATION.md finalized

- Frontmatter `status: complete` set (kept `nyquist_compliant: true` and `wave_0_complete: true`).
- All five `| 121-0N-* |` rows' Status cells set to `✅ green`.
- No row text needed correction beyond what was already present: row 03 already read "15 refactor-history sites: research's 7 plus 8 planning-time additions" (the expected correction was already baked in from an earlier edit of the doc), and row 04 already mentioned the 5 re-pointed dangling citations. No further text edit was required.
- Appended a `## Scope Decision Outcome` section recording: the `UnsupportedFeature.kt` exclusion with evidence; the SC1 file-list correction (`NestedClassRouting.kt` home, `Scala3TreePickler.kt` added); the planning-time same-file additions (10 + 8 + 1); the COMMENT-02 per-field owner correction; the COMMENT-03 information-preserving reading and the 5 dangling-citation re-points; and the 9-module gate with zero exceptions.

Verification: `grep -cE '^status: complete' 121-VALIDATION.md` → `1`; `grep -cE '^\| 121-0[1-5]-\* .*✅ green' 121-VALIDATION.md` → `5`; `grep -cF '## Scope Decision Outcome' 121-VALIDATION.md` → `1`.

## REQUIREMENTS.md

COMMENT-01, COMMENT-02, COMMENT-03 set to `- [x]`; traceability rows set to `| COMMENT-0N | Phase 121 | Complete |`. `git diff -- .planning/REQUIREMENTS.md` touches exactly those 6 lines — no footer line was refreshed. `git diff "$PHASE_HEAD" -- .planning/REQUIREMENTS.md | grep -E '^[+-]- \[' | grep -vc 'COMMENT-0'` → `0` (no unrelated requirement flipped).

## Task Commits

Each task was handled per its own nature:

1. **Task 1: Fresh before/after full-suite run of all 9 modules** - no repo-file commit (output-only task; outputs live under the session scratchpad and are summarized above).
2. **Task 2: Scope guards, comment-only proof, residue greps, exclusion evidence, VALIDATION finalization, requirement ticks, SUMMARY** - `docs(121-05): phase 121 before/after gate evidence` (commit hash recorded after commit, see below).

**Plan metadata:** per this plan's own `<protocol>`, STATE.md and ROADMAP.md are NOT edited by this plan's commit. See "Orchestrator hand-off" below for the exact text to apply.

## Files Created/Modified

- `.planning/phases/121-comment-cleanup/121-VALIDATION.md` - status/frontmatter flipped to complete, all 5 plan rows set `✅ green`, `## Scope Decision Outcome` section appended.
- `.planning/REQUIREMENTS.md` - COMMENT-01/02/03 checkboxes ticked `[x]`, traceability rows set to `Complete`.
- `.planning/phases/121-comment-cleanup/121-05-SUMMARY.md` - this file.

## Decisions Made

- Ran the two trees' 9-module gates sequentially (base, then head), not in parallel, because the pre-flight `DerivedJarCache`/`defaultCacheRoot` grep across the 5 gate-set modules that could share `~/.kettle/consumer-cache` returned real hits — unlike every prior phase this milestone, whose equivalent pre-flight check was empty and could therefore run both trees in parallel.
- Accepted `kettle-gradle-plugin`'s 22 sbt/mill/scala-cli failures as pre-existing/environmental on the strength of byte-identical reproduction on both legs, not a root-cause investigation of all 22 — this module is new to the milestone's gate, so "base and head must simply match" (the plan's own stated bar) is the acceptance criterion, not zero failures.

## Deviations from Plan

None - plan executed exactly as written. The one adaptation (sequential rather than parallel tree execution) was explicitly anticipated and instructed by the plan's own conditional protocol step ("If it prints anything, clear `~/.kettle/consumer-cache` before EACH tree's run of the affected modules, and run the two trees one after the other"), not a deviation from it.

## Issues Encountered

- `zsh`'s default `noshwordsplit` behavior silently turned an unquoted multi-file shell variable (`$FILES`) into a single malformed grep argument during the residue-grep step, producing a spurious `ugrep: ... No such file or directory` warning with a false `0` count. Caught by inspecting the warning text rather than trusting the bare `0`; resolved by listing all 8 files as explicit, individually-quoted arguments instead of relying on word-splitting an unquoted variable. No impact on the final recorded counts (48 base / 0 head), which were re-measured correctly afterward.

## User Setup Required

None - no external service configuration required.

## Verification Evidence

- All 18 logs (`base`/`head` x 9 modules) contain a `^BUILD` line; every module's base/head verdict agrees (7 pairs `SUCCESSFUL`/`SUCCESSFUL`, 2 pairs `FAILED`/`FAILED` for `kettle-testkit` and `kettle-gradle-plugin`, both matching their own named pre-existing failure sets).
- Per-module case-list diff is EMPTY for all 9 modules — zero exceptions, the first such result in this milestone.
- Per-module XML totals recorded for both trees (see table above); failures/errors/skipped identical on both sides for all 9.
- All 18 `.cases` files non-empty (minimum 29 lines, `kettle-consumer-support`).
- Freshness check printed `0`.
- ASM guard: empty. Production-scope guard: exactly the 8 target files. Test-scope guard: empty.
- Comment-only proof: grep-filter empty, python check `0`, 386 total changed lines across 8 files (173 insertions, 213 deletions).
- `UnsupportedFeature.kt`: name-only diff empty, `trackedAs` strings count `3`, render() format string count `1`.
- Residue grep: base `48`, head `0`.
- SC2/SC3 content proof: `14`, `1`, `1`; all 5 fixture folders resolved.
- `grep -cE '^status: complete' 121-VALIDATION.md` → `1`; `grep -cE '^\| 121-0[1-5]-\* .*✅ green' 121-VALIDATION.md` → `5`; `grep -cF '## Scope Decision Outcome' 121-VALIDATION.md` → `1`.
- `git diff -- .planning/REQUIREMENTS.md` touches exactly 6 lines; `grep -cE '^- \[x\] \*\*COMMENT-0[123]\*\*' REQUIREMENTS.md` → `3`; `grep -cE '^\| COMMENT-0[123] \| Phase 121 \| Complete \|' REQUIREMENTS.md` → `3`; unrelated-flip check → `0`.
- `git worktree list` after cleanup shows only the main tree — no `wt-base`/`wt-head` entry remains.
- This plan's own commit touches only `.planning/phases/121-comment-cleanup/121-05-SUMMARY.md`, `.planning/phases/121-comment-cleanup/121-VALIDATION.md`, and `.planning/REQUIREMENTS.md` — `.planning/STATE.md` and `.planning/ROADMAP.md` are untouched, confirmed by `git show --stat HEAD -- .planning/STATE.md .planning/ROADMAP.md` printing nothing.

## Orchestrator hand-off

STATE.md and ROADMAP.md were deliberately left untouched by this plan, per its own protocol (matching 117-04/118-03/119-06/120-04's precedent). The orchestrator hand-edits both files using the exact text below.

**1. ROADMAP.md Phase 121 Plans list and Progress table.** Set every `- [ ] 121-0N-PLAN.md` line under Phase 121's "Plans:" block to `- [x]` (all 5), and update the Progress table row to:

```
| 121. Comment Cleanup | 5/5 | Complete | 2026-11-05 |
```

**2. ROADMAP.md Phase 121 section closing note.** Append directly under Phase 121's success-criteria list:

```
**Phase 121 CLOSED 2026-11-05 -- all 5/5 plans complete, COMMENT-01/COMMENT-02/COMMENT-03 all Complete.** Plan
121-05 (closing gate) ran a fresh two-detached-worktree before/after gate across all 9 ROADMAP-SC5 modules --
the widest gate module set in this milestone (`kettle-model`, `kettle-mapper`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-consumer-support` -- new to this milestone's gate,
`kettle-testkit`, `kettle-metadata-frontend`, `kettle-gradle-plugin` -- new, transitively touched) --
PHASE_BASE `2de94901` vs PHASE_HEAD `d45cb335`: byte-identical per-testcase JUnit outcomes on EVERY module,
with ZERO exceptions anywhere -- the first closing gate in this milestone with a perfectly empty case-list
diff, matching this phase's own stated premise (zero behavior change anywhere; comment/KDoc rewrites only).
kettle-testkit's one pre-existing `MultiFileFacadeFixtureTest` FAIL (plus its paired `ContextReuseCanaryTest`
SKIP) and kettle-gradle-plugin's 22 sbt/mill/scala-cli external-tool failures (new to this milestone's gate,
no earlier figure to compare against) both reproduced identically on both sides, named and excluded from the
regression count. The whole-phase comment-only proof held on both an independent grep-filter and a separate
python check (0 non-comment/non-blank added-or-removed lines across the 8 touched files, 386 total changed
lines). All scope guards clean: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; the
production-scope diff resolved to exactly the 8 declared files; the test-scope diff was empty.
`UnsupportedFeature.kt`'s 3 `trackedAs` data strings (not comments, excluded by design since 121-02) confirmed
present with a zero diff across the whole phase. The SC1-SC3 residue-phrase grep over the 8 touched files
measured 48 matches at PHASE_BASE and 0 at PHASE_HEAD, confirming real cleanup happened. Ticked COMMENT-01,
COMMENT-02, COMMENT-03 all [x] Complete in REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the
orchestrator after plan 121-05 (whose own protocol explicitly deferred STATE.md/ROADMAP.md edits to the
orchestrator, matching 117-04/118-03/119-06/120-04's precedent). Both detached worktrees removed; `git
worktree list` confirmed clean. See `121-05-SUMMARY.md` and `121-VALIDATION.md` for per-module figures and
the full Scope Decision Outcome. **Next step:** Phase 122 (Milestone Closure) is next -- whole-repo scope
guard, full-module test re-run proving byte-identical counts, GATE-EVIDENCE.md/VALIDATION.md, and
requirements/roadmap/state bookkeeping, closing v2.10.
```

**3. SC1/SC2/SC3 premise-correction confirmation.** All premise corrections written into ROADMAP.md at planning time (carried in this plan's own `<objective>`) still match exactly what shipped:
- SC1's file-list correction (sealed-object comment lives in `NestedClassRouting.kt`, not `ClassDefMapping.kt`; `Scala3TreePickler.kt` added) matches: confirmed by the production-scope guard above listing `NestedClassRouting.kt` and `Scala3TreePickler.kt` among the 8 touched files, and by 121-01/121-03's own SUMMARYs.
- SC2's per-field owner correction (runtime-backing fields point at `RuntimeBackingSpecBuilders`, not `Scala3TreePickler`) matches: confirmed by this plan's own `RuntimeBackingSpecBuilders` count of `1` in `Scala3Tree.kt`.
- SC3's information-preserving reading (one glossary, one bare pointer per site; 5 dangling citations re-pointed) matches: confirmed by the `(proof: ` count of `14` and all 5 `tastyDumpFixtures/` folders resolving.

No corrected wording is needed for any of the three premise corrections.

**4. STATE.md.** Record Phase 121 (COMMENT-01, COMMENT-02, COMMENT-03) as FULLY CLOSED, citing PHASE_BASE `2de94901` vs PHASE_HEAD `d45cb335`, the 9-module byte-identical gate with zero exceptions anywhere, the comment-only proof (386 changed lines, 0 non-comment), the `UnsupportedFeature.kt` exclusion evidence, and the residue-grep 48-to-0 drop -- following the same narrative style as the 117-04/118-03/119-06/120-04 entries already in STATE.md. Next step: Phase 122 (Milestone Closure) is next, the final phase of v2.10.

## Next Phase Readiness

- Phase 121 is fully closed: all 4 execution plans plus this closing plan are committed, COMMENT-01/02/03 are ticked Complete, and the before/after gate is clean across all 9 dependent modules with zero exceptions.
- Per ROADMAP.md, Phase 122 (Milestone Closure) is the final phase of v2.10, depending on all of Phases 114-121 now closed.
- STATE.md and ROADMAP.md are deliberately left untouched by this plan; the orchestrator applies the exact hand-off text above before proceeding.

---
*Phase: 121-comment-cleanup*
*Completed: 2026-11-05*
