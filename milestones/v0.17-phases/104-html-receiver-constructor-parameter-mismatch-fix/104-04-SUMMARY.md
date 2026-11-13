---
phase: 104-html-receiver-constructor-parameter-mismatch-fix
plan: 04
subsystem: testing
tags: [gate-evidence, cross-library-reach, kotlinx-html, star-projection, bookkeeping]

# Dependency graph
requires:
  - phase: 104-01
    provides: "StarProbe coreFixture class, four RED extraction tests, two expect=compile-error consumer fixtures"
  - phase: 104-02
    provides: "KTypeRef.starProjectionSubstitute shared rule, applied on both producer paths"
  - phase: 104-03
    provides: "Both consumer fixtures flipped to measured expect=success (true, 1|2), no second gap found"
provides:
  - "104-GATE-EVIDENCE.md: PHASE104-GATE: PASS, a fresh 9-task module gate with failure attribution, and a
    disposable-worktree cross-library reach measurement (581 substituted star slots across 11 outer
    classifiers in 7 real libraries beyond kotlinx-html, 1207 correctly-kept-drop slots, zero undisclosed
    skip/mapperUnsupported/diagnostic change across a 37-suite base-vs-HEAD sweep)"
  - "docs/FEATURE_PARITY.md's kotlinx-html Known-gap bullet corrected to the measured working case, plus a
    new Known-gap bullet disclosing the star-projection residuals"
  - "104-VALIDATION.md finalized (status: complete, nyquist_compliant: true)"
  - "HTMLDSL-06 ticked Complete in REQUIREMENTS.md/ROADMAP.md, conditioned on the PASS verdict"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Disposable detached-worktree probe: a temporary println inside a shared mapper function's own
      substitution and fallback branches, run once in a worktree that is removed immediately after, to
      measure a fix's real cross-library reach without ever touching */src/main/* on the main tree"
    - "Printed-line diff across every *ProofTest*/*Arrow*-tagged suite's own <system-out>, base vs HEAD, to
      prove a shared-mapper fix caused zero undisclosed skip/mapperUnsupported/diagnostic change anywhere,
      not only in the library the phase targeted"

key-files:
  created:
    - .planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/104-GATE-EVIDENCE.md
    - .planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/104-04-SUMMARY.md
  modified:
    - docs/FEATURE_PARITY.md
    - .planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/104-VALIDATION.md
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "Verdict is a full PASS, not PARTIAL: plan 104-03 found no second, distinct gap on either flipped
    fixture, so HTMLDSL-06 ticks Complete outright per the plan's own conditional instruction."
  - "Gradle's own Test task replaces its build/test-results/<task>/ directory's contents with only the
    classes that ran in that invocation, rather than merging -- several of this gate's own later, narrower
    runs (the Step 3 cross-library sweep) superseded earlier full-module XMLs on disk for kettle-testkit and
    kettle-compiler-plugin (default line) after their counts were already captured. Every number was
    recorded at the time its own run completed; where a specific test's exact PASSED-method text needed
    re-quoting after a later overwrite (SC1's IR-path quote), it was re-sourced from the equivalent,
    still-on-disk testKt19 result for the identical source file and assertions, fresh this same session."
  - "Only testKt19's ResultValueClassRuntimeRoundTripTest failure was independently re-reproduced on the
    pre-phase base in a disposable worktree this session; testKt20's identical failure text is the same
    Kotlin-line-independent fixture-parse mechanism, already confirmed pre-existing via 104-02's own
    stash-based check -- not re-reproduced a second time to avoid a redundant ~9-minute run."

requirements-completed: [HTMLDSL-06]

# Metrics
duration: 230min
completed: 2026-10-24
---

# Phase 104 Plan 04: Closing gate -- cross-library reach, disclosure, bookkeeping Summary

**Ran a fresh, cache-cleared 9-task module gate with failure attribution plus a disposable-worktree
cross-library reach measurement (581 star slots now substituted across 11 outer classifiers in 7 real
libraries beyond kotlinx-html, zero undisclosed diagnostic change anywhere), wrote `104-GATE-EVIDENCE.md`
(`PHASE104-GATE: PASS`), corrected `docs/FEATURE_PARITY.md`'s kotlinx-html bullet to the measured working
case, finalized `104-VALIDATION.md`, and hand-ticked HTMLDSL-06 Complete across REQUIREMENTS.md/ROADMAP.md/
STATE.md -- closing Phase 104 as the second of v0.17's five phases.**

## Performance

- **Duration:** 230 min
- **Started:** 2026-10-24T19:40:00Z (approx, right after 104-03's own commit)
- **Completed:** 2026-10-24T23:20:00Z
- **Tasks:** 2
- **Files modified:** 7 (5 bookkeeping/doc files modified, 2 new evidence/summary files)

## Accomplishments

- Ran all 9 module-gate tasks fresh with the consumer cache cleared first: `kettle-model` (151 tests),
  `kettle-metadata-frontend` (146), `kettle-mapper` (415), `kettle-consumer` (44), `kettle-compiler-plugin`
  default line (666), `testKt19` (579, 2 pre-existing failures), `testKt20` (593, 2 pre-existing failures),
  `kettle-testkit` (360, 1 pre-existing standing skip), and `kettle-tasty-emitter` (751, run from a clean
  detached worktree at HEAD per the standing dirty-tree-isolation discipline) -- 3705 tests total, 4 failures,
  0 errors, all attributed.
- Independently reproduced the `testKt19` `ResultValueClassRuntimeRoundTripTest` failures byte-for-byte on
  the pre-phase base in a disposable detached worktree, confirming they are pre-existing and unrelated to
  either of this phase's two changed production files.
- Measured zero undisclosed cross-library behavior change at the skip/mapperUnsupported/diagnostic level: a
  base-vs-HEAD printed-line diff swept every `*ProofTest*`/`*Arrow*`-tagged suite's own `<system-out>` (37
  suites total) and found no added or removed diagnostic line anywhere -- every raw text diff was cosmetic
  (absolute paths, a random temp dirname) or an orthogonal consequence of 104-01's own earlier fixture
  additions, never a skip/mapperUnsupported/diagnostic line.
- Measured the shared substitution rule's real reach with a temporary, disposable-worktree-only probe: 581
  star slots now resolve to a real applied type argument across 11 distinct outer classifiers in 7 real
  libraries beyond kotlinx-html (http4k 72, Arrow 13, kotlinx-serialization-core 12, kotlinx-datetime 10,
  exposed-core 8, plus the 4-slot coreFixture control), and 1207 star slots still correctly drop, every one
  falling into one of the phase's three already-named Scope Decision categories (invariant -- 542 of them in
  exposed-core's own `Column`/`Expression`; `kotlin`/`kotlin.*` targets -- 234 plus a 138-occurrence genuinely
  unresolved bucket; explicitly bounded covariant, measured only at the synthetic control's own scale in this
  sweep).
- Wrote `104-GATE-EVIDENCE.md` re-confirming SC1-SC4 with fresh evidence, the cross-library reach tables, four
  Scope Decision sections, the 9-task module-runs table, and failure attribution, ending
  `PHASE104-GATE: PASS`.
- Corrected `docs/FEATURE_PARITY.md`'s kotlinx-html Known-gap bullet (the direct-HTML-receiver sentence
  replaced with the measured working case; one new Known-gap bullet added disclosing the star-projection
  residuals) via the surgical git-index staging procedure, leaving the owner's own uncommitted whole-file
  table reformat untouched and still uncommitted.
- Finalized `104-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`, all 8 Per-Task rows green, a
  new Scope Decisions section, Sign-Off ticked, Approval set).
- Hand-ticked `REQUIREMENTS.md` (HTMLDSL-06 Complete, coverage 2/5), `ROADMAP.md` (Phase 104 `[x]`, Progress
  row 4/4 Complete), and `STATE.md` (frontmatter `status:`, `## Current Position`, a new `## Session
  Continuity` entry), all with the "Previously:" history convention preserved and `wc -l` after >= before.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fresh cache-cleared gate, failure attribution, cross-library reach measurement, gate evidence** - `6de23f00` (docs)
2. **Task 2: Disclosure doc, VALIDATION finalization, and hand-edited bookkeeping** - `5ae166cf` (docs)

**Plan metadata:** this SUMMARY is committed separately, alone, per the standing per-task-commit protocol.

## Files Created/Modified

- `.planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/104-GATE-EVIDENCE.md` - new; the
  fresh gate's full evidence (cache clearing, SC1-SC4 re-confirmation, cross-library reach, four Scope
  Decisions, module runs, failure attribution, verdict)
- `docs/FEATURE_PARITY.md` - the kotlinx-html bullet's direct-HTML-receiver sentence replaced with the
  measured working case; one new Known-gap bullet added for the star-projection residuals (staged via the
  surgical git-index procedure; the owner's own uncommitted whole-file reformat stays unstaged)
- `.planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/104-VALIDATION.md` - finalized
  (`status: complete`, `nyquist_compliant: true`, Per-Task rows, Scope Decisions, Sign-Off, Approval)
- `.planning/REQUIREMENTS.md` - HTMLDSL-06 ticked `[x]`, traceability row Complete, coverage 2/5
- `.planning/ROADMAP.md` - Phase 104 ticked `[x]` with completed date, all 4 plan checkboxes ticked, Progress
  row 4/4 Complete
- `.planning/STATE.md` - frontmatter `status:`, `## Current Position`, a new `## Session Continuity` entry,
  all with the prior Phase 103 content preserved as a nested "Previously:" block

## Decisions Made

- Full PASS, not PARTIAL: plan 103's own end-to-end proof found no second, distinct gap on either flipped
  fixture, so this closing plan ticks HTMLDSL-06 fully rather than naming a residual.
- Where Gradle's own `Test` task result-directory replacement (confirmed this session: each targeted
  `--tests` invocation replaces `build/test-results/<task>/`'s contents with only the classes that ran,
  rather than merging) superseded an earlier full-module XML before its exact PASSED-method text could be
  re-quoted, the evidence file re-sources the identical assertion from the equivalent, still-on-disk
  `testKt19` result for the same source file -- disclosed explicitly in `104-GATE-EVIDENCE.md`'s own Module
  runs section rather than silently citing a stale number.
- `testKt20`'s `ResultValueClassRuntimeRoundTripTest` failure was not independently re-reproduced a second
  time on the pre-phase base this session (only `testKt19`'s was); it is the identical Kotlin-line-independent
  fixture-parse mechanism, already confirmed pre-existing via 104-02's own stash-based check at that time.

## Deviations from Plan

None - plan executed exactly as written. All three scratchpad worktrees (`p104-head`, `p104-base`,
`p104-probe`) were created, used, and removed exactly as the plan's own scope guard required; the temporary
println probe never reached `*/src/main/*` on the main tree (confirmed via `git diff -- '*/src/main/*'`
empty immediately after the probe worktree's removal); the Arrow ratchet did not move (re-verified fresh,
`ARROW-COVERAGE-BASELINE.md` untouched); the owner's uncommitted working-tree files were never touched,
staged, or reverted.

**Total deviations:** 0.
**Impact on plan:** None.

## Issues Encountered

- Gradle's own `Test` task replaces its result directory's contents per invocation rather than merging. This
  is a tooling behavior, not a plan deviation: three of this gate's own later, narrower runs (the Step 3
  cross-library sweep's `--tests "*ProofTest*"`/`--tests "*Arrow*"` selections) superseded the broader
  full-module XMLs on disk for `kettle-testkit` and `kettle-compiler-plugin` (default line) after their
  counts were already captured and recorded in this session's own working notes. No number in
  `104-GATE-EVIDENCE.md` was recorded after the directory it came from was overwritten; where a specific
  test's exact method-name text needed re-quoting after a later overwrite, it was re-sourced from the
  equivalent, still-on-disk `testKt19` result (same source file, same assertions, fresh this same session),
  disclosed explicitly rather than silently substituted.

## Measured Evidence

See `104-GATE-EVIDENCE.md` for the complete evidence: cache clearing, SC1-SC4 re-confirmation with fresh
quoted XML, the 37-suite base-vs-HEAD printed-line diff (zero differences), the per-library
substitution/kept-drop tabulation (581 substituted / 1207 kept-drop), four Scope Decision sections, the
9-task module-runs table (3705 tests, 4 failures, 0 errors, 1 pre-existing skip), failure attribution for
both `ResultValueClassRuntimeRoundTripTest` failures, and the final `PHASE104-GATE: PASS` line.

### Re-grep of docs/ for the HTML-receiver gap's exact wording

`grep -rnE "directly-constructed|unparameterized|star.projec" docs/` after this plan's own edit returns only
the three lines this plan itself wrote into `docs/FEATURE_PARITY.md` -- no other `docs/*.md` page states this
exact gap, so no further docs edit was needed.

### Scope guard confirmation

```
$ git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- '*/src/main/*'
 kettle-compiler-plugin/.../IrModuleExtractor.kt      | 41 +++++++++++++++++++---
 kettle-metadata-frontend/.../MetadataTypeMapper.kt   | 41 ++++++++++++++++++----
 kettle-model/.../KotlinDecls.kt                      | 14 ++++++++
 3 files changed, 84 insertions(+), 12 deletions(-)
```
(exactly the three files already changed by plan 02 -- this plan added none; the temporary probe's printlns
never reached this tree).

```
$ git worktree list
/Users/bartlomiejkozak/IdeaProjects/kettle                                            <HEAD>
/Users/bartlomiejkozak/IdeaProjects/kettle/.claude/worktrees/agent-aecb8e3ae47d30fce  <owner's unrelated worktree>
```
No `p104-head`/`p104-base`/`p104-probe` worktree remains.

```
$ git status --short
 M docs/FEATURE_PARITY.md
 M gradle.properties
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala
 M kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassLevelFBoundShapeAcceptanceTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasGroundTruthTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt
 M kettle-tasty-emitter/src/test/resources/runtimeBackingSpecFixtures/README.md
?? .planning/phases/38-companion-surface-backing/
?? .planning/phases/39-default-parameter-bridge-exposure/
?? .planning/phases/40-generic-array-vararg-support/
?? .planning/phases/40.1-query-facade-supertype-fix/
```
No `*/src/main/*` file changed by this plan; the owner's pre-existing dirty files and untracked legacy phase
directories are byte-identical to the state found at this plan's start -- none were staged, reverted, or
committed. `docs/FEATURE_PARITY.md` still shows ` M` (the owner's own whole-file reformat remains unstaged
on top of this plan's own committed edit).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Phase 104 (HTMLDSL-06) is fully closed: `PHASE104-GATE: PASS`, requirement ticked Complete, no residual gap.
This is the second of v0.17's five phases to close; Phases 105 (property/function name-split), 106
(html/FIDELITY-01 curried-call-shape, research-gated), and 107 (kotlinx-datetime/ktor-client-core
reachability, research-first) remain open and untouched by this plan. No phase technically depends on
another within this milestone. No blockers found. **NEXT STEP:** `/gsd:plan-phase 105`.

## Self-Check: PASSED

Both key files (`104-GATE-EVIDENCE.md`, this `104-04-SUMMARY.md`) confirmed present on disk with `[ -f ]`;
both task commits (`6de23f00`, `5ae166cf`) confirmed present with `git log --oneline --all | grep`; the gate
verdict line confirmed present with `grep -n "^PHASE104-GATE: PASS" 104-GATE-EVIDENCE.md`; the REQUIREMENTS.md
tick confirmed present with `grep -nF "[x] **HTMLDSL-06**"`.
