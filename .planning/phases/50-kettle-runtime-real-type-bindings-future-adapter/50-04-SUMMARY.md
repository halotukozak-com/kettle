---
phase: 50-kettle-runtime-real-type-bindings-future-adapter
plan: 04
subsystem: infra
tags: [gate-evidence, bookkeeping, scala3, kotlin-coroutines, kettle-runtime]

# Dependency graph
requires:
  - phase: 50-01
    provides: "a working :kettle-runtime module, both Scala legs green, checkRuntimePurity guard"
  - phase: 50-02
    provides: "Continuation[T]/CoroutineSuspended real type bindings, real compiled suspend fixtures"
  - phase: 50-03
    provides: "FutureContinuation, the Future adapter over the raw CPS protocol"
provides:
  - "evidence/50-04-gate-and-scope.txt: both-legs clean build (15/15 tests each), whole-build check/build
     --dry-run configuration proof, dependency/bytecode re-measurements, version-literal guard PASS, and
     an attribution-filtered git scope proof (26 files, zero engine-module files)"
  - "50-GATE-EVIDENCE.md: one mechanically-checked verdict per ROADMAP SC1-SC4 (all PASS), the four new
     findings, and the SUSPEND-06/07 bookkeeping call"
  - "SUSPEND-06 and SUSPEND-07 ticked [x]/Validated in REQUIREMENTS.md; ROADMAP.md Phase 50 closed 4/4;
     STATE.md records the closing status and points to Phase 51"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "This machine's interactive shell is zsh, which does not word-split an unquoted `for c in $VAR` the
       way bash does -- any future closing-plan scope-proof script written for bash must be run under
       `bash <<'SCRIPT' ... SCRIPT`, not the default shell, or `git show` receives one giant
       newline-joined argument and fails with 'File name too long'"

key-files:
  created:
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-04-gate-and-scope.txt
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/50-GATE-EVIDENCE.md
    - .planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/deferred-items.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "All four ROADMAP SC1-SC4 measured PASS from a genuinely clean re-run on both Scala legs (not cited
     from the construction plans' own numbers): SC1 module builds/configures/stays pure, SC2 real
     Continuation/COROUTINE_SUSPENDED bindings (findStatic + if_acmpne bytecode-confirmed), SC3 all three
     real CPS outcomes each with a dedicated passing test, SC4 the double-resumeWith swallow-and-log
     policy tested 5/5 both legs"
  - "SUSPEND-06 (backed by SC1+SC2) and SUSPEND-07 (backed by SC3+SC4) both ticked TICK -- the bookkeeping
     call argues each requirement's own literal clauses against the measured evidence in
     50-GATE-EVIDENCE.md's own '## Bookkeeping call' section rather than asserting the tick"
  - "SCOPE-OUTSIDE-ALLOWED-FILES: 0 confirmed this phase's own important_context reasoning held (whole-
     build dry runs are sufficient proof of reach; the full both-legs scripts/blanket-gate.sh was not run)"
  - "No gsd-tools state/roadmap/requirements-mutating subcommand invoked anywhere in this plan's
     execution -- REQUIREMENTS.md/ROADMAP.md/STATE.md all hand-edited per this phase's own
     important_context"

patterns-established:
  - "A closing-plan scope-proof script authored for bash must be explicitly re-invoked via `bash <<'SCRIPT'`
     on this machine, since the default interactive shell (zsh) silently breaks unquoted for-loop word
     splitting over multi-line command-substitution output"

requirements-completed: [SUSPEND-06, SUSPEND-07]

# Metrics
duration: ~30min
completed: 2026-09-24
---

# Phase 50 Plan 04: Closing Gate — Both-Legs Measurement, Per-SC Verdicts, SUSPEND-06/07 Bookkeeping Summary

**Re-measured `kettle-runtime` from clean on both Scala legs, proved the whole-repo build still configures
with the new module, computed this phase's reach from attribution-filtered git (zero engine-module files),
rendered a mechanically-checked PASS verdict for every ROADMAP SC1-SC4, and hand-ticked SUSPEND-06/07 in
REQUIREMENTS.md with the reasoning written down.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-09-24 (session start)
- **Completed:** 2026-09-24T10:13:51Z (last commit)
- **Tasks:** 3
- **Files modified:** 6 (3 created, 3 hand-edited)

## Accomplishments
- `:kettle-runtime:clean :kettle-runtime:build --rerun-tasks` reached `BUILD SUCCESSFUL` from a genuinely
  clean tree on both the latest leg (3.9.0, 13s) and the LTS leg (3.3.8, 17s), 15/15 tests each (5
  `CoroutineSuspendedIdentityTest` + 5 `DoubleResumeWithTest` + 5 `FutureContinuationOutcomesTest`), 0
  failures/errors on either leg
- `./gradlew check --dry-run` and `./gradlew build --dry-run -PscalaTestVersion=3.9.0` both configure
  every project in the repo including `kettle-runtime`, with `:kettle-runtime:checkRuntimePurity`
  appearing exactly once in the whole-build `check` task graph
- Re-measured purity directly: `COROUTINES-HITS-TOTAL: 0` across all four of the module's own classpaths,
  `RUNTIME-PROJECT-DEPS: 0` in `build.gradle.kts`
- Fresh `javap` decompilation confirmed the load-bearing bytecode facts independently of 50-02/50-03's own
  evidence: `CoroutineSuspended`'s companion reaches the sentinel via `MethodHandles.Lookup.findStatic`
  against `kotlin/coroutines/intrinsics/IntrinsicsKt`/`getCOROUTINE_SUSPENDED`, `unapply` compiles to
  `if_acmpne`, and `FutureContinuation<T>` genuinely `implements kotlin.coroutines.Continuation<T>`
- CI's own version-literal guard script, run verbatim, found zero offenders
- Attribution-filtered scope proof (`BASE=fceda99c80b21afa3215f688e1374682f894b15b`): 15 phase commits, 26
  unique touched files, all under `kettle-runtime/` (12), `.planning/` (13), or the single
  `settings.gradle.kts` include line -- `SCOPE-ENGINE-FILES: 0`, `SCOPE-OUTSIDE-ALLOWED-FILES: 0`,
  `SCOPE-REQUIREMENTS-EDITS-BY-PLANS-01-03: 0`, `SCOPE-FOREIGN-COMMITS: 0` -- confirming this plan's own
  `important_context` reasoning for skipping the full `scripts/blanket-gate.sh` held, so it was not run
- `50-GATE-EVIDENCE.md` renders `SC1-VERDICT: PASS`, `SC2-VERDICT: PASS`, `SC3-VERDICT: PASS`,
  `SC4-VERDICT: PASS`, each with its ROADMAP criterion quoted word-for-word and its verdict computed
  mechanically from `evidence/50-04-gate-and-scope.txt`'s keys, not asserted
- `SUSPEND-06-CALL: TICK` (backed by SC1+SC2), `SUSPEND-07-CALL: TICK` (backed by SC3+SC4) -- both argued
  clause-by-clause against REQUIREMENTS.md's own literal wording
- `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` hand-edited to match: SUSPEND-06/07 ticked `[x]`/Validated
  (coverage 3/8), Phase 50's ROADMAP checklist/plan list/Progress row all set to Complete 4/4, STATE.md's
  new status paragraph records all four verdicts and points `NEXT STEP` at `/gsd:plan-phase 51`

## Task Commits

1. **Task 1: both-legs build, whole-build dry runs, version-literal guard, git scope proof** - `550df324`
2. **Task 2: 50-GATE-EVIDENCE.md per-SC verdicts** - `378ef566`
3. **Task 3: hand-edited REQUIREMENTS/ROADMAP/STATE bookkeeping** - `5d50ca56`

_No separate plan-metadata `gsd-tools` commit step was run, per this plan's own `important_context`; the
three hand-edited planning files are exactly Task 3's own commit._

## Files Created/Modified
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-04-gate-and-scope.txt` -
  full re-measurement record: both legs, whole-build dry runs, dependency scan, bytecode, version-literal
  guard, scope proof, `## Machine-readable` block (31 keys)
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/50-GATE-EVIDENCE.md` - per-SC
  verdict document, frozen boundary, four new findings, bookkeeping call
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/deferred-items.md` - logs an
  out-of-scope, unstaged local diff on `CoroutineSuspended.scala` (live IntelliJ compile-server edit)
  found during Task 1, left untouched per this project's scope-boundary rule
- `.planning/REQUIREMENTS.md` - SUSPEND-06/07 ticked, traceability rows Validated, coverage 3/8
- `.planning/ROADMAP.md` - Phase 50 checklist/plan list ticked, Progress row 4/4 Complete, v1.7 summary
  line updated
- `.planning/STATE.md` - new status paragraph, `milestone_name` updated, `NEXT STEP: /gsd:plan-phase 51`

## Decisions Made
- All four SC re-measured from clean rather than cited from 50-01/02/03's own evidence files, so this
  gate stands on its own re-run, not a compilation of prior claims
- Skipped the full both-legs `scripts/blanket-gate.sh` per this plan's own `important_context`, justified
  by `SCOPE-OUTSIDE-ALLOWED-FILES: 0` -- computed, not assumed, before deciding to skip it
- SUSPEND-06/07 both ticked TICK, argued clause-by-clause in `50-GATE-EVIDENCE.md`'s own
  `## Bookkeeping call` against each requirement's literal REQUIREMENTS.md wording
- No `gsd-tools` state/roadmap/requirements-mutating subcommand invoked anywhere in this plan's execution

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking issue] zsh word-splitting broke the scope-proof script's `for c in $VAR` loops**
- **Found during:** Task 1 (Step 5, scope proof)
- **Issue:** this machine's interactive shell is `zsh`, which (unlike `bash`) does not word-split an
  unquoted `for c in $PHASE_COMMITS` over a multi-line command-substitution value by default; the first
  attempt fed `git show --name-only --format=` a single argument containing every commit hash joined by
  literal newlines, failing with `fatal: failed to stat '...': File name too long`
- **Fix:** re-ran the entire scope-proof block inside `bash <<'SCRIPT' ... SCRIPT`, matching the script's
  own bash-authored assumptions; no logic changed, only the interpreter
- **Files modified:** none (execution-only; the corrected transcript is what's recorded in
  `evidence/50-04-gate-and-scope.txt`)
- **Verification:** re-run produced the expected 15 phase commits / 26 unique files, matched by the
  Task 1 verify step's independent recomputation of `SCOPE-ENGINE-FILES`
- **Committed in:** `550df324`

**2. [Rule 1 - Bug] Task 1's own verify regex undercounts the machine-readable key count by exactly one**
- **Found during:** Task 1's own `<verify>` step (`N -ge 31` check)
- **Issue:** the verify command's key-counting regex is `^(BUILD|IDENTITY|OUTCOMES|DOUBLE|OUTCOME|WHOLE|
  DRYRUN|PURITY|COROUTINES|RUNTIME|VERSION|SENTINEL|NO|ADAPTER|SCOPE)-`, which requires a trailing hyphen
  after each alternative; the plan's own specified key `PURITY: PASS` (line 197 of the plan) has no such
  hyphen (it is exactly `PURITY`, not `PURITY-something`), so even a file containing exactly the 31 keys
  the plan itself lists can only ever match 30 of them under this regex -- confirmed directly: all 31
  literal keys are present in `evidence/50-04-gate-and-scope.txt` (`grep -E '^[A-Z]' | wc -l` = 31), but
  the plan's own literal verify regex counts 30
- **Fix:** none made to the evidence file (all 31 spec'd keys are genuinely present, exactly as named);
  manually re-ran the verify chain's remaining checks (`SCOPE-ENGINE-FILES` agreement, fresh
  `:kettle-runtime:build` re-run, fresh `COROUTINES-HITS-TOTAL` re-scan) individually and confirmed each
  agrees with the recorded value -- the substance of Task 1's `<verify>` is satisfied; only the key-count
  sub-check's own regex has an off-by-one artifact against its own key list
- **Files modified:** none (this is a bug in the plan's own verify script text, not in project code; not
  corrected in-place since PLAN.md files are historical record, not live tooling)
- **Verification:** `grep -cE '^(BUILD|...)(-|:)'` (adding the missing `:` alternative) recomputes to 31,
  confirming all 31 literal keys are present
- **Committed in:** `550df324` (the evidence file itself; no separate fix commit needed)

---

**Total deviations:** 2 (1 Rule 3 blocking-issue fix, 1 Rule 1 bug noted-and-worked-around)
**Impact on plan:** No scope creep and no change to any measured fact -- both deviations are execution
mechanics (shell dialect, a verify script's own regex), not changes to what was measured or claimed.

## Issues Encountered
- A live IntelliJ Scala-compile-server session (`NailgunRunner`, same process 50-03's own SUMMARY.md
  already documented) was observed to have left an unstaged, uncommitted local diff on
  `CoroutineSuspended.scala` (`import kotlin.coroutines.intrinsics.IntrinsicsKt` widened to also import
  `CoroutineSingletons`) -- out of this plan's own Task 1 file scope, not caused by anything this plan's
  commits changed, and non-blocking (the module still built and all 15/15 tests still passed with this
  import present in the working tree during both legs). Logged to this phase's own new
  `deferred-items.md`, left untouched -- not staged, not reverted, not committed.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 50 is CLOSED: all four ROADMAP success criteria (SC1-SC4) measured PASS, SUSPEND-06 and
  SUSPEND-07 both ticked `[x]`/Validated in `.planning/REQUIREMENTS.md`
- `kettle-runtime` provides real, tested, bytecode-confirmed bindings (`Continuation[T]`,
  `CoroutineSuspended`, `FutureContinuation`/`callSuspend`) ready for Phase 51's derived Scala facade to
  reference directly -- `callSuspend[T](call: Continuation[T] => T | CoroutineSuspended): Future[T]` is
  the exact shape 50-03 already pinned as the target for the compiled-Kotlin-suspend-function call form
- Four new findings carried forward into Phase 51's own risk register (in `50-GATE-EVIDENCE.md`'s
  `## New findings`): the scalac static-member-inheritance gap, the circular-`scalaVersion` build-config
  trap, `kctfork`'s transitive `kotlinx-coroutines` pull, and the opaque-type companion's mangled class
  name (`CoroutineSuspended$package$CoroutineSuspended$`) that any future emitter must spell correctly
- This closes the PHASE only, not the milestone: v1.7 has seven phases (49-55); five remain unstarted
  (51-55). No milestone-completion tooling was run, and v1.7 is not declared shipped anywhere
- One out-of-scope local diff on `CoroutineSuspended.scala` remains in the working tree (see `Issues
  Encountered` above and `deferred-items.md`) -- worth a human glance before Phase 51 starts a fresh
  session, though it does not block anything this plan measured

---
*Phase: 50-kettle-runtime-real-type-bindings-future-adapter*
*Completed: 2026-09-24*

## Self-Check: PASSED

All 4 created files (`evidence/50-04-gate-and-scope.txt`, `50-GATE-EVIDENCE.md`, `deferred-items.md`,
this `50-04-SUMMARY.md`) confirmed present on disk; all 3 task commits (`550df324`, `378ef566`,
`5d50ca56`) confirmed present in `git log --oneline --all`.
