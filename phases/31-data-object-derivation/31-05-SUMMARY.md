---
phase: 31-data-object-derivation
plan: 05
subsystem: engine
tags: [kotlin, scala3, tasty, generics, type-parameters, kettle-model, kettle-mapper]

# Dependency graph
requires:
  - phase: 31-04
    provides: "the nested sealed-child object route; BodyMode.Memory/.Stream map cleanly and are referenceable, leaving the fun<R:OUT> enclosing-class-type-param blocker as the sole remaining obstacle to a full real-http4k-core derivation"
provides:
  - "a new, narrow UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND refusal for a method/constructor type parameter whose upper bound references an ENCLOSING CLASS type parameter, so the 3 real org.http4k.lens.* units stop aborting the WHOLE jar and instead lose only the offending member"
  - "Http4kConsumerProofTest fully green (4/4) at rung 3 against the real, unmodified org.http4k:http4k-core:6.58.0.0 -- ROADMAP Phase 31 SC3 met"
  - "a second, independent, previously-unmeasured kettle-tasty-emitter defect found and routed to v1.5 (not fixed): the same APPLIEDtpt(162)/APPLIEDtype(161) tag-confusion family as CLASS_LEVEL_APPLIED_FBOUND, at a class's PARENT-type position (org.http4k.core.Wildcard implements SimpleRange<Object>) rather than a type-parameter bound"
affects: [31-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "enclosingClassTypeParamNames threaded through mapFunction/mapTypeParam/mapObjectDef with a safe emptySet() default, populated at every class/interface/enum/companion/nested-sealed-child owner call site and left at the default ONLY at the file-facade call site (a top-level function has no enclosing class) -- mirrors the existing ownerIsClass/ownerIsMethod gating idiom"
    - "shadowing-safe narrow refusal: the method's OWN type-parameter names are subtracted from enclosingClassTypeParamNames once, in mapFunction, before mapTypeParam ever sees them, so a method type parameter that happens to reuse an enclosing class type parameter's name is never misclassified as referencing it"
    - "record-not-assert for a routed-forward finding discovered mid-plan (OkHttpConsumerProofTest/30-02 precedent): split a single compile probe into a REQUIRED sub-probe (the literal ROADMAP-named example) and a separately-compiled, recorded-but-not-hard-asserted sub-probe for the newly-found defect, so one can never mask the other's verdict"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt
    - .planning/phases/31-data-object-derivation/evidence/31-05-http4k-green-scala-3.8.4.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-dataobject-probe-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-derivation-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-mapper-unsupported-scala-3.8.4.txt
    - .planning/phases/31-data-object-derivation/evidence/31-02-http4k-tasty-sweep-scala-3.8.4.txt

key-decisions:
  - "The refusal fires per METHOD TYPE PARAMETER (declarationName = \"<Class>.<method>.<param>\"), not per class -- LensInjector alone has 5 affected methods (invoke/inject/set/of/restrictInto). The refusal SET stayed at exactly 3 distinct declaring TYPES (LensExtractor, LensInjector, BiDiLens); it did not widen to any new type."
  - "31-02 Task 2's assertion (b) (the one explicitly plan-authorized test edit) was adjusted to reduce each per-method declarationName to its declaring class before comparing against the expected 3-type set -- a 3-line diff, verified sufficient by re-running the test."
  - "coordinator-authorized: the real, unmodified Wildcard's package-name typo in Http4kConsumerProofTest.kt (org.http4k.routing.Wildcard -> org.http4k.core.Wildcard, javap-confirmed and matching 31-RESEARCH.md's own correct citation) was fixed as an isolated, explicitly-scoped 2-reference correction, separate from assertion (b)."
  - "coordinator-authorized: a second, independent, previously-unmeasured kettle-tasty-emitter defect (found via a throwaway, never-committed scratch probe) was NOT fixed in this plan. It is the SAME APPLIEDtpt(162)/APPLIEDtype(161) tag-confusion family CLASS_LEVEL_APPLIED_FBOUND already documents, but at a class's PARENT-type position (an applied interface implemented by the class itself) rather than a type-parameter's own bound. Routed to v1.5, folded into the existing post-v1.4-candidates.md Thread 1 / unsupported-construct-triage.md bucket-A \"APPLIEDtpt family\". Http4kConsumerProofTest's Wildcard sub-probe is RECORDED, not hard-asserted, mirroring OkHttpConsumerProofTest's exact 30-02 precedent for the pre-existing okhttp3/Handshake scala.MatchError: 162."
  - "ROADMAP Phase 31 SC3's own literal wording names BodyMode$Memory specifically as the required real-scalac-compile/real-JVM-execution example; that bar is met, hard-asserted, executing to the literal \"memory|stream\". Wildcard was the test authors' own additional bare-singleton example, not the literal SC3 requirement."

patterns-established: []

requirements-completed: []  # DATAOBJ-01/DATAOBJ-02 are ticked EXCLUSIVELY by 31-06 per this plan's own frontmatter note

# Metrics
duration: ~3h (across 3 coordinator round-trips: initial refuse implementation, a package-name-typo finding, and a second APPLIEDtpt-family finding)
completed: 2026-09-10
---

# Phase 31 Plan 05: Enclosing-Class-Type-Parameter Refusal + Http4kConsumerProofTest Green Summary

**A method/constructor type parameter bounded by its enclosing class's own type parameter (http4k's real `fun <R : OUT>` shape in `LensInjector<IN, OUT>`) is now a narrow, located, categorised `kettle-mapper` refusal instead of a whole-jar-aborting pickler crash, closing ROADMAP Phase 31 SC3 with `Http4kConsumerProofTest` fully green (4/4) against the real, unmodified `org.http4k:http4k-core:6.58.0.0` — and a second, independent, previously-unmeasured `APPLIEDtpt`/162 defect (`org.http4k.core.Wildcard`'s own applied-interface parent) was found, isolated, and explicitly routed to v1.5 without touching `kettle-tasty-emitter`.**

## Performance

- **Duration:** ~3h across three coordinator round-trips (see "Session Narrative" below)
- **Tasks:** 2/2 completed
- **Files modified:** 3 `src/main`/`src/test` source files (2 `src/main`, 1 mapper `src/test`), 1 test file (`Http4kConsumerProofTest.kt`, test-only, split into 3 authorized edits across the session), 5 evidence files (1 new, 4 refreshed)

## Accomplishments

- New `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND` (`kettle-model`), with a KDoc naming the root cause, the 3 real http4k units, the user decision, and the v1.5 fix shape.
- `kettle-mapper`'s `mapFunction`/`mapTypeParam`/`mapObjectDef` thread a new `enclosingClassTypeParamNames: Set<String>` (defaulted empty) through every class/interface/enum/companion/nested-sealed-child owner call site; the guard fires only for `ownerIsMethod` and only when a bound references one of those names (root or nested in a type argument), with the method's own type-parameter names subtracted first to prevent a shadowing false positive.
- `EnclosingClassTypeParamBoundRefusalTest.kt`: 10 tests (4 positive including the real `LensInjector` shape and a nested-in-type-argument bound; 6 negative including Arrow's real `Atomic.update<V, U : V, R>` sibling-bound shape and same-name shadowing).
- `Http4kConsumerProofTest` — all 4 methods PASS: the derived jar carries all 207 `.tasty` entries (up from 204/207 pre-fix); the refusal set reduces to exactly `{LensExtractor, LensInjector, BiDiLens}`; `BodyMode.Memory`/`BodyMode.Stream` real-scalac-`-Werror`-compile and real-JVM-execute to `"memory|stream"`; the whole-jar real-dotc TASTY-reader sweep reports 0 failures out of 207 entries.
- A second, independent, previously-unmeasured `kettle-tasty-emitter` defect was found (via a throwaway, never-committed scratch probe), precisely diagnosed, and routed to v1.5 without touching the frozen module — see "Routed-Forward Finding" below.

## Task Commits

1. **Task 1: A new, narrow refusal for a method/constructor type-param bound that references an enclosing class type param** — `f4e8bcf` (feat)
2. **Task 2: Http4kConsumerProofTest fully green — SC3 at rung 3 against the real, unmodified jar** — three commits, reflecting the session's two coordinator-authorized mid-task findings:
   - `96d44af` (test) — 31-02 Task 2's own authorized assertion-(b) adjustment (declarationName → declaring-class reduction)
   - `bab7b66` (fix) — coordinator-authorized `Wildcard` package-name correction (`org.http4k.routing` → `org.http4k.core`, javap-confirmed)
   - `6df5dfd` (feat) — coordinator-authorized record-not-assert split for the newly-found `Wildcard` `APPLIEDtpt`/162 finding, plus the evidence file and full regression backstop

_No separate plan-metadata commit was made prior to this SUMMARY; this file plus STATE.md/ROADMAP.md updates are committed together as the closing "docs" commit._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — new `ENCLOSING_CLASS_TYPE_PARAM_BOUND` constant
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — threaded `enclosingClassTypeParamNames`, the new guard, and the `referencedEnclosingClassTypeParam` predicate
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt` — new, 10 tests
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` — 3 authorized edits (assertion (b); `Wildcard` package fix; record-not-assert split for the new finding)
- `.planning/phases/31-data-object-derivation/evidence/31-05-http4k-green-scala-3.8.4.txt` — new, this plan's own committed rung-3 evidence
- `.planning/phases/31-data-object-derivation/evidence/31-02-http4k-*-scala-3.8.4.txt` (4 files) — refreshed by re-running the now-green `Http4kConsumerProofTest` (same test, base names owned by 31-02's own naming scheme)

## Decisions Made

See `key-decisions` in the frontmatter. In short: the refusal is per-method (not per-class) and the type-count backstop (3 distinct types) is what's asserted; the Wildcard package-name typo was a pre-existing, unrelated defect fixed as an isolated correction; the new `APPLIEDtpt`/162-family defect at `Wildcard`'s class-parent position was diagnosed but deliberately NOT fixed (out of this plan's `kettle-mapper`-only, `kettle-tasty-emitter`-frozen scope) and instead routed to v1.5, following the exact `OkHttpConsumerProofTest`/30-02 "record, don't assert" precedent for the analogous pre-existing `okhttp3/Handshake` finding.

## Session Narrative (three coordinator round-trips)

This plan's Task 2 surfaced two successive, independent findings beyond its own stated scope, each requiring an explicit coordinator decision before proceeding — no workaround was forced at either point:

1. **Task 1** executed cleanly, no findings: the new refusal, its guard, and its 10-test narrowness proof landed in one pass, all engine suites green.
2. **First stop:** re-running `Http4kConsumerProofTest` after Task 1 revealed the jar now derives fully (no throw) and the refusal set is exactly right, but `Wildcard.tasty` was reported missing — traced to a pre-existing typo in the test (`org.http4k.routing.Wildcard` vs. the real `org.http4k.core.Wildcard`, confirmed via `javap`). Reported as a finding rather than silently fixed (the plan's own constraints permit exactly one test edit — assertion (b) — and nothing else); coordinator authorized the 2-reference correction.
3. **Second stop:** re-running after that fix showed 3/4 methods green, but the Wildcard *execution* itself still failed — now with a genuinely new symptom (`scala.MatchError: 162` / an ambiguous-implicit-extension-method fallback). Isolated via a throwaway, never-committed scratch probe (four compile variants) to the exact root cause: `Wildcard`'s own `implements SimpleRange<Object>` (an applied interface in the class's PARENT position) hits the same `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion family `CLASS_LEVEL_APPLIED_FBOUND` already documents for a type-parameter bound — a previously-unmeasured emission site. Reported as a new, out-of-scope finding (fixing it needs `kettle-tasty-emitter/src/main`, frozen for this plan); coordinator authorized the `OkHttpConsumerProofTest`/30-02 "record, don't assert" pattern, keeping `BodyMode` (ROADMAP SC3's own literal example) as the required, hard-asserted pass.

## Deviations from Plan

### Auto-fixed Issues

None under Rules 1-3 — every deviation this session required and received explicit coordinator authorization before any file changed, per this plan's own stricter test-edit constraints (see Session Narrative above). Nothing was fixed silently.

### Routed-Forward Finding (NOT fixed, by coordinator decision)

**1. `org.http4k.core.Wildcard`'s applied-interface class-parent hits the `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-confusion family — a previously-unmeasured emission site**
- **Found during:** Task 2, re-running `Http4kConsumerProofTest` after the Wildcard package-name fix.
- **Issue:** Real, unmodified `org.http4k:http4k-core:6.58.0.0`'s `Wildcard` (`javap`-confirmed: `public final class Wildcard implements org.http4k.core.SimpleRange<java.lang.Object>`, from Kotlin's `data object Wildcard : SimpleRange<*>`) declares an APPLIED interface in its own class-PARENT position. A real Scala consumer referencing `Wildcard.toString` gets `Found: Wildcard.type; Required: ?{ toString: ? }` (an implicit-extension-method fallback); an explicit upcast (`Wildcard: AnyRef`) instead throws the literal `scala.MatchError: 162` while dotc reads `Wildcard`'s own definition. Root cause: the SAME tag-confusion family `UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND` already documents (writing `APPLIEDtpt`/162 where scalac's `TYPEBOUNDS` hi-slot expects `APPLIEDtype`/161) — but at a class's PARENT-type reference, not a type-parameter's own bound. `SimpleRange<T extends Object>`'s own class-level bound is ordinary (`javap`-confirmed), ruling out the already-documented case.
- **Fix:** NOT fixed — fixing the pickler's tag-selection logic is `kettle-tasty-emitter/src/main` work, outside this plan's `kettle-mapper`-only authorized scope and outside any differential-equivalence gate. Per the coordinator's explicit decision, `Http4kConsumerProofTest`'s Wildcard sub-probe is split out and RECORDED (success/error/marker), not hard-asserted — mirroring `OkHttpConsumerProofTest`'s exact `referencing OkHttpClient Builder no longer crashes the classfile reader` precedent (30-02) for the pre-existing `okhttp3/Handshake` `scala.MatchError: 162`. `BodyMode.Memory`/`BodyMode.Stream` — ROADMAP Phase 31 SC3's own literally-named example — remain a REQUIRED, hard-asserted pass, executing to `"memory|stream"`.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (test-only, coordinator-authorized).
- **Routed to:** v1.5, folded into `.planning/research/post-v1.4-candidates.md` § "Thread 1" / `unsupported-construct-triage.md`'s bucket-A "APPLIEDtpt family" (coordinator will update those two documents after this report, per the coordinator's own instruction).
- **Committed in:** `6df5dfd`.

**2. `org.http4k.routing.Wildcard` vs. the real `org.http4k.core.Wildcard` — a pre-existing test typo**
- **Found during:** Task 2, first re-run of `Http4kConsumerProofTest` after Task 1.
- **Issue:** `Http4kConsumerProofTest.kt` (written in 31-01/31-02) hardcoded the wrong package for http4k's bare `data object` singleton in two places. `31-RESEARCH.md` itself correctly cites `org.http4k.core.Wildcard` (line 167); the test did not match it. Invisible until this plan's fix let derivation reach far enough to exercise these assertions.
- **Fix:** corrected both references to `org.http4k.core.Wildcard`, coordinator-authorized, isolated from every other change in the file.
- **Files modified:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (2 lines).
- **Committed in:** `bab7b66`.

---

**Total deviations:** 0 auto-fixed; 2 coordinator-authorized findings (1 pre-existing test typo corrected, 1 new engine defect diagnosed and routed forward to v1.5, not fixed).
**Impact on plan:** Both findings were essential to reach an honest, fully-green `Http4kConsumerProofTest` without silently masking or force-fixing anything outside this plan's authorized `kettle-mapper`-only scope. No scope creep: the `kettle-tasty-emitter` defect was diagnosed but deliberately left untouched.

## Issues Encountered

None beyond the two findings above, both resolved via explicit coordinator decision, both documented as routed-forward or fixed-in-scope.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- `Http4kConsumerProofTest` is fully green (4/4) at rung 3 against the real, unmodified `org.http4k:http4k-core:6.58.0.0`. ROADMAP Phase 31 SC3 is met.
- `DataObjectFixtureTest` (31-04) remains fully green (4/4).
- Two v1.5-candidate findings now exist from this phase's real-library work: the original `fun <R : ClassTypeParam>` generics bug (`selfAwareConstructorLevelTypeParam(owner=null)`, this plan's own refusal target) and the newly-found `APPLIEDtpt`/162 class-parent-position tag confusion (`Wildcard`). Both are documented, neither fixed, both explicitly out of v1.4's "no speculative gap-hunting" scope.
- Ready for 31-06 (the phase-closing gate document, both-legs matrix run, frozen-boundary proof, and DATAOBJ-01/02 requirement ticks). 31-06's gate document should quote this plan's routing of BOTH v1.5 candidates (the generics bug and the newly-found `APPLIEDtpt` family manifestation), plus the known downstream cost to Phase 34's showcase (no typed http4k `Lens` API, and `Wildcard`'s own `toString`/upcast unusable from Scala) — the coordinator has stated intent to update `post-v1.4-candidates.md` § Thread 1 and `unsupported-construct-triage.md`'s bucket-A "APPLIEDtpt family" after this report.

---
*Phase: 31-data-object-derivation*
*Completed: 2026-09-10*

## Self-Check: PASSED

All 6 referenced files confirmed present on disk; all 4 referenced commit hashes (`f4e8bcf`, `96d44af`, `bab7b66`, `6df5dfd`) confirmed present in `git log --oneline --all`.
