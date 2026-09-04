---
phase: 04-data-classes-enums
plan: 04
subsystem: kettle-tasty-emitter
tags: [scala3, tasty, pickler, case-classes, applied-types, owner-qualified-types]

# Dependency graph
requires:
  - phase: 04-data-classes-enums
    provides: "04-01's CaseClassGroundTruthTest/EnumGroundTruthTest measured node sequences (CASE_ACCESSOR_FLAG_TAGS, ENUM_VALUES_APPLIED_TAG, the Mirror.Sum owner-qualified reference); 04-02's Scala3ClassDef.isCase/ctorParams/caseAccessors fields and Scala3TypeRef.owner/typeArguments/MIRROR_PRODUCT/array()"
provides:
  - "Scala3TreePickler writes real constructor value parameters (PARAM, not EMPTYCLAUSE), case-accessor PARAM fields flagged CASEaccessor, and the CASE flag for case classes"
  - "Scala3TreePickler writes owner-qualified type references (scala.deriving.Mirror.Product) recursively, to arbitrary owner-chain depth"
  - "Scala3TreePickler writes applied type references (scala.Array[Color]) via APPLIEDtpt (162)"
  - "CaseClassShapeAcceptanceTest: real-scalac typechecking proof (both matrix legs) that a hand-built case class plus companion round-trips, its members are callable, it destructures, and its TASTY is really read"
affects: [04-06, 04-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "requireSupportedReference replaces requireNoTypeArguments: only an applied TYPE-PARAMETER reference is unsupported now (higher-kinded types, out of Phase 4 scope); an applied concrete reference is legal and routes through appliedType"
    - "Owner-qualified references are written recursively (ownerReference/ownerModuleTypeRef), never special-cased to depth 1 — proven by a genuine two-level owner chain test, not just the one-level Mirror.Product case"
    - "Named-lookup pickler tests must go through NameTableWriter -> TastyFileWriter.assemble -> TastyDump.parse (the pickled() helper) rather than a raw AstDecoder.decode(asts) with no names list — the latter silently nulls out every .name"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt

key-decisions:
  - "Case-accessor flag tag sequence is exactly [CASEaccessor] (CaseClassGroundTruthTest.CASE_ACCESSOR_FLAG_TAGS) — one flag, no others, matching real scalac measurement."
  - "In pickleClass's TEMPLATE, case-accessor PARAM nodes PRECEDE the parents/primary-constructor/synthetic-member sequence (typeParams, caseAccessors, parents, constructor, members, in that order) — matching CaseClassGroundTruthTest's measured child order."
  - "Owner-qualified reference node sequence: TYPEREF(<name>) -> THIS -> TYPEREF(<owner>$) -> TERMREFpkg(<owner package>), recursing through another THIS/TYPEREF hop per additional owner level. Reproduces EnumGroundTruthTest's measured Mirror.Sum shape with Product substituted for Sum."
  - "Applied-type tag is TastyFormat.APPLIEDtpt() (162), matching EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG — the tag a declared applied-generic result type uses, not APPLIEDtype (161, reserved for an already-resolved field's own type)."
  - "No pickler production-code change was needed for the case-class companion's apply/unapply: Scala3ObjectDef's existing defDef(it, owner = null) path already expresses a parameter whose type is the companion's own class (POINT), confirmed by CaseClassShapeAcceptanceTest actually compiling against real scalac rather than by inspection alone."
  - "This pickler's parent/param-type encoding deliberately diverges from dotc's own measured shapes in three places (IDENTtpt for trait parents instead of SELECTtpt; a fresh TYPEREF for unapply's result instead of a SHAREDtype back-reference) — each divergence is proven real-scalac-accepted by CaseClassShapeAcceptanceTest, not asserted byte-for-byte against ground truth, per the plan's own class-KDoc instruction."
  - "Scala3ClassDef's caseAccessors invariant was loosened (already committed in the prior wip session, kept as-is) from an unconditional caseAccessors==ctorParams-by-name check to '!isCase || caseAccessors match'  plus a new 'isCase || caseAccessors.isEmpty()' guard — required so a NON-case class can carry ctorParams (Phase 5's plain-constructor shape) without also being forced to declare caseAccessors."

patterns-established:
  - "A throwaway Scala3ObjectDef with one zero-arg method is the minimal fixture for asserting a single declared-type's pickled node shape in isolation, reused across the owner-qualified and applied-type tests"

requirements-completed: []  # DATA-01 deliberately NOT closed — this plan proves the shape from hand-built Scala3SourceUnit values only; 04-07 (real Kotlin source) and 04-09 (runtime backing) close it for real

# Metrics
duration: ~25min this session (resumed from a session-limit interruption; production code for Tasks 1/2 was already committed in wip 66d37b7 by the interrupted prior session — this session added/repaired all test coverage and wrote Task 3's acceptance test from scratch)
completed: 2026-08-17
---

# Phase 4 Plan 04: Case Class TASTY Shape (Constructor Params, Case Accessors, CASE Flag, Owner-Qualified and Applied Type References) Summary

**`Scala3TreePickler` now writes a genuine Scala 3 case class (real constructor PARAMs, CASEaccessor-flagged
case-accessor fields, the CASE flag) plus owner-qualified (`Mirror.Product`) and applied (`Array[Color]`) type
references, proven against real scalac 3.3.8/3.8.4 by a new `CaseClassShapeAcceptanceTest` that a hand-built `Point`
case class typechecks, is callable, destructures, and correctly rejects unknown members.**

## Performance

- **Duration:** ~25 min this session
- **Completed:** 2026-08-17
- **Tasks:** 3/3 complete
- **Files modified:** 4 (1 new test file, 2 test/production files touched this session, 1 model file whose loosened
  invariant was inherited from the prior wip commit)

## Accomplishments

- `primaryConstructor` writes real `PARAM` nodes per `ctorParams` (still `EMPTYCLAUSE` when empty); case-accessor
  `PARAM` fields flagged `CASEaccessor` are written directly as `TEMPLATE` children, preceding the parents/constructor;
  the `CASE` flag is emitted for `isCase = true`
- `requireNoTypeArguments` replaced with the narrower `requireSupportedReference`: applied concrete references are now
  legal (routed through `appliedType`, tag `APPLIEDtpt`/162); only an applied type- *parameter* reference still throws
- Owner-qualified references (`typeRef`/`ownerReference`/`ownerModuleTypeRef`) recurse to arbitrary depth — proven by a
  genuine two-level owner-chain test, not just the one-level `Mirror.Product` case
- `CaseClassShapeAcceptanceTest` (6 tests, both matrix legs): a hand-built `Point` case class + companion typechecks
  under `-Werror`, every synthesized member is callable, val-pattern and `match` destructuring both compile, an
  undeclared member is correctly rejected, and `tasty-query` sees the full `Product`/`Serializable`/companion `apply`/
  `unapply` surface
- `ClassPickler.kt` has a zero-line diff; `GOLDEN_BOX_ASTS` (Phase 2/3 golden bytes) stays byte-identical; all 33
  `Scala3TreePicklerTest` tests plus all 6 `ClassPicklerTest` tests pass

## Task Commits

Production code for Tasks 1 and 2 (constructor params/case accessors/CASE flag; owner-qualified and applied type
references) was written and committed by the prior, interrupted session as a single WIP commit before it could run any
tests. This session verified that code, fixed two now-stale tests it left behind, added the full behavior-spec test
coverage, and wrote Task 3 from scratch:

0. **wip: Scala3TreePickler production code for Tasks 1+2 (prior interrupted session)** - `66d37b7` (wip, not authored
   by this executor — preserved as-is, verified correct)
1. **Task 1 + Task 2: test coverage for case-class shape and owner-qualified/applied type refs** - `2d166c9` (test)
2. **Task 3: case-class companion members and real-scalac acceptance** - `a955085` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - constructor value parameters,
  case-accessor PARAM fields, CASE flag, owner-qualified/applied type references (production code inherited from prior
  wip session, verified correct by this session's tests)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - 12 new tests covering Task 1/2
  behavior specs; 2 stale throw-based tests rewritten to assert the new legal-applied-type shape
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassShapeAcceptanceTest.kt` - new, 6 tests, real-scalac
  acceptance for the case-class shape end to end
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3ClassDef`'s `caseAccessors` invariant
  loosened to allow a non-case class to carry `ctorParams` without also requiring `caseAccessors` (inherited from prior
  wip session, kept as-is — needed by this session's "plain class with ctorParams but isCase=false" test)

## Decisions Made

See `key-decisions` in frontmatter for the five facts 04-05/04-06 need: the case-accessor flag tag sequence,
case-accessor TEMPLATE-child ordering, the owner-qualified reference node sequence, the applied-type tag, and the
(absence of a) `defDef` change for `unapply`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Two Scala3TreePicklerTest tests asserted stale throw-on-applied-type behavior**

- **Found during:** Task 1/2 test-coverage pass, first `Scala3TreePicklerTest` run this session
- **Issue:** `pickling an object with an applied generic member type throws naming the reference` and
  `pickling a unit with an applied generic type argument throws naming the reference` both asserted
  `IllegalArgumentException` on any applied `Scala3TypeRef`. Task 2's own change makes applied *concrete* references
  legal (only an applied type-parameter reference stays unsupported) — the prior wip session's production code already
  implemented this, but never got to update these two pre-existing tests before its interruption, so they were failing
  against otherwise-correct code.
- **Fix:** Rewrote both to assert the pickle succeeds and produces an `APPLIEDtpt` node, and added a new, separate
  throwing test (`an applied type-parameter reference still throws naming the reference`) to cover the
  actually-still-unsupported case.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt`
- **Verification:** `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*"` — 33/33 pass
- **Committed in:** `2d166c9`

**2. [Rule 1 - Bug] New named-lookup case-class tests initially failed because `templateOf`/`typedefOf` decode with no
name table**

- **Found during:** Task 1 test-coverage pass, first run of the new case-class shape tests
- **Issue:** The existing `templateOf`/`typedefOf` helpers call `AstDecoder.decode(asts)` with no `names` argument, so
  every `.name` on a decoded node comes back `null`. Tests that look up nodes by name (`it.name == "<init>"`,
  `it.name in setOf("x", "y")`) silently found nothing or threw `NoSuchElementException`.
- **Fix:** Added `namedTypedefOf`/`namedTemplateOf` helpers that decode via the existing `pickled()` path (which
  resolves the real name table through `TastyFileWriter.assemble` + `TastyDump.parse`), and routed every name-asserting
  case-class test through them instead of the unnamed `pickle()`/`templateOf()` pair.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt`
- **Verification:** Same test run as above
- **Committed in:** `2d166c9`

---

**Total deviations:** 2 auto-fixed (both Rule 1 — test-only bugs surfaced while completing test coverage the interrupted
prior session never reached; no pickler production-code changes were needed beyond what 66d37b7 already shipped)
**Impact on plan:** Both fixes are internal to test-only code. No architectural changes. Production
`Scala3TreePickler.kt` code was verified correct as inherited, not modified, by this session.

## Issues Encountered

The session resumed mid-plan after a prior session-limit interruption left production code committed (`66d37b7`) but
completely unverified against tests — the plan's own must_haves (`CaseClassShapeAcceptanceTest`, `Scala3TreePicklerTest`
passing) were unconfirmed at start. This session's first priority was running the existing test suite to establish
ground truth (2 pre-existing failures, both explained above), then completing the plan's full test-coverage and Task 3
acceptance-test scope from there. No further issues.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `CASE_ACCESSOR_FLAG_TAGS`/owner-qualified-reference/applied-type-tag facts are proven live in the pickler itself now,
  not just measured in 04-01's ground-truth tests — 04-06 (enum pickling, which needs `Mirror.Sum` and `Array[Color]`)
  and 04-07 (real Kotlin source driving the mapper+pickler for DATA-01) can both build directly on this plan's
  `Scala3TreePickler` changes
- `DATA-01` deliberately left `[ ]` Pending in `.planning/REQUIREMENTS.md`, unchanged by this plan, per this plan's own
  objective
- The runtime limitation (`Point$` has no `MODULE$`, no method bodies — every `CaseClassShapeAcceptanceTest` assertion
  is typechecking-only) is documented in the acceptance test's own class KDoc with an explicit forward pointer to 04-09
- Both matrix legs (`-PscalaTestVersion=3.8.4` default and `=3.3.8`) are green for the whole
  `:kettle-tasty-emitter:test` module, not just the new tests

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-17*

## Self-Check: PASSED

All created/modified files confirmed present on disk (`CaseClassShapeAcceptanceTest.kt`, `Scala3TreePickler.kt`,
`Scala3TreePicklerTest.kt`, `Scala3Tree.kt`, this `04-04-SUMMARY.md`); all cited commit hashes (`66d37b7`, `2d166c9`,
`a955085`) confirmed present in git history.
