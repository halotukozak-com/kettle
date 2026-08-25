---
phase: 05-sealed-hierarchies
plan: 06
subsystem: testing
tags: [tasty, scalac, kotlinc, sealed-trait, sealed-abstract-class, child-annotation, kotlin, real-pipeline, acceptance]

# Dependency graph
requires:
  - phase: 05-sealed-hierarchies
    provides: "05-02's real IR extraction of sealed hierarchies, 05-03's @Child pickler shapes, and 05-04's
      SealedHierarchySynthesis mapper wiring -- this plan drives all three, end to end, with real Kotlin
      source instead of hand-built fixtures or unit-level extraction"
provides:
  - "SealedHierarchyAcceptanceTest -- SEALED-01's real-pipeline evidence: a real Kotlin sealed interface,
     sealed class, object subtype, and the refuse-to-seal safety rule, all through real kotlinc + the real
     Kettle plugin + real scalac"
  - "MultiFileSealedHierarchyAcceptanceTest -- SEALED-02's real-pipeline evidence: subclass discovery
     complete across 3- and 4-file fixtures, order-independent"
  - "NestedSealedHierarchyAcceptanceTest -- SEALED-03's real-pipeline evidence: multi-level exhaustiveness
     from real Kotlin source at the root, expanded into an intermediate node's own leaves, and at the
     intermediate node directly"
  - "SEALED-01/SEALED-02/SEALED-03 marked [x] Complete in .planning/REQUIREMENTS.md, with the Traceability
     table updated, against a fully green two-matrix-leg downstream gate"
affects: []

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Real-pipeline acceptance idiom reused verbatim from SimpleEnumAcceptanceTest: consumerResult (with
       -Werror) / consumerResultWithoutWerror, KettleEmittedClasspath.from() fixture helper, out.kettleWarnings
       assertion for a clean fixture"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultiFileSealedHierarchyAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt
  modified:
    - .planning/REQUIREMENTS.md

key-decisions:
  - "Measured (both matrix legs): scalac accepts a match over an intermediate sealed node (NestedChild) with
     an extra case naming its parent's OTHER child (OtherChild, which belongs to Nested, not NestedChild) as
     a plain [E030] Match case Unreachable WARNING, not a hard error -- a plain (non -Werror) compile
     succeeds. The test asserts this under -Werror (promoting the warning to a hard failure), the same idiom
     already used for every other negative assertion in these three classes, rather than expecting an
     outright rejection without -Werror."
  - "No production code was touched by this plan -- SEALED-01/02/03 close purely on the strength of 05-02
     (IR extraction), 05-03 (pickler), and 05-04 (mapper)'s already-landed production code, exercised here
     for the first time end-to-end from real Kotlin source. All 19 new tests passed on the FIRST attempt on
     both matrix legs except one assertion-shape correction (see Deviations)."
  - "SEALED-01, SEALED-02 and SEALED-03 are now [x] Complete in .planning/REQUIREMENTS.md -- this is the only
     plan in Phase 5 permitted to make that edit, per every prior plan's own explicit scope note."

patterns-established: []

requirements-completed: [SEALED-01, SEALED-02, SEALED-03]

# Metrics
duration: 45min
completed: 2026-08-25
---

# Phase 5 Plan 6: Real-Pipeline Sealed Hierarchy Acceptance Summary

**Three new real-kotlinc-to-real-scalac acceptance test classes (19 tests total) close SEALED-01/02/03 in REQUIREMENTS.md: a real Kotlin `sealed interface`/`sealed class`/object subtype/nested-refuse-to-seal case, a 3-/4-file multi-file discovery proof, and a multi-level (root/intermediate) exhaustiveness proof, all through the real Kettle plugin against real scalac 3.3.8 and 3.8.4.**

## Performance

- **Duration:** ~45 min
- **Completed:** 2026-08-25
- **Tasks:** 3/3 completed
- **Files modified:** 4 (3 created, 1 modified)

## Accomplishments

- `SealedHierarchyAcceptanceTest` (8 tests): a real Kotlin `sealed interface Shape` compiles cleanly and
  emits `.tasty` for root and children; a Scala 3 consumer sees a genuine `sealed trait` (not an `enum` --
  `values`/`valueOf`/`fromOrdinal` are absent from `Shape`'s declared members via `TastyInspector`); an
  exhaustive match is clean under `-Werror` and a non-exhaustive one is diagnosed; a real `sealed class Expr`
  maps to a Scala 3 sealed ABSTRACT class (instantiating `new kettle.sample.Expr()` fails to compile) and is
  exhaustiveness-checked; a real `object Loading : Result` participates in exhaustiveness (typechecking only,
  per this phase's explicit runtime-behaviour-out-of-scope note); and a real nested subclass (`Tree.Leaf`)
  triggers the exact refuse-to-seal diagnostic and leaves `Tree` genuinely OPEN (a match with no default case
  is diagnosed, proving Kettle failed SAFE rather than emitting a dangling `@Child`).
- `MultiFileSealedHierarchyAcceptanceTest` (5 tests): `Shape`/`Circle`/`Square` spread across three separate
  `.kt` files discover completely regardless of file order (including root-file-last); a fourth file
  (`Triangle.kt`) added to the same hierarchy is also discovered, both by a fresh `.tasty` file and by a
  match omitting it now being diagnosed.
- `NestedSealedHierarchyAcceptanceTest` (6 tests): a real two-level Kotlin hierarchy (`Nested` sealed
  interface / `NestedChild` intermediate sealed interface / `LeafA`, `LeafB`, `OtherChild` leaves) proves a
  root-level match naming only the intermediate node is exhaustive; a root-level match EXPANDED into the
  intermediate node's own leaves (never mentioning `NestedChild`'s type) is exhaustive -- the load-bearing
  proof that scalac reads `NestedChild`'s own `@Child` list two levels up from the root, driven entirely by
  real Kotlin IR extraction (05-02) through the real mapper (05-04); the intermediate node is separately
  exhaustiveness-checked in its own right; and the intermediate node does not falsely claim its parent's
  other child (measured: an `[E030] Match case Unreachable` warning, promoted to a hard failure under
  `-Werror`).
- All 19 new tests green on BOTH matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`).
- Full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both legs, plus
  `:kettle-model:checkModelPurity` green, BEFORE `SEALED-01`/`SEALED-02`/`SEALED-03` were ticked.
- `.planning/REQUIREMENTS.md`: all three requirement checkboxes flipped to `[x]`, the three Traceability
  table rows flipped to `Complete`, and the footer date updated -- verified via `git diff` to be the ONLY
  changes (no requirement text, Coverage counts, or unrelated line touched).

## Task Commits

Each task was committed atomically:

1. **Task 1: SEALED-01 from real Kotlin source** - `40dcb73` (test)
2. **Task 2: SEALED-02 across separate files and SEALED-03 across levels** - `5c3e757` (test)
3. **Task 3: Full downstream gate, then close SEALED-01/02/03** - `e26dd1d` (docs)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt` - new: 8 tests,
  4 fixtures (sealed interface root, sealed class root, object subtype, nested-subclass refuse-to-seal)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultiFileSealedHierarchyAcceptanceTest.kt` - new:
  5 tests, 3- and 4-file fixtures, order-independence proof
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt` - new:
  6 tests, a real two-level Kotlin sealed hierarchy spread across 5 files
- `.planning/REQUIREMENTS.md` - `SEALED-01`/`SEALED-02`/`SEALED-03` bullets and Traceability rows flipped to
  `[x]`/`Complete`; footer date updated

## Evidence Mapping (requirement -> test class -> matrix legs)

| Requirement | Test class | 3.3.8 | 3.8.4 |
|---|---|---|---|
| SEALED-01 | `SealedHierarchyAcceptanceTest` (8 tests) | PASSED | PASSED |
| SEALED-02 | `MultiFileSealedHierarchyAcceptanceTest` (5 tests), plus 05-02's `IrModuleExtractorTest` unit rung | PASSED | PASSED |
| SEALED-03 | `NestedSealedHierarchyAcceptanceTest` (6 tests), plus 05-05's hand-built `NestedSealedExhaustivenessAcceptanceTest` rung | PASSED | PASSED |

## Diagnostic Text Measured for Each Non-Exhaustive Leg (real scalac, this plan's own fixtures)

All non-exhaustive assertions in these three test classes check case-insensitively for `exhaustiv` or
`match` in the diagnostic output (never the exact wording, per the project's own never-weaken-this-assertion
convention, and consistent with 05-05's measured finding that scalac 3.3.8 and 3.8.4 word the identical
`E029` diagnostic differently -- `Pattern Match Exhaustivity Error` with a single `1 error found` line on
3.3.8 vs. `Pattern Match Exhaustivity Warning` plus `No warnings can be incurred under -Werror` and both
`1 warning found`/`1 error found` lines on 3.8.4). One additional diagnostic shape was newly measured by this
plan and is not `E029`:

- **The refuse-to-seal diagnostic** (Kettle's own, not scalac's), exactly as frozen by 05-04-SUMMARY.md:
  `"sealed class kettle.sample.Tree: its subclass(es) kettle.sample.Tree.Leaf are declared inside another
  class body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3
  exhaustiveness checking will not apply to it"`, surfaced in `out.kettleWarnings` (prefixed `"Kettle: "` by
  `KettleTastyPipeline`). Asserted by substring (`"exhaustiveness"` and `"Leaf"`), matching 05-04's
  own-documented text verbatim.
- **The intermediate-node-does-not-claim-its-parent's-other-child diagnostic** (new finding, both matrix
  legs, identical): `[E030] Match case Unreachable Warning ... Unreachable case`. Not a hard error without
  `-Werror` -- promoted to a build failure only under `-Werror`, the same idiom this plan already used for
  every non-exhaustiveness negative assertion.

## Decisions Made

See `key-decisions` in frontmatter above. The load-bearing empirical finding is the `[E030]` unreachable-case
warning shape for the parent-child-confusion test in `NestedSealedHierarchyAcceptanceTest` — see Deviations
below for the fix applied.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug in the plan's own test-fixture design] "intermediate node does not claim its parent's other children" measured as a warning, not a rejection**

- **Found during:** Task 2, first run of `NestedSealedHierarchyAcceptanceTest` on `-PscalaTestVersion=3.3.8`
- **Issue:** The plan's own action text anticipated two possible outcomes ("scalac either rejects it outright
  as an impossible type test, or... the exhaustive version without it was already clean... prefer asserting
  the clean-without-OtherChild fact if the rejection form differs between legs"). The test as first written
  asserted plain (non-`-Werror`) rejection via `consumerResultWithoutWerror`. Measured behaviour on the first
  real run: scalac accepts the match with `case o: kettle.sample.OtherChild => 2` under `NestedChild` as a
  syntactically valid but semantically impossible type test, reporting only `[E030] Match case Unreachable
  Warning` — a WARNING, not an ERROR, so the plain compile succeeded (`success == true`) and the assertion
  failed.
- **Fix:** Switched the helper from `consumerResultWithoutWerror` to `consumerResult` (which passes
  `-Werror`), promoting the unreachable-case warning to a hard compile failure, and added an assertion that
  the diagnostic mentions "unreachable" (or, defensively, "not a member" in case a future scalac version
  rejects it outright as a type error instead) — the exact idiom already used by every other negative
  assertion in this file and in `SimpleEnumAcceptanceTest`'s established pattern.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt`
- **Verification:** All 6 tests in this file pass on both matrix legs (`-PscalaTestVersion=3.3.8` and `=3.8.4`)
- **Committed in:** `5c3e757` (Task 2 commit — the fix was made and verified before that commit was created;
  no separate follow-up commit was needed)

---

**Total deviations:** 1 auto-fixed (1 Rule-1 test-fixture correction, resolving an ambiguity the plan's own
action text explicitly flagged as an open question to settle empirically)
**Impact on plan:** Necessary to make the assertion match real, measured scalac behavior. No production code
was touched; no scope creep.

## Issues Encountered

None beyond the one deviation documented above. No production bug was surfaced by running any of these 19
tests for the first time against real scalac — all three plans this round drives (05-02's extraction, 05-03's
pickler, 05-04's mapper) behaved exactly as their own SUMMARY.md files predicted when exercised end-to-end
with genuine Kotlin source for the first time.

## User Setup Required

None - no external service configuration required.

## Runtime Behaviour of `object` Sealed Subtypes (explicit scope statement, per this plan's own `<output>` directive)

Runtime behaviour of a Kotlin `object` sealed subtype remains explicitly OUT OF SCOPE for this phase.
`SealedHierarchyAcceptanceTest`'s object-subtype test (`a Kotlin object subtype participates in
exhaustiveness`) is TYPECHECKING only: a Kotlin `object` compiles to a JVM class with an `INSTANCE` field, not
Scala's `MODULE$`, and calling into it from executed Scala 3 code would throw at runtime today. This is
consistent with 05-RESEARCH.md Pattern 4 (scalac's exhaustiveness checking is driven purely by the `SEALED`
TASTY flag plus `@Child` TASTY annotations, with no JVM-level marker involved) and with this phase's own
stated scope: SEALED-01/02/03 are COMPILE-TIME requirements. A sealed subtype that is a Kotlin data class
continues to get Phase 4's `CaseClassRuntimeBacking` automatically (unrelated to sealedness); a Kotlin
`object` subtype gets no runtime backing, and giving it one is out of scope here.

## Next Phase Readiness

- `SEALED-01`, `SEALED-02` and `SEALED-03` are now `[x]` Complete in `.planning/REQUIREMENTS.md`, closing
  Phase 5 (Sealed Hierarchies) at the requirements level.
- Phase 5 is now fully executed (05-01 through 05-06, all six plans complete). Recommend running
  `/gsd:verify-work` (or a fresh phase-goal verifier) against Phase 5's own success criteria before formally
  advancing to Phase 6 (Extension Functions & Objects), mirroring the same discipline Phase 4's
  04-VERIFICATION.md re-check recommendation established.
- No blockers for Phase 6.

---
*Phase: 05-sealed-hierarchies*
*Completed: 2026-08-25*

## Self-Check: PASSED

- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SealedHierarchyAcceptanceTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/MultiFileSealedHierarchyAcceptanceTest.kt
- FOUND: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedSealedHierarchyAcceptanceTest.kt
- FOUND: 40dcb73 (test(05-06): real-pipeline acceptance for SEALED-01)
- FOUND: 5c3e757 (test(05-06): real-pipeline acceptance for SEALED-02/SEALED-03)
- FOUND: e26dd1d (docs(05-06): close SEALED-01/02/03 against a fully green two-leg downstream gate)
