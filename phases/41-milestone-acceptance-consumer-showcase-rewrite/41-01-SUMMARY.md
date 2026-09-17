---
phase: 41-milestone-acceptance-consumer-showcase-rewrite
plan: 01
subsystem: testing
tags: [http4k, kotlinx-datetime, scala3, tasty, dotc, spike, reified-generics, companion-backing]

# Dependency graph
requires:
  - phase: 40.1-query-facade-supertype-fix
    provides: "QUERYFACADE-01 (Query$ supertype fix) -- the precondition that made this plan's arm C measurement of Lens EXTRACTION meaningful"
  - phase: 40-generic-array-vararg-support
    provides: "VARARG-01 (real routes(vararg ...) via @targetName disambiguation) -- unblocks the SC3 swap wave 41-02 owns"
provides:
  - "41-WORKAROUND-SWEEP.md: a 10-row inventory of every workaround/route-around in Main.scala (not just the 5 ROADMAP-named ones), each with file:line, what it routes around, in-scope tag, and owning plan"
  - "41-SPIKE.md: three measured VERDICT lines (A, B, C) that plans 41-02 through 41-05 branch on"
  - "A NEW, previously-unmeasured engine finding: org.http4k.lens.Path.of(...)'s own real JVM execution throws NoSuchMethodError on Path$.of -- a companion-backing-family defect, never before executed by any committed test"
  - "A refinement of 41-RESEARCH.md's own Body.auto() prediction: Kettle's mapper already refuses reified-type-parameter functions at derivation time (FUTURE-01), not merely at runtime as predicted"
  - "A second NEW finding: AutoMarshallingJson.json(...)'s non-inline alternative is also blocked, by the same any-overload-forces-completion mechanism already tracked for okio.ByteString, newly manifesting via a sibling json(WsMessage$Companion) overload"
affects: [41-02-milestone-acceptance-consumer-showcase-rewrite, 41-03-milestone-acceptance-consumer-showcase-rewrite, 41-04-milestone-acceptance-consumer-showcase-rewrite, 41-05-milestone-acceptance-consumer-showcase-rewrite]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Wave-0 throwaway spike (probe file compiled/run/deleted, only written verdicts + transcripts persist) mirroring 34-01-PLAN.md's own precedent, applied to two independent real-jar risks in one plan"
    - "Splitting a single Kotlin JUnit spike object into two independent objects when co-located private vals would otherwise mask one finding behind another's shared <clinit>"

key-files:
  created:
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-WORKAROUND-SWEEP.md
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-a-clock.txt
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-c-lens-read.txt
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-b-format-jackson.txt
  modified: []

key-decisions:
  - "VERDICT A: RED -- Clock.System.now().toLocalDateTime(zone) still hits the real, still-open LocalDateTimeKt$package/TimeZoneKt$package toplevel-name collision; confirmed present, not new. 41-03 substitutes the already-proven atStartOfDayIn/toInstant shape."
  - "VERDICT C: RED (mixed) -- Query extraction (.extract) is fully GREEN on both present/absent cases; Path.of(...)'s own construction independently throws NoSuchMethodError, a NEW companion-backing finding never before measured at execution time. 41-03 uses real Query extraction, keeps req.path(\"id\") as a documented route-around."
  - "VERDICT B: RED -- Body.auto() never compiles (Kettle's own existing REIFIED_TYPE_PARAMETER mapper refusal, FUTURE-01); the non-inline json() alternative is also blocked by a second, independent any-overload-completion crash on a sibling WsMessage$Companion overload. http4k-format-jackson reverted out of build.sbt."
  - "The plan's own arm-C probe shape (one object holding both statusLens and idLens as private vals) was split into two independent objects mid-task after the first run's shared-<clinit> masking made the query-extraction result unreadable -- a Rule 1/3-class in-task fix to the measurement itself, not a scope change."

patterns-established: []

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-09-16
---

# Phase 41 Plan 01: Wave-0 Spike + Full Workaround Sweep Summary

**Full Main.scala workaround inventory (10 rows, all 5 ROADMAP gaps confirmed present) plus three real-jar spike measurements surfacing one confirmed-still-open engine defect (SC4's toLocalDateTime collision) and two genuinely NEW findings (Path.of()'s own NoSuchMethodError, and a second any-overload-completion crash blocking http4k-format-jackson's non-inline json() alternative).**

## Performance

- **Duration:** 25 min
- **Started:** 2026-09-16T22:50:01+02:00
- **Completed:** 2026-09-16T23:08:11+02:00
- **Tasks:** 3
- **Files modified:** 5 (all created; `build.sbt` and the two throwaway spike source files ended the plan byte-identical/deleted)

## Accomplishments

- Full workaround sweep of `Main.scala`/`Describe.scala` (10 rows), confirming SC1-SC5 are each present and citing a concrete tracking document for every out-of-scope finding, plus a stale-comment inventory naming six comment blocks 41-02/41-03 must rewrite.
- Real, throwaway-probe measurement of SC4's literal `Clock.System.now().toLocalDateTime(zone)` shape against the real derived `kotlinx-datetime-jvm:0.8.0` jar: confirmed still RED, the exact cross-facade collision `post-v1.4-candidates.md` Thread 6a predicted.
- Real measurement of SC5's never-exercised Lens EXTRACTION (read) direction: query extraction (`.extract`) is fully GREEN on both present and absent cases; `Path.of(...)`'s own construction independently throws `NoSuchMethodError` -- a genuinely new finding, isolated by splitting the probe into two objects after a first run's shared-object-initializer masked it.
- Real derive -> real sbt -> real scalac -> real JVM measurement of `http4k-format-jackson:6.58.0.0`: `Body.auto()` never compiles (Kettle's existing `REIFIED_TYPE_PARAMETER` mapper refusal), and the documented non-inline `json()` alternative is also blocked by a second, independent any-overload-completion crash. The dependency was reverted out of `build.sbt`, confirmed byte-identical via `git diff --stat`.

## Task Commits

1. **Task 1: Full workaround sweep of Main.scala and Describe.scala** - `47ca7bd7` (docs), reconciled with an on-disk revision in `ced0408c` (docs)
2. **Task 2: Spike arms A and C** - `3334db76` (feat)
3. **Task 3: Spike arm B** - `aaa8f56f` (feat)

_Note: Task 1's file was independently revised on disk between the initial write and the next tool call (same conclusions, different wording/organization); re-verified against the task's own automated check before accepting and re-committing, per the harness's explicit instruction not to revert a deliberate concurrent change without cause._

## Files Created/Modified

- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-WORKAROUND-SWEEP.md` - 10-row workaround inventory + stale-comment inventory
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md` - three VERDICT sections (A, B, C) with quoted probe sources and observed output
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-a-clock.txt` - Arm A full transcript
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-c-lens-read.txt` - Arm C full transcript, including the methodology note on the two-object split
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-01-spike-b-format-jackson.txt` - Arm B full transcript (B1 derive, B2 compile, B3/B4 execute)
- `examples/consumer-showcase/build.sbt` - `http4k-format-jackson` added then reverted; ends the plan byte-identical to its pre-plan state (confirmed via `git diff --stat`)

## Decisions Made

- **VERDICT A: RED.** `toLocalDateTime` still hits the real "Toplevel definition ... is defined in ... and also in ..." collision between `LocalDateTimeKt$package` and `TimeZoneKt$package`. Confirmed present, not a new finding. 41-03 substitutes the already-proven `atStartOfDayIn`/`toInstant` shape as DEFAULTBRIDGE-01's demonstration; SC4 renders PARTIAL.
- **VERDICT C: RED, but mixed.** Query extraction (`.extract` on an `optional(...)`-built lens) is fully GREEN -- `"Upcoming"` when present, real `null` (not a thrown `LensFailure`) when absent. `Path.of("id", "", ...)`'s own CONSTRUCTION independently throws `NoSuchMethodError: 'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(...)'` at real JVM execution -- a NEW finding, since no prior test had ever executed `Path.of(...)` (37-04/40.1-GATE-EVIDENCE.md both only measured it at compile time). 41-03 uses real Query extraction for the query filter and keeps `req.path("id")` as a documented route-around; 41-05 reports the new gap explicitly. SC5 renders PARTIAL.
- **VERDICT B: RED.** `Body.auto()` never compiles at all -- Kettle's mapper already, deliberately refuses any function with a `reified` type parameter (`REIFIED_TYPE_PARAMETER` -> `FUTURE-01`, `docs/FEATURE_PARITY.md`) before any other mapping step. This refines 41-RESEARCH.md's own prediction (compiles-then-throws) to a stronger, compile-time exclusion -- same permanent language-boundary conclusion, different concrete mechanism. The non-inline `json(Body$Companion, ...)` alternative is ALSO blocked: it is one of four same-named `json` overloads, and referencing any of them forces dotc to complete every sibling's own signature, including `json(WsMessage$Companion)`, whose type sits inside `http4k-realtime-core`'s incompletely-derived websocket surface -- the same any-candidate-forces-completion mechanism already disclosed in `build.sbt`'s own `okio.ByteString` comment, newly manifesting here. Per the plan's mandatory disposition rule, `http4k-format-jackson` was reverted out of `build.sbt`.
- **Probe-design fix (in-task, Rule 1/3-class).** Arm C's original single-object probe (both `statusLens` and `idLens` as private vals on one object) meant `idLens`'s own construction failure masked `statusLens`'s independent extraction result behind a shared `<clinit>`. Split into two independent objects (`QueryReadSpike`/`PathReadSpike`) to isolate the two genuinely separate findings -- documented explicitly in the evidence file's own "Methodology note".

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in own probe design] Arm C's combined-object probe masked the query-extraction result behind Path.of()'s own construction failure**
- **Found during:** Task 2, first run of the "lens read spike" test
- **Issue:** The plan's own `<action>` block specified one `LensReadSpike` object carrying both `statusLens` and `idLens` as private vals; Scala's own object `<clinit>` eagerly constructs ALL private vals the moment any method is called, so `idLens`'s own construction throw masked whatever `statusLens.extract(...)` would independently have returned.
- **Fix:** Split the probe into two independent objects, `QueryReadSpike` (statusLens only) and `PathReadSpike` (idLens only), and re-ran just the "lens read spike" test.
- **Files modified:** the throwaway `Phase41Spike.kt` (deleted before the plan's final commit, per the plan's own "no committed throwaway probe" constraint)
- **Verification:** Second run cleanly isolated both findings -- query extraction GREEN, `Path.of(...)` construction RED, recorded separately in `evidence/41-01-spike-c-lens-read.txt`'s own "Methodology note".
- **Committed in:** `3334db76` (the corrected, isolated transcript is what was committed; the first, masked run was never committed)

**2. [Rule 3 - Blocking, member-spelling contingency] `Jackson.INSTANCE`/bare `Jackson.json(...)` did not resolve as predicted**
- **Found during:** Task 3, Steps B2/B3/B4
- **Issue:** `org.http4k.format.Jackson.INSTANCE.auto[Probe](...)` (the Java-interop-style spelling suggested by javap's own `INSTANCE` field) failed to compile (`value INSTANCE is not a member`); the idiomatic `Jackson.auto[Probe](...)` also failed (`value auto is not a member`), and a receiver-narrowed `AutoMarshallingJson[JsonNode].json(...)` attempt for the non-inline alternative hit an identical dotc internal error both times.
- **Fix:** Tried the idiomatic no-`.INSTANCE` spelling (matching `Query`/`Path`'s own already-proven pattern) and a type-narrowed receiver for `json(...)`; both attempts' full output recorded verbatim per the plan's own "cap at three distinct spelling attempts, then record as-is" instruction.
- **Files modified:** the throwaway `BodyAutoSpike.scala` (deleted before the plan's final commit)
- **Verification:** Both root causes identified precisely (a deliberate existing mapper refusal for `auto`; an any-overload-completion crash for `json`), not left as an unexplained compile failure.
- **Committed in:** `aaa8f56f`

---

**Total deviations:** 2 auto-fixed (1 probe-design bug, 1 blocking/member-spelling contingency)
**Impact on plan:** Both fixes were necessary to produce an accurate, unmasked measurement -- neither changed the plan's scope or introduced new functionality; both are documented in the evidence files exactly where they occurred.

## Issues Encountered

`.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-WORKAROUND-SWEEP.md` was independently revised on disk between this task's initial `Write` and the next tool call in this session (same conclusions -- all 5 ROADMAP gaps present, same NO-scoped citations -- reorganized wording and row count). Per the harness's explicit instruction to treat an on-disk change as deliberate rather than reverting it, the revision was re-verified against Task 1's own automated `<verify>` command (passed) and re-committed as its own commit (`ced0408c`) rather than overwritten.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `41-WORKAROUND-SWEEP.md` and `41-SPIKE.md` are both committed and match the exact contract plans 41-02 through 41-05 expect (confirmed by reading each plan's own frontmatter/must-haves before executing this one).
- 41-02 (SC1/SC2/SC3 swap wave) has no dependency on this plan's spike verdicts and can proceed directly.
- 41-03 (SC4/SC5 swap wave) branches on VERDICT A (substitute atStartOfDayIn/toInstant), VERDICT C (real Query extraction, keep req.path("id") route-around), and VERDICT B (do not use Body.auto()/Jackson.json()) -- all three now cited with committed evidence.
- 41-05 (CLOSING) has two NEW engine findings to report back, beyond this milestone's five original gaps: `Path.of(...)`'s own `NoSuchMethodError` (a companion-backing-family defect on `Path$`), and the `json(WsMessage$Companion)` sibling-overload any-completion crash (an `okio.ByteString`-family finding on a new type pair). Neither is fixable inside this phase's frozen boundary; both should be named explicitly in `41-GATE-EVIDENCE.md` and routed forward, not silently absorbed into SC5's narrative.
- Zero `Main.scala`/`Describe.scala` changes this plan (confirmed via `git status --porcelain examples/consumer-showcase/src/` empty); zero Kettle engine `src/main` changes (only `.planning/`, `examples/consumer-showcase/build.sbt` touched-then-reverted, and a throwaway `kettle-testkit` test file, deleted).

## Self-Check: PASSED

All 6 created files confirmed present on disk; all 4 task commits (`47ca7bd7`, `ced0408c`, `3334db76`,
`aaa8f56f`) confirmed present in `git log`. `git diff --stat examples/consumer-showcase/build.sbt` confirmed
empty (byte-identical revert). `git status --porcelain examples/consumer-showcase/src/` and
`git status --porcelain kettle-testkit/` both confirmed empty.

---
*Phase: 41-milestone-acceptance-consumer-showcase-rewrite*
*Completed: 2026-09-16*
