---
phase: 112-kotlin-2-3-line
plan: 02
subsystem: build
tags: [kotlin-compiler-plugin, gradle, compat-seam, kctfork, kotlin-2.3, context-parameters]

# Dependency graph
requires:
  - phase: 112-kotlin-2-3-line
    provides: "plan 01's src/compatPluginIdOverride split and its jar-fact re-probe (getPluginId abstract from 2.3.0)"
provides:
  - "src/compatPluginIdDirect, the pre-2.3 (non-override) pluginId registrar shared by lines 19/20/21/22, split out of compatPre22 (now IR-accessors-only)"
  - "testKt23: the sixth registerKotlinLineTestTask call site, Kotlin 2.3.21 over kctfork 0.12.1, compiling and running the whole shared suite with no per-line flags"
  - "A measured first-signal classification: 32/666 failures, all family=CONTEXT-PARAMETERS, zero collision, zero UNEXPLAINED"
affects: [112-03, 112-04]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Split-before-wire for a shared compat directory that two seam shapes would otherwise collide on: move the plain (non-override) registrar into its own shared directory, regression-prove the existing consumers byte-for-byte, and only then add the new call site that needs the override form alongside the plain IR accessors"]

key-files:
  created:
    - kettle-compiler-plugin/src/compatPluginIdDirect/kotlin/dev/kettle/plugin/RegistrarCompat.kt
    - .planning/phases/112-kotlin-2-3-line/evidence/splitdirect-testKt19.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/splitdirect-testKt20.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/splitdirect-testKt21.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/splitdirect-testKt22.txt
    - kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/testKt23-first-signal.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/testKt23-first-signal-classified.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/kt23-classpath-check.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - gradle.properties
    - gradle/libs.versions.toml
    - kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt
    - kettle-compiler-plugin/src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt
    - .planning/phases/112-kotlin-2-3-line/deferred-items.md

key-decisions:
  - "Confirmed the blocked attempt's four uncommitted edits (gradle.properties, libs.versions.toml, build.gradle.kts's line-23 call, kt23.txt) matched this plan's own documented starting state exactly (numstat and content checks), then discarded them before the refactor, per the plan's explicit cleanup-first ordering."
  - "Split compatPre22's RegistrarCompat.kt into a new shared compatPluginIdDirect directory via a pure git mv (100% rename, byte-identical content), proven a no-op by fresh --rerun of testKt19/20/21/22 matching Phase 111's baselines exactly (579/2, 593/2, 598/0, 629/0) before line 23 was wired, removing the CLASSIFIER_REDECLARATION collision the earlier attempt hit."
  - "Wired line 23 (compatPre22 + compatKt20 + compatPluginIdOverride, no per-line flags) exactly as the interfaces block specified; it compiled clean on the first try with no opt-in warnings or errors, so mainOptIns stayed [unsafeDuringIrConstructionOptIn, deprecatedForRemovalCompilerApiOptIn] unchanged."
  - "First real testKt23 --rerun measured zero AbstractMethodError despite the dependency-tree print order listing plain kotlin-compiler before kotlin-compiler-embeddable (the same declared order that forced line 22's fix) -- VERDICT: no collision, so embeddableCompilerOnlyAtTestRuntime was left off per the reactive (not pre-emptive) rule."
  - "All 32 failures (of 666 total tests) are the same family=CONTEXT-PARAMETERS gate: the feature stays Preview (not Stable until 2.4.0) on 2.3.21 too, matching Phase 111's kt22.txt header note, and is not fixed here per the scope guard -- plan 03 owns threading the flag."

patterns-established:
  - "Regression-prove a shared-directory split with a fresh --rerun diff against the prior phase's own gate files before adding the new call site that motivated the split, so a true regression is never confused with the new line's first result."

requirements-completed: []  # KTMATRIX-04 stays Pending; only 112-04 (the phase's closing plan) ticks it.

# Metrics
duration: 61min
completed: 2026-11-04
---

# Phase 112 Plan 02: compatPluginIdDirect Split + Kotlin 2.3.21 Wiring Summary

**Split the pre-2.3 pluginId registrar out of compatPre22 into a shared compatPluginIdDirect directory (proven byte-for-byte no-op on lines 19-22), then wired Kotlin 2.3.21 over kctfork 0.12.1 as testKt23 with no per-line flags, measuring 32/666 failures all in one family (CONTEXT-PARAMETERS) and zero classpath collision.**

## Performance

- **Duration:** 61 min
- **Started:** 2026-11-04T08:51:00+01:00
- **Completed:** 2026-11-04T09:52:05+01:00
- **Tasks:** 3
- **Files modified:** 1 moved/renamed, 6 build/config files, 8 evidence files, 1 deferred-items.md

## Accomplishments

- **Task 1 blast-radius grep** (`grep -n 'compatPre22' kettle-compiler-plugin/build.gradle.kts`): showed only the four `compatSeamDirs` call sites for lines 19/20/21/22 plus two comment lines (the `deprecatedForRemovalCompilerApiOptIn` and line-22 comments) -- nothing inside `sourceSets.named("main")` and nothing in the `line = "24"` call, confirming default `main`/`test` and `testKt24` were never consumers of `compatPre22` and did not need re-running.
- Verified the earlier blocked attempt's four uncommitted edits matched this plan's documented starting state exactly (`git diff --numstat` returned exactly `3 0`, `1 0`, `8 0`; `kt23.txt`'s header diffed empty against `kt22.txt`'s first four lines), discarded them with `git restore`/`rm`, then split `compatPre22/RegistrarCompat.kt` into a new shared `compatPluginIdDirect` directory via `git mv` (100% rename, byte-identical content) and repointed lines 19/20/21/22's `compatSeamDirs` to it.
- Four splitdirect TOTAL lines, each diffed empty against Phase 111's own gate files, all measured **before** line 23 existed:
  - `splitdirect-testKt19.txt`: `TOTAL tests=579 failures=2 errors=0 skipped=0` (matches `gate-testKt19.txt`)
  - `splitdirect-testKt20.txt`: `TOTAL tests=593 failures=2 errors=0 skipped=0` (matches `gate-testKt20.txt`)
  - `splitdirect-testKt21.txt`: `TOTAL tests=598 failures=0 errors=0 skipped=0` (matches `gate-testKt21.txt`)
  - `splitdirect-testKt22.txt`: `TOTAL tests=629 failures=0 errors=0 skipped=0` (matches `gate-testKt22.txt`)
  - The working-tree fingerprint (`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`) stayed identical across all four runs, so the comparisons are valid.
- Config-cache dry-run across all six line tasks plus default `test`: `BUILD SUCCESSFUL`, zero configuration-cache problem lines.
- Task 2 wired `kettleKotlinLine23Version=2.3.21` / `kctfork-core-kt23 = 0.12.1`, a header-only `kt23.txt`, and the sixth `registerKotlinLineTestTask(line = "23", ...)` call (`compatPre22` + `compatKt20` + `compatPluginIdOverride`, no `contextParametersNeedFlag`/`holdsInContractNeedFlag`/`embeddableCompilerOnlyAtTestRuntime`). `compileMainKt23Kotlin`/`compileTestKt23Kotlin` succeeded on the first try with no opt-in-related warning or error, so the final `mainOptIns` set stayed `[unsafeDuringIrConstructionOptIn, deprecatedForRemovalCompilerApiOptIn]` and `testOptIns` stayed `[unsafeDuringIrConstructionOptIn]`, unchanged from the interfaces block's prediction. Widened the two compat-seam comment headers (`compatPre22/ir/IrCompat.kt`, `compatKt20/MessageCollectorCompat.kt`) from `...-2.2.x` to `...-2.3.x`, one comment-only `-`/`+` pair each.
- Task 3's real first `testKt23 --rerun` ran the whole shared suite: **`TOTAL tests=666 failures=32 errors=0 skipped=0`**.
  - Collision check: `grep -cE '<(failure|error) [^>]*AbstractMethodError'` across every `TEST-*.xml` returned **0**. Despite `testKt23RuntimeClasspath`'s dependency-tree print order listing plain `kotlin-compiler` before `kotlin-compiler-embeddable` (the same declared order line 22 had pre-fix), no collision manifested. **VERDICT: no collision -- knob not applied.** `build.gradle.kts` was not touched by this task.
  - Classification: all 32 failing testcases, across `ContextParameterAcceptanceTest` (8), `ContextParameterIrProbeTest` (6), `IrModuleExtractorTest` (6), `ResultValueClassRuntimeRoundTripTest` (2), `SuspendAbiConstructionAcceptanceTest` (4), and `SuspendExtensionRuntimeRoundTripTest` (6), carry the identical compiler diagnostic: `The feature "context parameters" is experimental and should be enabled explicitly ... '-Xcontext-parameters' ...`. All 32 classified `family=CONTEXT-PARAMETERS`. **`family=UNEXPLAINED` count: 0.** No `KETTLE-FINDING` entries, so `deferred-items.md` needed no new entry from this task.

## Task Commits

Each task was committed atomically:

1. **Task 1: Clear the blocked attempt's line-23 edits, split the non-override registrar into compatPluginIdDirect, and prove lines 19/20/21/22 unchanged** - `63e42c2d` (refactor) + `dacdadd8` (test)
2. **Task 2: Add the 2.3.21/kctfork 0.12.1 pins, a header-only kt23.txt, the line-23 call site, and compile it** - `572b3662` (build)
3. **Task 3: First real testKt23 run (no flags), classpath-collision check, and failure classification** - `7d7968f0` (test)

_Note: Task 1's acceptance criteria name a single refactor commit followed by a regression-evidence commit, matching plan 01's own precedent of splitting a rename-plus-wiring commit from its proof commit._

## Files Created/Modified

- `kettle-compiler-plugin/src/compatPluginIdDirect/kotlin/dev/kettle/plugin/RegistrarCompat.kt` - the pre-2.3 (non-override) `KettleCompilerPluginRegistrarBase`, moved out of `compatPre22` via `git mv`, byte-identical content (including its `// 1.9.x-2.2.x` comment)
- `kettle-compiler-plugin/src/compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt` - now the only file left in `compatPre22`; comment header widened to `1.9.x-2.3.x`
- `kettle-compiler-plugin/src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt` - comment header widened to `2.0.x-2.3.x`
- `kettle-compiler-plugin/build.gradle.kts` - lines 19/20/21/22 each gained `"compatPluginIdDirect"` in their `compatSeamDirs`; new `line = "23"` call site inserted between lines 22 and 24
- `gradle.properties` / `gradle/libs.versions.toml` - `kettleKotlinLine23Version=2.3.21` / `kctfork-core-kt23 = 0.12.1` pins
- `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` - header-only, byte-identical to `kt22.txt`'s first four lines
- `.planning/phases/112-kotlin-2-3-line/evidence/splitdirect-testKt{19,20,21,22}.txt` - post-split per-testcase JUnit extractions, each matching Phase 111's gate files
- `.planning/phases/112-kotlin-2-3-line/evidence/testKt23-first-signal.txt`, `testKt23-first-signal-classified.txt`, `kt23-classpath-check.txt` - the first real testKt23 signal, its per-family classification, and the collision measurement
- `.planning/phases/112-kotlin-2-3-line/deferred-items.md` - gained one new entry: `docs/version-configuration.md` also names `compatPre22` as the 1.9.x/2.0.x registrar seam, which is now stale after this split

## Decisions Made

See `key-decisions` in the frontmatter. In summary: the split-before-wire ordering (mirroring plan 01's own precedent) removed the `CLASSIFIER_REDECLARATION` collision the earlier blocked attempt hit, without needing to touch line 23's planned seam list; the line-23 opt-in set needed no adjustment from the interfaces block's prediction; and the classpath-collision knob was correctly left unapplied because the measured first run showed zero `AbstractMethodError`, even though the dependency-tree print order alone looked identical to line 22's pre-fix shape.

## Deviations from Plan

None - plan executed exactly as written. The only "re-plan" context is the plan's own documented history (an earlier attempt at the unrevised plan stopped at the Task 2 compile step on `CLASSIFIER_REDECLARATION`; this plan revision, committed before this executor run as `03d84ef0`, added the `compatPluginIdDirect` split ahead of the wiring to remove that collision). No deviation occurred during this execution of the revised plan itself.

## Re-plan note

An earlier attempt at this plan (before its `03d84ef0` revision) stopped at the Task 2 compile step: wiring `line = "23"` with `compatSeamDirs = listOf("compatPre22", "compatKt20", "compatPluginIdOverride")` directly against the then-current tree produced `CLASSIFIER_REDECLARATION`, because `compatPre22`'s plain (non-override) `RegistrarCompat.kt` and `compatPluginIdOverride`'s override-form `RegistrarCompat.kt` both declared `dev.kettle.plugin.KettleCompilerPluginRegistrarBase`, and line 23 needed both `compatPre22` (for its IR accessors) and `compatPluginIdOverride` (for the override) at once. That attempt left four uncommitted, line-23-only edits on disk with zero commits. This plan revision inserted a new Task 1 ahead of the wiring: move the plain registrar out of `compatPre22` into a new shared `compatPluginIdDirect` directory (consumed by lines 19-22 only), regression-prove the move byte-for-byte, and only then re-add the line-23 wiring (now collision-free, since `compatPre22` carries no `RegistrarCompat.kt` at all). This executor run carried out exactly that revised plan, confirming the fix: Task 2's compile succeeded on the first try with the originally-intended seam list.

## Issues Encountered

None. Both long-running Gradle test tasks that moved to background execution past the foreground poll's 600s timeout (`testKt22` and the first `testKt23` run) completed normally; their `BUILD` lines and JUnit XML were read from the background task output once each finished, per this project's own Gradle-watching convention (no `--stop`, no retry, poll until the `BUILD` line appears).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `testKt23` exists, compiles, and runs the whole shared suite on a real Kotlin 2.3.21 compiler over kctfork 0.12.1, with no per-line compiler flags threaded yet.
- The first-signal classification leaves exactly one open family, `CONTEXT-PARAMETERS` (32 failures), which plan 03 is expected to resolve by threading `contextParametersNeedFlag` for line 23, mirroring line 22's own decision in Phase 111.
- `kt23.txt` stays header-only; plan 03 is expected to add its decision blocks, and plan 04 (the phase's closing plan) adds the ledger entries and ticks `KTMATRIX-04`.
- `RuntimeBackingSpecBuilders.kt` remains uncommitted in the working tree (the user's own unrelated edit) and was never staged, stashed, or touched by any commit in this plan.
- `docs/version-configuration.md`'s stale compat-seam naming (now covering both `compatPre22` and `compatKt24`) is recorded in `deferred-items.md` for the CI/docs wrap-up phase; this plan's scope guard forbids touching `docs/**` directly.

## Self-Check: PASSED

- `git log --oneline` confirms all four cited commits (`63e42c2d`, `dacdadd8`, `572b3662`, `7d7968f0`) exist on `master`.
- `find kettle-compiler-plugin/src -name RegistrarCompat.kt` lists exactly two files: `src/compatPluginIdDirect/...` and `src/compatPluginIdOverride/...`; `find kettle-compiler-plugin/src/compatPre22 -type f` lists exactly `ir/IrCompat.kt`.
- `git show -M --summary --format= 63e42c2d` (the refactor commit) shows the rename at 100% similarity.
- All four `evidence/splitdirect-testKt{19,20,21,22}.txt` files exist and diff empty against Phase 111's `gate-testKt{19,20,21,22}.txt`.
- `evidence/testKt23-first-signal.txt`, `testKt23-first-signal-classified.txt`, and `kt23-classpath-check.txt` all exist; the classified file's `family=UNEXPLAINED` count is 0 and its `COUNTS` block sums to the first-signal file's `failures=32`.
- `grep -c 'line = "23"' kettle-compiler-plugin/build.gradle.kts` = 1; `grep -c 'registerKotlinLineTestTask(' kettle-compiler-plugin/build.gradle.kts` = 7.
- `./gradlew :kettle-compiler-plugin:testKt23 --dry-run --console=plain` = `BUILD SUCCESSFUL`.
- `git status --short` shows only the pre-existing, untouched `RuntimeBackingSpecBuilders.kt` edit; it appears in no commit made by this plan.
- `.planning/STATE.md`, `.planning/ROADMAP.md`, and `.planning/REQUIREMENTS.md` were not edited by this plan; `KTMATRIX-04` stays Pending.

---
*Phase: 112-kotlin-2-3-line*
*Completed: 2026-11-04*
