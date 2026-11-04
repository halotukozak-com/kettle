---
phase: 112-kotlin-2-3-line
plan: 03
subsystem: build
tags: [kotlin-compiler-plugin, gradle, kctfork, kotlin-2.3, context-parameters, holdsin-contract]

# Dependency graph
requires:
  - phase: 112-kotlin-2-3-line
    provides: "plan 02's testKt23 wiring (Kotlin 2.3.21/kctfork 0.12.1) and its first-signal classification (32/666 failures, all family=CONTEXT-PARAMETERS)"
provides:
  - "contextParametersNeedFlag = true on line 23's registerKotlinLineTestTask call, the exact Phase 111 mechanism reused verbatim"
  - "A measured, recorded decision that -Xallow-holdsin-contract threading is NOT NEEDED on line 23: a real kotlinc 2.3.21 smoke run compiles the vendored-Arrow holdsIn shape with zero diagnostics and no flag"
  - "kt23.txt's two decision blocks (context-parameters mirroring kt22.txt verbatim with substitutions; holdsIn stating the NOT NEEDED measurement)"
  - "A fresh no-regression proof: testKt19/20/21/22/24 and the default test task each reproduce Phase 111's gate baselines byte-for-byte after the flag threading"
affects: [112-04]

# Tech tracking
tech-stack:
  added: []
  patterns: ["Measure a per-line -X flag's kotlinc behaviour before threading a mechanism for it -- a NOT NEEDED verdict (real jar already accepts the construct unflagged) is a valid, fully-recorded outcome that adds zero new code, not a fallback for a failed THREAD attempt"]

key-files:
  created:
    - .planning/phases/112-kotlin-2-3-line/evidence/holdsin-contract-flag-smoke.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/flag-threading-targeted.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-testKt19.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-testKt20.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-testKt21.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-testKt22.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-testKt24.txt
    - .planning/phases/112-kotlin-2-3-line/evidence/regress-test-default.txt
  modified:
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt

key-decisions:
  - "Smoke-measured -Xallow-holdsin-contract on real kotlinc 2.3.21/2.4.21/2.5.0-Beta2 (not assumed): the no-flag compile of a holdsIn-contract fixture mirroring the vendored Arrow Option.kt shape succeeds on 2.3.21 with exit=0 and zero diagnostics, matching 2.4.21/2.5.0-Beta2's own no-flag success -- DECISION: NOT NEEDED on 2.3.21, no mechanism threaded. This matches plan 02's own first-signal classification, which found zero ARROW-HOLDSIN failures (all 32/666 failures were family=CONTEXT-PARAMETERS)."
  - "Threaded contextParametersNeedFlag = true onto line 23's registerKotlinLineTestTask call, reusing Phase 111's existing mechanism verbatim -- no change to contextParametersFlagArgs() or its six context-fixture helpers. All 8 ContextParameterAcceptanceTest cases pass on testKt23 with the flag on."
  - "Because the holdsIn decision came back NOT NEEDED, the plan's conditional steps 2-5 (the new holdsInContractNeedFlag parameter, KettleCompilation.compileFiles'/KettleEmittedClasspath.fromFiles' extraArgs threading, the three vendored-Arrow call sites) were correctly skipped -- only steps 1, 6, 7, 8 (with the context-parameter targeted class only) applied, per the plan's own branching for this outcome."
  - "kt22.txt was not retrofitted and not touched: the Arrow holdsIn family on kt22 stays an explicit, named Scope Decision for a later plan, per the plan's own objective text."

patterns-established:
  - "A per-line -X flag decision records its measured ANSWER/DECISION lines in an evidence file under .planning/phases/<phase>/evidence/, plus a short decision block in the line's own kt<NN>.txt header -- durable in two places regardless of whether the outcome threads a new mechanism or needs none."

requirements-completed: []  # KTMATRIX-04 stays Pending; only 112-04 (the phase's closing plan) ticks it.

# Metrics
duration: 74min
completed: 2026-11-04
---

# Phase 112 Plan 03: Thread the 2.3.x Flag Decisions Summary

**Measured -Xallow-holdsin-contract on real kotlinc 2.3.21/2.4.21/2.5.0-Beta2 (DECISION: NOT NEEDED -- holdsIn contracts already compile unflagged), threaded the inherited -Xcontext-parameters mechanism onto line 23 verbatim, and proved both are a strict no-op on every other line with a fresh six-way regression re-run.**

## Performance

- **Duration:** 74 min
- **Started:** 2026-11-04T09:52:00+01:00
- **Completed:** 2026-11-04T11:06:00+01:00
- **Tasks:** 3
- **Files modified:** 2 build/ledger files, 8 evidence files

## Accomplishments

- **Task 1 smoke measurement:** Downloaded real `kotlin-compiler-2.3.21.zip`/`2.4.21.zip`/`2.5.0-Beta2.zip` distributions and compiled a `holdsIn`-contract fixture mirroring the vendored Arrow `Option.kt` shape (`sealed interface Opt`, `object NoneOpt`, `inline fun Opt.onNone` with `callsInPlace` + `holdsIn` in its `contract { }` block) three ways per version: no flag, `-Xallow-holdsin-contract` on the fixture, and the flag on a plain unrelated file. All three versions compiled the no-flag case with **exit=0 and zero diagnostics** -- `-Xallow-holdsin-contract` is already redundant on 2.3.21, not merely on 2.4+. `DECISION: NOT NEEDED on 2.3.21 -- no flag, no mechanism`, matching plan 02's own first-signal classification (32/666 failures, all `family=CONTEXT-PARAMETERS`, zero `ARROW-HOLDSIN`).
- **Task 2 flag threading:** Added `contextParametersNeedFlag = true,` to the `line = "23"` `registerKotlinLineTestTask` call -- the single line this decision required, reusing Phase 111's existing mechanism with zero changes to `contextParametersFlagArgs()` or the six context-fixture helpers (confirmed via `git diff ... | grep -c contextParametersFlagArgs` = 0). Because the holdsIn decision was NOT NEEDED, the plan's conditional steps 2-5 (the new `holdsInContractNeedFlag` parameter, `compileFiles`/`fromFiles` `extraArgs` threading, the three vendored-Arrow call sites) were correctly skipped. `kt23.txt`'s header gained the context-parameters decision block (kt22.txt's own block with `2.2.x`->`2.3.x` and `testKt22`->`testKt23` substituted, confirmed byte-identical via `diff`) plus a short NOT-NEEDED holdsIn block citing the measurement. A targeted `testKt23 --tests ContextParameterAcceptanceTest --rerun` run (re-run once after an unrelated Gradle contention failure from an earlier launch-receipt race) came back **`TOTAL tests=8 failures=0 errors=0 skipped=0`**, all 8 cases PASSED.
- **Task 3 no-regression proof:** Fresh `--rerun` of `testKt19`/`testKt20`/`testKt21`/`testKt22`/`testKt24`/default `test`, each extracted from JUnit XML and diffed empty against Phase 111's own `gate-*.txt` baselines:
  - `regress-testKt19.txt`: `TOTAL tests=579 failures=2 errors=0 skipped=0` (matches)
  - `regress-testKt20.txt`: `TOTAL tests=593 failures=2 errors=0 skipped=0` (matches)
  - `regress-testKt21.txt`: `TOTAL tests=598 failures=0 errors=0 skipped=0` (matches)
  - `regress-testKt22.txt`: `TOTAL tests=629 failures=0 errors=0 skipped=0` (matches)
  - `regress-testKt24.txt`: `TOTAL tests=666 failures=0 errors=0 skipped=0` (matches)
  - `regress-test-default.txt`: `TOTAL tests=666 failures=0 errors=0 skipped=0` (matches)
  - The working-tree fingerprint (`git diff HEAD -- . ':(exclude).planning' | shasum -a 256`) stayed identical across the whole sequence, so every comparison is valid.
  - Config-cache dry-run (`testKt21`/`testKt23`/`testKt24 --dry-run`): `BUILD SUCCESSFUL`, zero `configuration cache problem`/`problems were found` lines.

## Task Commits

Each task was committed atomically:

1. **Task 1: Smoke-measure -Xallow-holdsin-contract and record the decision** - `57990c5c` (test)
2. **Task 2: Thread -Xcontext-parameters onto line 23; record both decisions in kt23.txt** - `67b78730` (test)
3. **Task 3: No-regression proof across testKt19/20/21/22/24 and default** - `0cb1da4a` (test)

## Files Created/Modified

- `kettle-compiler-plugin/build.gradle.kts` - `line = "23"` call gained `contextParametersNeedFlag = true,`
- `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` - header gained the context-parameters decision block (mirroring kt22.txt) and a NOT-NEEDED holdsIn block; still zero exclusion entries
- `.planning/phases/112-kotlin-2-3-line/evidence/holdsin-contract-flag-smoke.txt` - real kotlinc 2.3.21/2.4.21/2.5.0-Beta2 measurement, fixtures, exit codes, diagnostics, ANSWER lines, and the DECISION line
- `.planning/phases/112-kotlin-2-3-line/evidence/flag-threading-targeted.txt` - the 8/8 PASSED `ContextParameterAcceptanceTest` extraction on testKt23 with the flag threaded
- `.planning/phases/112-kotlin-2-3-line/evidence/regress-testKt{19,20,21,22,24}.txt`, `regress-test-default.txt` - fresh post-threading JUnit extractions, each matching Phase 111's gate files

## Decisions Made

See `key-decisions` in the frontmatter. In summary: the holdsIn flag decision rests on a real measurement rather than the plan's own stated "recommended outcome" (THREAD) -- the actual kotlinc behaviour diverged from the research's expectation, and the plan's own branching for a NOT NEEDED verdict was followed exactly (steps 1, 6, 7, 8 with only the context-parameter targeted class). The context-parameters decision needed no new measurement; it is Phase 111's own decision applied consistently per KTMATRIX-04's wording.

## Deviations from Plan

**1. [Rule 3 - Blocking] First targeted-test launch hit Gradle JUnit-result-aggregation contention, not a real failure**
- **Found during:** Task 2's targeted `testKt23 --tests ContextParameterAcceptanceTest --rerun` check
- **Issue:** An earlier background launch attempt (piped through a trailing `&`, which this project's own build-hygiene skill flags as a launch-receipt race) was still running when a second, correctly-backgrounded launch of the same test task started. Both processes raced on `build/test-results/testKt23/binary/in-progress-results-generic.bin`, producing `NoSuchFileException` then `EOFException` and two `BUILD FAILED` lines in one log, even though all 8 `ContextParameterAcceptanceTest` cases that did run showed `PASSED`.
- **Fix:** Confirmed via `ps aux` that only the shared idle Gradle daemon remained (no stray client), then re-ran the same targeted test alone with no concurrent launch.
- **Verification:** Clean re-run: `BUILD SUCCESSFUL`, `TOTAL tests=8 failures=0 errors=0 skipped=0`.
- **Files modified:** none (no source change; a re-run, not a fix to code).

---

**Total deviations:** 1 auto-fixed (1 blocking, a Gradle-launch race recognized per this project's own parallel-builds guidance)
**Impact on plan:** No impact on scope or correctness -- the race was in test-run tooling, not in the threaded flag; the clean re-run's result is what the evidence file records.

## Issues Encountered

None beyond the Task 2 Gradle-contention race documented above, which resolved on a clean re-run.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Line 23 now carries `contextParametersNeedFlag = true` through the inherited mechanism, and the measured `-Xallow-holdsin-contract` decision (NOT NEEDED) is recorded in both the Gradle comment-adjacent evidence file and `kt23.txt`'s header.
- `kt23.txt` still carries zero exclusion entries; plan 04 (the phase's closing plan) is expected to populate the ledger from a fresh `testKt23` run with the context-parameters flag now on, and to tick `KTMATRIX-04`.
- Every other line (19/20/21/22/24) and the default build reproduce Phase 111's own gate baselines byte-for-byte after this plan's changes, so the flag threading is proven invisible everywhere except line 23.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` remains uncommitted in the working tree (the user's own unrelated edit) and was never staged, stashed, or touched by any commit in this plan.
- The kt22 Arrow-`holdsIn` retrofit stays an explicit, deferred Scope Decision (per this plan's own objective text and plan 02's `deferred-items.md`), not fixed here.

## Self-Check: PASSED

- `git log --oneline` confirms all three cited commits (`57990c5c`, `67b78730`, `0cb1da4a`) exist on `master`, each directly after plan 02's final commit `df61bb15`.
- `.planning/phases/112-kotlin-2-3-line/evidence/holdsin-contract-flag-smoke.txt` exists; `grep -E '^(ANSWER|UNMEASURED) '` lists all three versions and `grep -c '^DECISION: '` = 1.
- `.planning/phases/112-kotlin-2-3-line/evidence/flag-threading-targeted.txt` exists; its first line reads `TOTAL tests=8 failures=0 errors=0 skipped=0`.
- All six `regress-*.txt` files exist and diff empty against Phase 111's own `gate-*.txt` files (re-confirmed in this session).
- `grep -c 'contextParametersNeedFlag = true' kettle-compiler-plugin/build.gradle.kts` = 2 (lines 22 and 23); `grep -c 'holdsInContractNeedFlag = true'` = 0 (NOT NEEDED, as decided).
- `git diff --stat df61bb15..HEAD -- docs .github buildSrc README.md 'kettle-*/src/main' kettle-compiler-plugin/src/compatPre22 kettle-compiler-plugin/src/compatKt19 kettle-compiler-plugin/src/compatKt20 kettle-compiler-plugin/src/compatKt24 kettle-compiler-plugin/src/compatPluginIdOverride kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` is empty.
- `git status --short` shows only the pre-existing, untouched `RuntimeBackingSpecBuilders.kt` edit; it appears in no commit made by this plan.
- `.planning/STATE.md`, `.planning/ROADMAP.md`, and `.planning/REQUIREMENTS.md` were not edited by this plan; `KTMATRIX-04` stays Pending.

---
*Phase: 112-kotlin-2-3-line*
*Completed: 2026-11-04*
