---
phase: 41-milestone-acceptance-consumer-showcase-rewrite
plan: 03
subsystem: examples
tags: [scala3, kotlin-interop, http4k, kotlinx-datetime, lens, consumer-showcase]

# Dependency graph
requires:
  - phase: 41-01
    provides: "Wave-0 spike measurements (41-SPIKE.md VERDICT A/B/C) and the full workaround sweep this plan branches on"
  - phase: 41-02
    provides: "SC1/SC2/SC3 already closed in EventApi (Status constants, Response.create, vararg routes)"
provides:
  - "SC4: DateTimeSection.nowKx() documented as a disclosed, honest DEFAULTBRIDGE-01 partial (java.time bridge retained); describeClockPath() demonstrates the real, proven atStartOfDayIn reduced-arity shape as a deterministic verify.sh proof fragment"
  - "SC5: a real, constructed, extracting org.http4k.lens Query lens (statusLens) exercised via a new lensProof fragment; the EventApi KDoc's stale Lens-avoidance paragraph replaced with the measured truth"
  - "A NEW disclosed engine-gap finding: org.http4k.lens.Path.of(\"id\", ...) throws NoSuchMethodError at real JVM CONSTRUCTION time (not just extraction) -- reported for 41-05 to hand to the orchestrator"
  - "Body.auto()/Jackson.json() disposition documented in-source: excluded by Kettle's own REIFIED_TYPE_PARAMETER mapper refusal plus a second WsMessage$Companion overload-completion block; http4k-format-jackson stays out of build.sbt"
  - "A full real ./run.sh transcript (evidence/41-03-run-sh-sc45.txt) proving all nine HttpSection round-trip lines behaviourally unchanged with both new proof fragments present"
affects: [41-04, 41-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Disclosed substitution: when a ROADMAP-literal call shape is measured RED, keep the existing honest bridge/route-around AND add a separate, deterministic proof fragment demonstrating the real fix mechanism instead of silently faking the literal shape"
    - "Never construct an object-level val whose construction is independently measured to throw at real JVM execution -- Scala object vals initialize eagerly in <clinit> on first access, so a throwing lens val would crash the whole EventApi object, not just its own call site"

key-files:
  created:
    - .planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt
  modified:
    - examples/consumer-showcase/src/main/scala/Main.scala

key-decisions:
  - "SC4: took VERDICT A's RED branch -- nowKx() keeps the java.time bridge (disclosed as an honest partial, since atStartOfDayIn/toInstant convert a FIXED date, not 'now', so they cannot replace nowKx() without re-deriving day-precision arithmetic); describeClockPath() demonstrates the real DEFAULTBRIDGE-01 shape separately via a deterministic fixed-input round trip"
  - "SC5: took VERDICT C's RED branch -- req.query(\"status\")/req.path(\"id\") stay exactly as they are; added statusLens (Query lens) as a real, constructed, extracting val since arm C measured Query extraction fully GREEN, proven via a new lensProof fragment; deliberately did NOT construct an idLens val, since arm C measured Path.of(...)'s own CONSTRUCTION (not just extraction) throwing NoSuchMethodError at real JVM execution -- constructing it eagerly would crash EventApi's own class initializer on the very first request"
  - "Body.auto(): took VERDICT B's RED branch -- no dependency added, no fake call site; documented the measured mechanism (compile-time REIFIED_TYPE_PARAMETER exclusion, stronger than the plan's own runtime-throw prediction) plus the second, independent WsMessage$Companion overload-completion block on the json() alternative"

patterns-established: []

requirements-completed: []  # EXAMPLE-02 stays [ ]/Pending -- only 41-05 (CLOSING) makes that bookkeeping call, per this plan's own <output> instruction.

# Metrics
duration: 7min
completed: 2026-09-17
---

# Phase 41 Plan 03: SC4/SC5 wave (real kotlinx-datetime Clock path + real typed Lens extraction) Summary

**SC4/SC5 closed to exactly the extent 41-SPIKE.md's measurements licensed -- both verdicts RED, both disclosed honestly in-source rather than force-passed, plus one NEW engine-gap finding (`Path.of(...)`'s own construction throwing `NoSuchMethodError` at real JVM execution) surfaced for 41-05 to report back.**

**IMPORTANT FOR 41-05:** This plan did NOT discover a new engine gap of its own -- the `Path.of(...)` construction-time `NoSuchMethodError` was already measured and named as a NEW finding by 41-01's own Wave-0 spike (41-SPIKE.md arm C, evidence/41-01-spike-c-lens-read.txt). This plan's only job was to disclose it correctly in the shipped source rather than route around it silently, which it does (see `EventApi`'s KDoc and `statusLens`'s own comment block). No arm B divergence occurred either -- VERDICT B RED matched this plan's action exactly (no `http4k-format-jackson` dependency, no fake call site).

## Performance

- **Duration:** 7 min (09:00 -> 09:07, per git commit timestamps; the `./run.sh` full-pipeline invocation itself took ~40s of that)
- **Started:** 2026-09-17T09:00:20+02:00 (previous plan's metadata commit)
- **Completed:** 2026-09-17T09:07:11+02:00
- **Tasks:** 2 completed
- **Files modified:** 1 (`Main.scala`), 1 created (evidence transcript)

## Accomplishments
- SC4: `DateTimeSection`'s stale "blocked today" comment replaced with the measured truth (41-SPIKE.md arm A: a real, still-open `toLocalDateTime` cross-facade top-level-name collision), plus a new deterministic `describeClockPath()` proof fragment demonstrating the real, already-proven `atStartOfDayIn` reduced-arity DEFAULTBRIDGE-01 shape
- SC5: a real, constructed `org.http4k.lens` `Query` lens (`statusLens`) added and exercised end-to-end (construction + real HTTP extraction), proven by a new `lensProof` fragment reading `lens.meta.location` -- the first time this file's `Main.scala` genuinely constructs and calls into the `lens` package
- SC5's stale Lens-avoidance KDoc paragraph (the old `owner = null` narrative) replaced with the measured arm B/C truth, both citing `41-SPIKE.md` explicitly
- One full real `./run.sh` transcript captured proving all nine `HttpSection` round-trip lines are behaviourally unchanged (same status codes, same bodies) with both new proof fragments (`clock path proof:`, `lens proof:`) present and all seven pre-existing `verify.sh` fragments still present

## Task Commits

1. **Task 1: SC4 -- replace DateTimeSection's manual java.time bridge with the real kotlinx-datetime path VERDICT A licenses** - `bb8413aa` (feat)
2. **Task 2: SC5 -- real typed Lens extraction, Body.auto()'s measured disposition, and the full real-pipeline proof for SC4+SC5** - `e7873e03` (feat)

**Plan metadata:** (this commit, to follow)

## Files Created/Modified
- `examples/consumer-showcase/src/main/scala/Main.scala` - `DateTimeSection`'s header/`nowKx()` comments rewritten to the measured truth; new `describeClockPath()` proof fragment; `EventApi`'s Lens-avoidance KDoc paragraph replaced; new `statusLens` val + `lensProof` fragment; new `Body.auto()` disposition comment; `Main.main` prints `lensProof`
- `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt` - captured verbatim `./run.sh` transcript proving the real pipeline green end to end with SC4/SC5 landed

## Decisions Made
See `key-decisions` in frontmatter above -- three decisions, all forced directly by 41-SPIKE.md's own measured verdicts (VERDICT A: RED, VERDICT B: RED, VERDICT C: RED with the query half GREEN), not by preference.

## Deviations from Plan

None - plan executed exactly as written. Both tasks took the RED branch each verdict required; no GREEN-then-fails-to-compile divergence occurred (VERDICT A/B/C were all RED going in, so no GREEN branch was ever attempted against real code). The one item worth flagging explicitly (per the plan's own `<output>` instruction) is NOT a new finding from this plan -- it is 41-01's own already-recorded arm C finding (`Path.of(...)` construction throwing `NoSuchMethodError`), which this plan discloses in-source rather than newly discovers. See the "IMPORTANT FOR 41-05" note above.

## Issues Encountered
None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- 41-04 (verify.sh wave) can rely on both new deterministic proof fragments (`clock path proof: 2024-01-01T00:00:00Z`, `lens proof: query`) being present in every `./run.sh` run.
- 41-05 (CLOSING) has everything it needs to render SC4 and SC5 as PARTIAL honestly: both verdicts' measured reasons are cited in-source (`Main.scala`) and in this SUMMARY, plus 41-SPIKE.md/evidence for the underlying measurements. 41-05 must also re-report the `Path.of(...)` construction-time `NoSuchMethodError` finding (originally surfaced by 41-01, disclosed by this plan) to the orchestrator as a new, still-open engine gap.
- Frozen boundary held throughout: `git diff --name-only` across both commits touches only `examples/consumer-showcase/src/main/scala/Main.scala` and the one new evidence file.
- EXAMPLE-02 deliberately left `[ ]`/Pending in `REQUIREMENTS.md`, per this plan's own `<output>` instruction -- only 41-05 makes that bookkeeping call.

---
*Phase: 41-milestone-acceptance-consumer-showcase-rewrite*
*Completed: 2026-09-17*

## Self-Check: PASSED

- FOUND: `examples/consumer-showcase/src/main/scala/Main.scala`
- FOUND: `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt`
- FOUND: `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-03-SUMMARY.md`
- FOUND: commit `bb8413aa` (Task 1)
- FOUND: commit `e7873e03` (Task 2)
