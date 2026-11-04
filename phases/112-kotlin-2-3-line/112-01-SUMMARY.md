---
phase: 112-kotlin-2-3-line
plan: 01
subsystem: build
tags: [kotlin-compiler-plugin, gradle, compat-seam, kctfork, kotlin-2.3]

# Dependency graph
requires:
  - phase: 111-kotlin-2-2-opt-in-flag-decision
    provides: testKt24 and default test 666/0 baselines, the opt-in-flag-threading mechanism used by registerKotlinLineTestTask
provides:
  - "src/compatPluginIdOverride, a compat-seam directory shared by the current line and (starting plan 02) the 2.3.x line"
  - "A re-measured jar-fact record (evidence/kt23-jar-probe.txt) confirming the 2.2->2.3 getPluginId() cliff and 2.3.21's other seam facts"
  - "Proof that the compat-seam split is a strict no-op on both of its pre-existing consumers"
affects: [112-02, 112-03, 112-04]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Shared compat-seam directory split: an override-form RegistrarCompat.kt lives in one directory consumed by two Gradle source-set/task wiring sites, instead of being duplicated per line"]

key-files:
  created:
    - kettle-compiler-plugin/src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt
    - .planning/phases/112-kotlin-2-3-line/evidence/kt23-jar-probe.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/split-testKt24.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/split-test-default.txt
    - .planning/phases/112-kotlin-2-3-line/deferred-items.md
  modified:
    - kettle-compiler-plugin/build.gradle.kts

key-decisions:
  - "Confirmed via fresh javap re-probe (not research claim): CompilerPluginRegistrar.getPluginId() is absent in 2.2.21, abstract in both 2.3.21 and 2.4.21 -- the override-form registrar is required starting at 2.3.0, matching the plan's premise."
  - "Took the shared-directory split over a standalone compatKt23 copy, per the plan's research-open-question decision: one extra call-site edit plus a --rerun proof, instead of permanent file duplication."

patterns-established:
  - "Jar-fact re-probe before a compat-seam change: javap/unzip -l against the real downloaded compiler jar, never trusting a research doc's claim."

requirements-completed: []  # KTMATRIX-04 stays Pending; only 112-04 (the phase's closing plan) ticks it.

# Metrics
duration: 28min
completed: 2026-11-04
---

# Phase 112 Plan 01: Compat-Seam Split Summary

**Moved the override-form `KettleCompilerPluginRegistrarBase` out of `src/compatKt24` into a new shared `src/compatPluginIdOverride` directory, wired both of its pre-existing consumers (default `main` and line 24's test task) to it, and proved the move a strict no-op via fresh `testKt24`/default `test` reruns matching Phase 111's 666/0 baselines byte-for-byte.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-11-04T07:09:08Z
- **Completed:** 2026-11-04T07:37:07Z
- **Tasks:** 3
- **Files modified:** 2 (1 moved/renamed, 1 build script) plus 4 new evidence/bookkeeping files

## Accomplishments
- Re-probed the real 2.2.21/2.3.21/2.4.21 `kotlin-compiler` jars and the kctfork 0.12.1 artifacts via `javap`/`unzip -l`, confirming the `getPluginId()` cliff lands exactly at 2.3.0 (2.2.21 has no such member; both 2.3.21 and 2.4.21 declare it `public abstract`), and that 2.3.21 carries the old `IrFunction` per-field accessors alongside the new `getParameters()`, with `MessageCollectorAccess` and `CompilerConfiguration$Internals` both absent.
- Split the override-form registrar out of `compatKt24` into `src/compatPluginIdOverride`, updating the comment from a "2.2+" to a "2.3+" claim to match the measured cliff.
- Wired both pre-existing consumers of the old location: the default `main` source set's `kotlin.srcDir(...)` list and line 24's `registerKotlinLineTestTask(... compatSeamDirs = ...)` call, each now also including `compatPluginIdOverride`.
- Proved zero regression: fresh `--rerun` of both `testKt24` (666/0, 11m 38s) and default `test` (666/0, 11m 31s), each diffed byte-for-byte empty against Phase 111's `gate-testKt24.txt`/`gate-test-default.txt`. A `--dry-run` across `testKt24`/`test`/`testKt22` found zero configuration-cache problem lines.

## Task Commits

Each task was committed atomically:

1. **Task 1: Re-probe the real 2.2.21/2.3.21/2.4.21 compiler jars and kctfork 0.12.1** - `01c71e36` (test)
2. **Task 2: Move the override RegistrarCompat.kt and point both consumers at it** - `37d2ea6c` + `c3fbf3e5` (refactor, split across two commits -- see Deviations)
3. **Task 3: Regression proof -- fresh testKt24 and default test, diffed against Phase 111 baselines** - `545d1082` (test)

**Plan metadata:** `d6ee243d` (docs: record the docs/version-configuration.md deferred item)

## Files Created/Modified
- `kettle-compiler-plugin/src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt` - the override-form `KettleCompilerPluginRegistrarBase`, moved out of `compatKt24`, comment updated to the measured "2.3+" cliff
- `kettle-compiler-plugin/build.gradle.kts` - default `main` source set and the `line = "24"` `registerKotlinLineTestTask` call both now also list `compatPluginIdOverride`
- `.planning/phases/112-kotlin-2-3-line/evidence/kt23-jar-probe.txt` - the Task 1 jar-fact re-probe record
- `.planning/phases/112-kotlin-2-3-line/evidence/split-testKt24.txt`, `split-test-default.txt` - Task 3's post-split per-testcase JUnit extractions
- `.planning/phases/112-kotlin-2-3-line/deferred-items.md` - handoff note for the CI/docs wrap-up phase (see Deviations)

## Decisions Made
- The override registrar's cliff comment now says "2.3+" (measured), not "2.2+" (the prior file's own claim, which predates this phase and was never re-verified against 2.2.21 directly until this plan's Task 1).
- Shared-directory split chosen over a `compatKt23` copy, per the plan's own stated research-open-question resolution.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Split Task 2's commit in two after a multi-pathspec `git add` aborted silently**
- **Found during:** Task 2 (moving RegistrarCompat.kt and wiring both consumers)
- **Issue:** A single `git add` invocation listed three pathspecs, one of which (the old, now-renamed `compatKt24/.../RegistrarCompat.kt` path) no longer existed on disk after `git mv`. Git aborted the whole `add` with `fatal: pathspec ... did not match any files` before staging any of the three paths. Because `git mv` had already staged the rename, the resulting commit (`37d2ea6c`) captured only the bare rename -- not the comment edit (2.2+ -> 2.3+) or either `build.gradle.kts` wiring line, leaving them as unstaged working-tree edits.
- **Fix:** Re-diffed the working tree to confirm the two pending edits were exactly the intended comment change and the two `compatPluginIdOverride` wiring lines (no drift), then staged and committed them in a second commit (`c3fbf3e5`).
- **Verification:** `git diff --stat 01c71e36..c3fbf3e5` shows exactly the two intended files (the moved `RegistrarCompat.kt` and `build.gradle.kts`), matching Task 2's acceptance criteria when read across both commits; re-ran the full acceptance-criteria grep set against the final tree and all passed.
- **Files modified:** `kettle-compiler-plugin/src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt`, `kettle-compiler-plugin/build.gradle.kts`
- **Committed in:** `c3fbf3e5`

---

**Total deviations:** 1 auto-fixed (1 blocking, git-tooling only)
**Impact on plan:** No source or test behavior affected; Task 2's intended end state was reached exactly, split across two commits instead of one. The combined diff across both commits matches the plan's acceptance criteria precisely.

## Issues Encountered
None beyond the Task 2 commit-splitting issue documented above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `src/compatPluginIdOverride` exists, is consumed by both the default `main` source set and line 24's test task, and both are regression-proven at 666/0 against Phase 111's baselines.
- Line 23 is NOT wired (`grep -c 'line = "23"' kettle-compiler-plugin/build.gradle.kts` = 0) -- plan 112-02 owns that.
- KTMATRIX-04 is left Pending; only plan 112-04 (the phase's closing plan) ticks it.
- `docs/version-configuration.md`'s stale "compatKt24 is the only current-line compat seam" description is logged in `deferred-items.md` for the CI/docs wrap-up phase, per this plan's scope guard (no `docs/**` edits in this plan).

## Self-Check: PASSED
- `git log --oneline` confirms all five cited commits (`01c71e36`, `37d2ea6c`, `c3fbf3e5`, `545d1082`, `d6ee243d`) exist on `master`.
- `find kettle-compiler-plugin/src -name RegistrarCompat.kt` lists exactly two files: `src/compatPre22/...` and `src/compatPluginIdOverride/...`.
- `.planning/phases/112-kotlin-2-3-line/evidence/kt23-jar-probe.txt`, `split-testKt24.txt`, `split-test-default.txt`, and `deferred-items.md` all exist on disk.
- `diff` of both split evidence files against Phase 111's gate files is empty; both report `TOTAL tests=666 failures=0 errors=0 skipped=0`.
- `grep -c 'line = "23"' kettle-compiler-plugin/build.gradle.kts` = 0.

---
*Phase: 112-kotlin-2-3-line*
*Completed: 2026-11-04*
