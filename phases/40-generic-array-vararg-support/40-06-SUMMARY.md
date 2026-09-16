---
phase: 40-generic-array-vararg-support
plan: 06
subsystem: testing
tags: [http4k, vararg, tasty, scala3, kotlin-metadata, jvm-bytecode, regression-test]

# Dependency graph
requires:
  - phase: 40-05
    provides: "Forwarder.hostDescriptor/varargElementInternalName, resolveVarargDescriptorCollisions (the overload-collision fallback), the Seq->Array adapter -- all exercised here against a real-world trigger for the first time"
  - phase: 40-01
    provides: "VERDICT: C (dotc erases a TASTY-declared scala.<repeated>[T] parameter to Seq, never a raw array) -- confirmed to also hold under the overload-collision revert"
provides:
  - "The measured, honest answer to ROADMAP Phase 40's SC1/SC2: real http4k's routes(vararg RoutingHttpHandler) and routes(vararg Pair<Method, HttpHandler>) collide on an identical Seq-shaped facade descriptor; T* syntax COMPILES but does not LINK (NoSuchMethodError) -- PARTIAL, not PASS"
  - "The permanent regression proof that the compile-time half of both overloads (consumer Seq-shaped call site, facade's own array-shaped INVOKESTATIC to the real host) is correct end to end, on both Scala 3 matrix legs"
  - "deferred-items.md for Phase 40, naming the VARARG-01-owned follow-up (targetName-based JVM-name disambiguation of same-erasure repeated-parameter overloads) and the pre-existing kettle.dataObjectEvidence.dir stale-property hazard workaround"
affects: [40-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A phase's own already-correctly-wired sibling evidence recorder (VarargEvidence, from 40-05) can stand in for a shared test file's own stale-wired recorder (Http4kConsumerProofTest's DataObjectEvidence) for NEW tests only, without touching the shared Gradle property or any pre-existing test's evidence path."

key-files:
  created:
    - .planning/phases/40-generic-array-vararg-support/deferred-items.md
    - .planning/phases/40-generic-array-vararg-support/evidence/40-06-sc1-routes-vararg-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-06-sc1-routes-vararg-scala-3.3.8.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-06-sc2-routes-pair-vararg-scala-3.9.0.txt
    - .planning/phases/40-generic-array-vararg-support/evidence/40-06-sc2-routes-pair-vararg-scala-3.3.8.txt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt

key-decisions:
  - "SC1/SC2 are rendered PARTIAL, not PASS -- real measurement (javap + real derive + real -Werror compile + real JVM execution) shows the routes-overload Seq-descriptor collision plan 40-05 built a fallback for DOES fire against real http4k, and the TASTY pickler (40-04) is not coordinated with the emitter's later collision decision, so a T* call compiles but throws NoSuchMethodError at execution."
  - "The two new tests use VarargEvidence.record (40-05's own, already-correctly-wired recorder) instead of this file's own DataObjectEvidence.record, which writes into a stale, archived, gitignored phase-31 path -- a scoped workaround, not a fix to the shared Gradle property (which would have moved every pre-existing test's own evidence output too)."
  - "Both new tests hard-assert only what Step 0 measurement showed to be TRUE regardless of collision outcome (facade declares routes, no unexpected skip/mapperUnsupported entries, T*/spread COMPILE, consumer Seq-shaped call site, no direct HttpKt reference, facade's own array-shaped INVOKESTATIC to the real host) and RECORD (never hard-assert) the execution outcome -- neither fabricating a PASS nor making a future real fix fail this permanent regression test."

patterns-established: []

requirements-completed: []

# Metrics
duration: 75min
completed: 2026-09-16
---

# Phase 40 Plan 06: Real http4k routes(vararg ...) Proof Summary

**Measured against the real, unmodified `http4k-core:6.58.0.0` jar (not assumed): `routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor, so plan 40-05's collision fallback reverts both to their real array descriptors -- a Scala 3 `T*` call still COMPILES (dotc trusts the `.tasty` `<repeated>[T]` signature) but throws `NoSuchMethodError` at real JVM execution; SC1 and SC2 are rendered PARTIAL with the exact measured blocker, not a fabricated PASS.**

## Performance

- **Duration:** ~75 min (2 tasks, both committed atomically, plus scratch-test investigation to measure the real mechanism before writing any permanent test)
- **Completed:** 2026-09-16

## Accomplishments

- **Step 0 measured, not assumed, the exact real-world shape.** `javap` against the resolved `http4k-core-6.58.0.0.jar` confirms `org/http4k/routing/HttpKt` declares `routes(RoutingHttpHandler...)` (`([Lorg/http4k/routing/RoutingHttpHandler;)L...;`, `ACC_VARARGS`) and `routes(Pair<Method,HttpHandler>...)` (`([Lkotlin/Pair;)L...;`, `ACC_VARARGS`) -- same name, same declaring class, same return type. A throwaway scratch spike (not committed) confirmed: the derived Scala-facing module facade for `Http.kt`'s top-level functions is `org/http4k/routing/Http$package$` -- NOT the real, untouched `HttpKt` classfile, which carries zero `.tasty` and is never the type dotc resolves a Scala consumer's `routes` call through. Plan 40-05's `resolveVarargDescriptorCollisions` fires for real: both overloads Seq-shape to the identical facade descriptor `(Lscala/collection/immutable/Seq;)Lorg/http4k/routing/RoutingHttpHandler;`, so both revert to their real array descriptors on `Http$package$`, with a located diagnostic in `d.skipped`.
- **Measured the previously-unmeasured consequence of the collision revert.** Plan 40-04's mapper marks both Kotlin `vararg` parameters `isVararg = true` from the source shape alone, independent of the emitter's later, downstream collision decision -- so the TASTY pickler still emits `scala.<repeated>[T]` for BOTH overloads regardless of the revert. A real Scala 3 consumer's `T*`/spread call to either overload therefore still COMPILES `-Werror` (dotc trusts `.tasty`, erasing the call site to `Lscala/collection/immutable/Seq;` exactly as `VERDICT: C` measured) -- but the facade's own REAL bytecode `routes` method is array-shaped, so real JVM execution throws `NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler org.http4k.routing.Http$package$.routes(scala.collection.immutable.Seq)'`, identically for both overloads, on both Scala 3 matrix legs. This is a genuine, previously-unmeasured, VARARG-01-owned blocker -- the TASTY pickler and the emitter's collision fallback are not coordinated.
- **Two new permanent regression tests**, `a Scala 3 consumer calls real http4k routes with real Scala varargs syntax` (SC1) and `a Scala 3 consumer calls real http4k routes over Method-to-handler pairs with real Scala varargs syntax` (SC2), each: derive the real jar, re-measure Step 0 independently, compile a direct-args AND a version-gated spread-syntax probe (both in their own compilation units), hard-assert the consumer hop (Seq-shaped call site, zero direct `HttpKt` references) and the facade hop (the facade's own `INVOKESTATIC` to the real host's array-shaped `routes`), and RECORD (never hard-assert) the real JVM execution outcome. Evidence for both overloads, both matrix legs, committed under `evidence/40-06-sc{1,2}-routes-*-vararg-scala-{3.9.0,3.3.8}.txt`.
- **Updated the pre-existing `classParentApply` test's own KDoc** (the one documenting the `HttpKt.routes(java.util.List.of(h))` workaround and the eleven-measurement narrative): its out-of-date sentence about a since-closed `kotlin.Array<T>` gap now points at this plan's own measured, VARARG-01-owned collision blocker and the two new tests that prove it -- the rest of the eleven-measurement narrative is untouched.
- **`deferred-items.md` created for Phase 40**, naming the routed follow-up (`@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter overloads, or earlier mapper-time collision awareness) and documenting the scoped `VarargEvidence`-instead-of-`DataObjectEvidence` workaround for the pre-existing `kettle.dataObjectEvidence.dir` stale-property hazard (first logged 37-03, recurring every phase since).

## Task Commits

1. **Task 1: Measure the routes-overload collision, then prove SC1** -- `f54db32f` (test)
2. **Task 2: SC2 + SC3 (both matrix legs) + SC4 regression check** -- `270f93fd` (test)

## Files Created/Modified

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` -- two new permanent tests, two new private helpers (`http4kRoutingFacadeClassBytes`, `http4kRoutingFacadeOutgoingRefs`), a `http4kRoutesJavap` evidence constant, and one KDoc sentence updated (the only change to any pre-existing test)
- `.planning/phases/40-generic-array-vararg-support/deferred-items.md` -- new, two entries
- `.planning/phases/40-generic-array-vararg-support/evidence/40-06-sc1-routes-vararg-scala-{3.9.0,3.3.8}.txt` -- new, SC1 evidence both legs
- `.planning/phases/40-generic-array-vararg-support/evidence/40-06-sc2-routes-pair-vararg-scala-{3.9.0,3.3.8}.txt` -- new, SC2 evidence both legs

## Verdicts (ROADMAP Phase 40 SC1-SC4)

- **SC1: PARTIAL** -- `routes(vararg RoutingHttpHandler)` compiles via real Scala `T*`/spread syntax against the real, unmodified http4k jar (dotc trusts the `.tasty` `<repeated>[T]` signature; consumer call site correctly Seq-shaped; facade's own `INVOKESTATIC` to the real host correctly array-shaped) -- but real JVM execution throws `NoSuchMethodError`, because plan 40-05's overload-collision fallback (correctly) reverted the facade's own real method back to an array descriptor while the TASTY pickler (independently, per plan 40-04) still declares the parameter repeated. Blocker: the routes-overload Seq-descriptor collision (see `deferred-items.md`). Evidence: `evidence/40-06-sc1-routes-vararg-scala-*.txt`.
- **SC2: PARTIAL** -- identical measured shape and identical blocker, for `routes(vararg Pair<Method, HttpHandler>)`. Evidence: `evidence/40-06-sc2-routes-pair-vararg-scala-*.txt`.
- **SC3: PASS** -- the entire `Http4kConsumerProofTest` class (11 tests, including both new ones) is green on both Scala 3 matrix legs (`3.9.0` default, `3.3.8` LTS), confirmed via a `--rerun-tasks` fresh run on each leg (not cache-reused).
- **SC4: PASS** -- zero pre-existing assertions weakened; `git diff` against the commit immediately preceding this plan shows exactly one changed region in the whole file -- the out-of-date KDoc sentence, replaced with the current measured state. Every pre-existing test (`previouslyEnclosingBoundRefused`, both `RoutingHttpHandler` tests, the Lens/Status/Response rung-3 tests) passes unchanged on both legs.

## Decisions Made

- **PARTIAL, not PASS, for SC1/SC2** -- per this plan's own explicit HONESTY CONSTRAINT: the measured reality (compiles, does not link) is neither weakened into a fabricated PASS nor silently hidden. `VARARG-01` in `REQUIREMENTS.md` stays Pending (its own literal acceptance bar -- "confirmed fixed against real `routes(vararg ...)`" -- is not yet met); this is plan 40-07's own closing-time bookkeeping to finalize, per this project's established multi-plan-requirement discipline.
- **`VarargEvidence` instead of `DataObjectEvidence`** for the two new tests only, to route evidence to the plan-mandated `evidence/` directory without touching the shared, pre-existing, stale-wired `kettle.dataObjectEvidence.dir` property (which every OTHER test in this file still legitimately uses) -- see `deferred-items.md`.
- **Facade located by scanning, not hardcoded** -- `http4kRoutingFacadeClassBytes` searches for a `*$package$.class` entry under `org/http4k/routing/` that actually declares a `routes` method, rather than assuming the file-facade's own base name (`Http$package$`), matching this plan's own "measured, not assumed" mandate.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] `kettle.dataObjectEvidence.dir` stale-property hazard prevented evidence from landing at the plan-mandated path**
- **Found during:** Task 1, first test run of the new SC1 test
- **Issue:** `Http4kConsumerProofTest`'s own `DataObjectEvidence.record(...)` (used by every pre-existing test in this file) writes into `.planning/phases/31-data-object-derivation/evidence/` -- a gitignored, archived, pre-v1.4-milestone-move path -- not this phase's own `evidence/` directory the plan's own acceptance criteria requires.
- **Fix:** the two new tests use `VarargEvidence.record(...)` instead (40-05's own recorder, already correctly wired via `kettle.varargEvidence.dir` to this phase's `evidence/` directory). The shared Gradle property and every pre-existing test's own evidence path are untouched.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (two `record` call sites)
- **Verification:** re-ran both new tests; evidence files confirmed present at `.planning/phases/40-generic-array-vararg-support/evidence/40-06-sc{1,2}-*-scala-*.txt`
- **Committed in:** `f54db32f` (SC1), `270f93fd` (SC2)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Necessary for the plan's own acceptance criteria (evidence files at the mandated path) to be satisfiable at all. No scope creep -- the underlying shared property is deliberately left unfixed and logged in `deferred-items.md`, matching this project's own established precedent (37-03, 38-06, 39-04 all found and left it unfixed).

## Issues Encountered

- Constructing a real `kotlin.Pair(Method, HttpHandler)` in Scala 3 required an explicit type ascription (`: kotlin.jvm.functions.Function1[Request, Response]`) on the lambda argument -- a Scala `Tuple2` type-infers the wrong second-parameter shape otherwise. Resolved by ascribing the lambda explicitly, matching this file's own pre-existing `kotlin.Pair` construction precedent from the synthetic `varargFixture`.
- `Response(status, ...)` in this http4k version requires an explicit `version` argument (`"HTTP/1.1"`) -- the single-arg `Response(Status.OK)` invoke-sugar form used by an earlier, unrelated KDoc snippet in this same file does not resolve here (a pre-existing, already-routed `@JvmOverloads` default-bridge gap named elsewhere in this file's own history, not a new finding).

## User Setup Required

None -- no external service configuration required.

## Next Phase Readiness

- Plan 40-07 (closing) has everything it needs to render Phase 40's final gate evidence: SC1/SC2 PARTIAL (with the exact measured blocker, quoted evidence, and a routed follow-up), SC3/SC4 PASS. `VARARG-01` should stay Pending in `REQUIREMENTS.md` -- plan 40-07's own job is to decide, given the measured PARTIAL, whether the requirement closes as "Validated with a known residual gap" or stays open pending the `@targetName` follow-up; this plan does not make that call.
- No blockers to plan 40-07 proceeding. The routes-overload collision blocker is fully named, evidenced, and routed (`deferred-items.md`) -- not a silent gap.

---
*Phase: 40-generic-array-vararg-support*
*Completed: 2026-09-16*

## Self-Check: PASSED

All 7 claimed files confirmed present on disk; both claimed commit hashes (`f54db32f`, `270f93fd`) confirmed present in `git log --all`.
