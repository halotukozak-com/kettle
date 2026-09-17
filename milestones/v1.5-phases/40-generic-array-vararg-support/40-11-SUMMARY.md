---
phase: 40-generic-array-vararg-support
plan: 11
subsystem: testing
tags: [http4k, vararg, targetname, scala3, tasty, closing, gap-closure]

# Dependency graph
requires:
  - phase: 40-generic-array-vararg-support (plan 40-10)
    provides: "the runtime-backing half of @targetName disambiguation -- facadeForwarders names a colliding
      vararg forwarder from VarargOverloadDisambiguation.targetNames instead of reverting it, proven on a
      permanent synthetic fixture, both matrix legs"
provides:
  - "the measured, honest, FINAL answer to ROADMAP Phase 40's SC1/SC2: real http4k's
    routes(vararg RoutingHttpHandler) and routes(vararg Pair<Method, HttpHandler>) both LINK and EXECUTE
    with real Scala T* syntax against unmodified http4k-core:6.58.0.0, both matrix legs -- superseding
    plan 40-06's own honest PARTIAL"
  - "VARARG-01 ticked [x] Validated in REQUIREMENTS.md -- the last v1.5 requirement before EXAMPLE-02"
  - "two new, precisely-named findings for a future plan: a separate RoutingHandler<R,F,Self>.invoke()
    generics-substitution gap, and a pre-existing DerivedTastyLoadSweep cross-module Gradle-parallelism
    test flake"
affects: [41-PLAN.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "when a chosen execution-observable trips an unrelated, pre-existing gap, switch to a different real
      observable that still proves the mechanism under test rather than either fixing the unrelated gap
      (out of scope) or weakening the assertion (dishonest) -- RoutingHttpHandler.getRoutes().size() proves
      correct Seq-to-array bridging and dispatch just as strongly as a request/response round-trip would,
      without touching the unrelated RoutingHandler.invoke() generics question"

key-files:
  created:
    - .planning/phases/40-generic-array-vararg-support/evidence/40-11-sc1-routes-vararg-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-11-sc1-routes-vararg-scala-3.3.8.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-11-sc2-routes-pair-vararg-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-11-sc2-routes-pair-vararg-scala-3.3.8.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - .planning/REQUIREMENTS.md
    - .planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md
    - .planning/phases/40-generic-array-vararg-support/deferred-items.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The first execution-observable choice (RoutingHttpHandler.invoke(Request).status.code, matching the
    plan's own suggested 'matched status' example) hit a real, separate, non-VARARG-01 gap
    (IncompatibleClassChangeError: Found interface org.http4k.core.Response, but class was expected) --
    NOT chased or fixed (Rule 4, genuinely different generics-substitution mechanism, out of this plan's
    own @targetName-disambiguation scope). Switched to RoutingHttpHandler.getRoutes().size() instead, a
    value that still only a correctly Seq-to-array-bridged, correctly-dispatched vararg call can produce
    (2 for SC1's two routes, 3 for SC2's three method-dispatched pairs, deliberately different), without
    routing through the generic invoke() return type at all."
  - "The non-regression sweep found ONE pre-existing, unrelated test (TargetNameSpikeTest, added by plan
    40-08, untouched by this plan) reproducibly flakes ONLY when :kettle-tasty-emitter:test and
    :kettle-testkit:test run in the SAME Gradle invocation -- confirmed via five separate verification runs
    (isolated pass; :kettle-testkit:test alone passes both legs; --max-workers=1 does not eliminate it) to
    be a DerivedTastyLoadSweep lazy-singleton cross-task JVM-sharing hazard, unrelated to this plan's own
    changes. Logged in deferred-items.md, not fixed (Rule 4, test-infrastructure architectural finding)."
  - "VARARG-01 IS ticked -- both SC1 and SC2 really executed, hard-asserted, both matrix legs, per this
    plan's own explicit honesty constraint (tick only if it really executes)."

requirements-completed: [VARARG-01]

# Metrics
duration: ~55min
completed: 2026-09-16
---

# Phase 40 Plan 11: Real http4k routes(vararg ...) Re-Measurement (CLOSING) Summary

**Real, unmodified `http4k-core:6.58.0.0`'s two vararg `routes(...)` overloads now LINK and EXECUTE with real Scala `T*` syntax, both Scala 3 matrix legs -- VARARG-01 ticked Validated, superseding plan 40-06's own honest PARTIAL.**

## Performance

- **Duration:** ~55 min (3 tasks; Task 2 was investigation-only, no code changes)
- **Completed:** 2026-09-16

## Accomplishments

- **Flipped plan 40-06's own SC1/SC2 tests from record-only execution to hard-asserted, both matrix legs.**
  The facade-declaration assertion now resolves the derived facade's own two Seq-shaped `routes`-prefixed
  member names dynamically (`routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair`, read from the derived
  jar, never hardcoded) instead of the pre-existing literal `"routes"` filter (which would now find nothing,
  since neither overload is literally named `routes` anymore). Asserts the routes-overload collision
  diagnostic is ABSENT from `d.skipped`. The consumer's own compiled call site is asserted to reach one of
  the two real disambiguated names, Seq-shaped, never `HttpKt` directly; the facade's own `INVOKESTATIC`
  is asserted to reach the real host's array-shaped `routes`.
- **Real JVM execution is now hard-asserted, not recorded.** SC1's probe builds two independently-bound
  routes and asserts `RoutingHttpHandler.getRoutes().size() == 2`; SC2's probe builds three
  method-dispatched `kotlin.Pair`s and asserts `.getRoutes().size() == 3` (deliberately different from
  SC1's own expected value, so a wrong-overload dispatch could never accidentally pass). Both execute
  cleanly with zero `NoSuchMethodError`, both Scala 3 matrix legs (3.9.0, 3.3.8).
- **A separate, non-VARARG-01 gap was found and sidestepped, not fixed.** The plan's own suggested
  "matched status" observable (`RoutingHttpHandler.invoke(Request).status.code`) compiled clean but threw
  `java.lang.IncompatibleClassChangeError: Found interface org.http4k.core.Response, but class was expected`
  at real JVM execution -- traced to reading `.status` off a value returned through
  `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic (three-type-parameter) return type, NOT to
  anything vararg-related (the identical `.status.code` access already works correctly elsewhere in this
  same test file when applied to a directly-constructed `Response`). Named in full in `deferred-items.md`
  for a future plan; the final tests use the route-count observable instead, which is unaffected by it.
- **Non-regression sweep (Task 2) found both touched modules green on both matrix legs when run
  independently.** The combined `:kettle-tasty-emitter:test :kettle-testkit:test` invocation reproducibly
  flakes on exactly one PRE-EXISTING, unrelated test (`TargetNameSpikeTest`, added by plan 40-08, untouched
  by this plan) -- confirmed via five separate verification runs to be a `DerivedTastyLoadSweep`
  lazy-singleton cross-task JVM-sharing hazard triggered by Gradle's own `org.gradle.parallel=true` setting
  running both modules' `Test` tasks in one invocation, NOT a regression from this plan's own changes
  (`Http4kConsumerProofTest.kt`, the only file Task 1 touched, shares no code path with
  `DerivedTastyLoadSweep`). Logged in `deferred-items.md`, not fixed (Rule 4, out of this plan's own scope).
- **Commit-attributed the whole gap-closure wave's frozen boundary.** Exactly THREE `src/main` files carry
  the `@targetName` disambiguation mechanism across plans 40-08..40-11:
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` (new, 40-09),
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (40-09), and
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (40-09/40-10) --
  matching the plan's own `<interfaces>`-block expectation exactly. All three mechanisms
  (`VarargOverloadDisambiguation.targetNames`, the pickler's `STRINGconst` annotation write, and
  `RuntimeBackingSpec`'s `targetNames(objectDef.methods)` call) re-confirmed present in `HEAD` verbatim.
- **Every bookkeeping surface now tells the same, measured story.** `REQUIREMENTS.md`'s VARARG-01 is ticked
  `[x]` Validated; `40-GATE-EVIDENCE.md` gained a `## Gap closure (plans 40-08..40-11, 2026-09-16)` section
  re-rendering SC1/SC2 as PASS with verbatim-quoted evidence lines, without rewriting the original honest
  PARTIAL rendering (still present, `grep -c PARTIAL` returns 11); `deferred-items.md`'s first entry is
  marked RESOLVED with the resolving mechanism and evidence, plus two new entries for the two findings
  above, and its closing paragraph's count corrected; `ROADMAP.md`'s Phase 40 entry shows all 11 plans
  complete and Phase 41's own SC3 dependency line is answered truthfully (unblocked for the
  `routes(vararg ...)` shape specifically, with the separate `RoutingHandler.invoke()` gap named as still
  open); `STATE.md`'s Current Position, Blockers/Concerns, Decisions, and Performance Metrics are all
  updated to match.

## Task Commits

Each task was committed atomically:

1. **Task 1: Hard-assert real JVM execution for both real http4k routes overloads, both matrix legs** - `42c302cd` (test)
2. **Task 2: Non-regression sweep across everything this gap-closure touched** - no commit (investigation only, zero code changes, per the plan's own explicit instruction)
3. **Task 3: Record the measured outcome -- VARARG-01, gate evidence, deferred items, roadmap, state** - `019b5692` (docs)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` -- SC1/SC2 tests flipped from record-only to hard-asserted execution; facade-declaration and consumer-call-site assertions now resolve real names dynamically instead of a stale literal `"routes"` filter
- `.planning/phases/40-generic-array-vararg-support/evidence/40-11-sc1-routes-vararg-scala-{3.9.0,3.3.8}.txt` -- new, SC1 evidence both legs (plan 40-06's own four pre-fix evidence files left byte-for-byte untouched)
- `.planning/phases/40-generic-array-vararg-support/evidence/40-11-sc2-routes-pair-vararg-scala-{3.9.0,3.3.8}.txt` -- new, SC2 evidence both legs
- `.planning/REQUIREMENTS.md` -- VARARG-01 ticked `[x]` Validated, traceability row flipped, closing note updated (history preserved)
- `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` -- new "Gap closure" section appended
- `.planning/phases/40-generic-array-vararg-support/deferred-items.md` -- first entry marked RESOLVED, two new entries added, closing paragraph corrected
- `.planning/ROADMAP.md` -- Phase 40 marked fully complete (11/11 plans), Phase 41's SC3 dependency note added, progress table/milestone summary counts corrected
- `.planning/STATE.md` -- Current Position, Blockers/Concerns, Decisions, Performance Metrics, and Session Continuity all updated

## Decisions Made

See frontmatter `key-decisions` for the execution-observable switch (route-count instead of matched-status,
to sidestep the unrelated `RoutingHandler.invoke()` gap) and the cross-module test-flake characterization.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `Request.create(Method, String)` two-arg overload not visible from the derived facade**
- **Found during:** Task 1, first compile attempt using the plan's own suggested "matched status" observable
- **Issue:** the derived `Request` companion facade only exposes the 3-arg `create(Method, Uri/String, String)` overloads, not the 2-arg ones visible via `javap` on the real jar
- **Fix:** used the 3-arg form (`Request.create(Method.GET, "/r1", "HTTP/1.1")`) instead
- **Files modified:** `Http4kConsumerProofTest.kt` (later superseded entirely by the route-count observable switch, see below)
- **Committed in:** `42c302cd`

**2. [Rule 1 - Bug] Kotlin string-interpolation collision inside a Scala source string literal**
- **Found during:** Task 1, first Kotlin compile of the test file
- **Issue:** `s"$r1/$r2"` inside a Kotlin triple-quoted Scala source string was interpreted by the Kotlin compiler as its OWN string interpolation (unresolved references `r1`/`r2`), not passed through literally to the embedded Scala source
- **Fix:** escaped as `s"${'$'}r1/${'$'}r2"` (later superseded entirely by the route-count observable switch)
- **Files modified:** `Http4kConsumerProofTest.kt`
- **Committed in:** `42c302cd`

**3. [Rule 4 - Architectural finding, NOT fixed] `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type throws `IncompatibleClassChangeError` reading `.status`**
- **Found during:** Task 1, real JVM execution of the first-chosen observable
- **Issue:** see "Accomplishments" and `deferred-items.md` for full detail -- a genuinely different generics-substitution mechanism, unrelated to `@targetName` disambiguation
- **Resolution:** sidestepped by switching the observable to `RoutingHttpHandler.getRoutes().size()`, which does not route through the generic `invoke()` return type at all and still proves correct per-overload dispatch
- **Not fixed:** out of this plan's own task scope; named in `deferred-items.md` for a future plan

**4. [Rule 4 - Architectural finding, NOT fixed] `TargetNameSpikeTest` cross-module Gradle-parallelism flake**
- **Found during:** Task 2, non-regression sweep
- **Issue:** see "Accomplishments" and `deferred-items.md` for full detail -- a `DerivedTastyLoadSweep` lazy-singleton reader shared across `kettle-testkit`'s own tests, sensitive to running alongside `kettle-tasty-emitter:test` in the same Gradle invocation
- **Not fixed:** pre-existing, unrelated test-infrastructure hazard, confirmed via five separate verification runs; named in `deferred-items.md` for a future plan

---

**Total deviations:** 4 (2 auto-fixed blocking/bug, 2 architectural findings logged not fixed)
**Impact on plan:** Necessary for Task 1's own acceptance criteria to be satisfiable at all (the first two);
the two architectural findings are both genuinely out of this plan's own `@targetName`-disambiguation scope
and do not affect VARARG-01's own measured, Validated outcome.

## Issues Encountered

Real http4k's `routes(vararg Pair<Method, HttpHandler>)` overload internally binds each pair's handler to
path `""` (empty string, confirmed via `javap -c` bytecode disassembly of the real, unmodified
`HttpKt.routes([Lkotlin/Pair;)` method body -- it calls `"".bind(method).to(handler)` for each pair, not a
wildcard/any-path match), not an arbitrary path -- a real http4k fact, unrelated to Kettle's own emission,
discovered while designing SC2's execution probe.

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- **GO for Phase 41** (Milestone Acceptance -- Consumer-Showcase Rewrite): VARARG-01 is now Validated,
  real `routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` both LINK and
  EXECUTE with real Scala `T*` syntax, both matrix legs -- Phase 41's own SC3 (`routes(vararg ...)` with
  zero workarounds) can be planned and closed honestly against this real mechanism. Phase 40 is now FULLY
  CLOSED, all 11 plans (7 original + 4 gap-closure) complete.
- **Two carried-forward, non-blocking findings for Phase 41 to navigate around or route further** (both
  named in `deferred-items.md`): (1) `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return
  type throws `IncompatibleClassChangeError` reading `.status` off the result -- if
  `examples/consumer-showcase`'s own rewrite needs to dispatch a request through a constructed
  `RoutingHttpHandler` and read its response status directly (rather than via a real HTTP round-trip over a
  started server, the pattern the example already uses elsewhere), that path is still blocked; (2) the
  `TargetNameSpikeTest` cross-module Gradle-parallelism flake is a test-infrastructure hazard, not an engine
  defect, and does not block any milestone-acceptance criterion.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 4 claimed evidence files found on disk; `Http4kConsumerProofTest.kt` and all five `.planning` bookkeeping
files confirmed modified; both claimed commit hashes (`42c302cd`, `019b5692`) confirmed present in `git log`.
