---
phase: 08-arrow-real-world-validation
plan: 03
subsystem: testing
tags: [tasty, scala3, ground-truth, applied-types, generics, nested-classes, arrow]

# Dependency graph
requires:
  - phase: 04-data-classes-enums
    provides: EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG, the enum companion's existing applied-type shape
  - phase: 05-sealed-hierarchies
    provides: SealedGroundTruthTest.CLASS_CHILD_ARGUMENT_TAGS, the top-level class-child @Child shape
  - phase: 06-extension-functions-objects
    provides: ExtensionGroundTruthTest.PARENS_FREE_EXTENSION_CLAUSE_TAGS, the extension receiver-clause shapes
provides:
  - Frozen TASTY node-tag sequences for a signature-position applied generic type (recursive)
  - Frozen TASTY node-tag sequences for a method-level DEFDEF type parameter (plain, bounded, extension)
  - Frozen TASTY node-tag sequences and file-layout fact for a nested class inside a class body
  - Frozen TASTY node-tag sequence for a @Child argument naming a nested class child
  - A fixed bug in the shared AstDecoder test instrument (TYPELAMBDAtype/PARAMtype decode)
  - GO-WITH-CAVEAT feasibility verdict for 08-07's nested-class scope
affects: [08-06, 08-07]

# Tech tracking
tech-stack:
  added: []
  patterns: [ground-truth-test-freezes-real-compiler-output, real-compiler-only-never-recollection]

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt

key-decisions:
  - "A general signature-position applied generic type uses the SAME node kind (APPLIEDtpt, tag 162) as the enum companion's already-measured values: Array[Color] result type -- 08-06 lifts the mapper's gate, no new pickler shape needed"
  - "A method-level DEFDEF type parameter matches Scala3TreePickler.constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance flags), not classLevelTypeParam's -- defDef() already calls constructorLevelTypeParam for def.typeParams, so 08-06 needs only a mapper change"
  - "A nested class's own TYPEDEF (plus its own companion VALDEF+TYPEDEF pair) lives entirely inside the outer class's TEMPLATE and inside the SAME .tasty file as the outer class -- Scala3SourceUnit's one-.tasty-per-unit shape is unchanged by 08-07; only Scala3ClassDef needs a new recursive nestedClasses field"
  - "A cross-file reference to a class-nested (non-companion) type cannot use Scala3TreePickler's existing ownerReference/ownerModuleTypeRef shape -- that shape needs a stable THIS singleton path an ordinary class does not have; real scalac uses a SELECTtpt type projection instead, which Kettle's pickler has not implemented and was only partially measured here"
  - "Recommended 08-07 strategy: model Arrow-shaped nested case classes as members of the OUTER's COMPANION OBJECT (extending Scala3ObjectDef, not nesting inside Scala3ClassDef's own TEMPLATE) so ordinary object-member references reuse the already-proven ownerModuleTypeRef machinery, avoiding a brand-new type-projection pickler shape entirely"
  - "[Rule 1 - Bug] Fixed two AstDecoder decode bugs (TYPELAMBDAtype/POLYtype/METHODtype's TypesNames pairing, and PARAMtype's bare-Nat content) blocking decode of any generic constructor call -- a shared test instrument fix, not production code, following 04-01's own precedent for shared-instrument repairs"

patterns-established:
  - "Ground-truth tests may extend the shared AstDecoder test instrument when a genuine decode bug blocks measurement of a real, never-before-exercised TASTY shape -- fix, verify the whole module stays green on both matrix legs, and record it as a Rule 1 deviation"

requirements-completed: []  # ARROW-02 deliberately left [ ] Pending -- this plan is measurement-only, per its own must_haves scope; only a later implementation plan (08-06/08-07) may close it.

# Metrics
duration: 95min
completed: 2026-08-27
---

# Phase 8 Plan 3: Arrow Shape Ground Truth Summary

**Froze real-scalac TASTY shapes for applied generics, method-level type parameters, and nested classes against Arrow's actual Either/Ior shape -- and found the nested-class cross-reference needs a pickler shape Kettle does not yet have, recommending 08-07 route nested case classes through the companion object instead.**

## Performance

- **Duration:** 95 min
- **Started:** 2026-08-27T17:40:00Z
- **Completed:** 2026-08-27T19:15:00Z
- **Tasks:** 4
- **Files modified:** 2 (1 created, 1 shared-test-instrument fix)

## Accomplishments

- `ArrowShapeGroundTruthTest.kt` (4 real-compiler tests, both matrix legs) freezes every shape 08-06/08-07 need: signature-position applied generics (including recursive arguments), method-level DEFDEF type parameters (plain, bounded, and combined with an extension receiver), nested-class TYPEDEF placement, the single-most-important file-layout fact, a cross-file nested-class reference, and a `@Child` argument naming a nested child.
- Confirmed the applied-generics discriminator: Kettle's existing `appliedType()` writer already produces the right node kind for a general signature position -- 08-06 needs only a mapper-gate change, not new pickler code.
- Confirmed the method-type-param discriminator: `defDef()` already calls `constructorLevelTypeParam` for `def.typeParams`, and real scalac's own shape matches it exactly -- 08-06 needs only a mapper change here too.
- Measured the single most important nested-class fact: a nested class's TYPEDEF (and its own companion pair) lives entirely inside the outer class's TEMPLATE and its `.tasty` file -- `Scala3SourceUnit` needs no change, only `Scala3ClassDef`.
- Found a genuine gap: the cross-file reference to a class-nested type needs a `SELECTtpt` type-projection shape Kettle's pickler has never written, and neither the plan's originally-proposed `Outer.Inner[String]` fixture syntax even compiles against real scalac (a plain class has no stable `.`-path into a member type).
- Fixed a real bug in the shared `AstDecoder` test instrument, discovered while pursuing this measurement: it could not decode `TYPELAMBDAtype`/`POLYtype`/`METHODtype`'s `TypesNames` pairs or `PARAMtype`'s bare-Nat content, corrupting every subsequent read whenever a fixture's body called a generic class's constructor (exactly Arrow's own `case class Left[+A](value: A) extends Either[A, Nothing]` shape).

## Task Commits

Each task was committed atomically:

1. **Rule 1 deviation: AstDecoder decode bugs** - `bf93193` (fix)
2. **Task 1: measure applied generic types in signature positions** - `20fed6a` (test)
3. **Task 2: measure method-level type parameters on a DEFDEF** - `4e3fea0` (test)
4. **Task 3: measure nested class placement, file layout, and @Child** - `c7f6d19` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt` - new ground-truth test, 4 tests, all real-scalac measurements
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt` - shared test-instrument bug fix (TYPELAMBDAtype/POLYtype/METHODtype/PARAMtype content decoding)

## Decisions Made

See `key-decisions` in frontmatter. The load-bearing one: 08-07 should model Arrow-shaped nested case classes as companion-object members, not literal class-body-nested TYPEDEFs, to reuse already-proven pickler machinery instead of implementing a brand-new type-projection writer.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] AstDecoder could not decode TYPELAMBDAtype/POLYtype/METHODtype/PARAMtype**
- **Found during:** Task 2 (compiling `Poly.scala`'s `wrap[A](a: A): Box[A] = Box(a)`, whose body calls a generic constructor)
- **Issue:** `AstDecoder`'s `PARAM_PAIR_TAGS` branch assumed `TypesNames` pairs were `(nat, further-node-tree)`, and `PARAMtype` (a separate, length-framed tag whose entire content is two plain Nats with no nested tree at all) was mis-treated as a generic children-list — both corrupted the reader position and crashed or silently mis-decoded every subsequent sibling node. Undetected until now because no prior fixture (Phase 3-7) ever compiled a body that called a generic class's own constructor.
- **Fix:** `PARAMtype`'s content is now consumed as two bare Nats (no recursion); `POLYtype`/`METHODtype`/`TYPELAMBDAtype`'s `TypesNames` content is skipped as raw bytes up to the tag's own declared `end` (the pair fields do not decode cleanly as further nodes, and no ground-truth assertion in this codebase needs their content — they live inside method bodies, never a declaration signature).
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt`
- **Verification:** Whole `:kettle-tasty-emitter:test` module (275+ tests) green on both matrix legs (3.3.8, 3.8.4) after the fix, including every prior ground-truth test unmodified.
- **Committed in:** `bf93193`

**2. [Rule 1 - Bug, fixture-level] The plan's proposed `Outer.Inner[String]` cross-reference syntax does not compile**
- **Found during:** Task 3 (compiling `Outer.scala`'s `User.takeInner`)
- **Issue:** `Outer` is a plain class with no companion object, so it has no stable singleton path for `.`-selection into a member type; real scalac rejects `Outer.Inner[String]` with "Expected a term, but found a type: Outer".
- **Fix:** Used Scala's type-projection syntax, `Outer[_, _]#Inner[String]`, which real scalac accepts -- and measured the resulting `SELECTtpt`-based shape, which is itself the plan's most important finding (see Feasibility verdict below).
- **Files modified:** none (fixture-only, within the same task's file)
- **Verification:** `ArrowShapeGroundTruthTest` compiles and passes on both matrix legs.
- **Committed in:** `c7f6d19`

---

**Total deviations:** 2 auto-fixed (1 bug in shared test infrastructure, 1 fixture-level compile-error correction).
**Impact on plan:** Both were necessary to complete real, honest measurement rather than assume an untested shape. No scope creep -- no production code (`src/main/`) was touched by either fix.

## Issues Encountered

None beyond the deviations above, which were resolved within this plan's own scope.

## User Setup Required

None - no external service configuration required.

## Measured Shapes

| Constant | Measured value | Consumed by |
|---|---|---|
| `APPLIED_TPT_TAG` | `162` (`APPLIEDtpt`) -- identical head tag to `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG` | 08-06 |
| `APPLIED_SIGNATURE_PARAM_TAGS` | `APPLIEDtpt -> IDENTtpt(Box)->TYPEREF->TERMREFpkg, IDENTtpt(String)->TYPEREF->TERMREF(Predef)->SHAREDtype` | 08-06 |
| `APPLIED_SIGNATURE_RETURN_TAGS` | `APPLIEDtpt -> IDENTtpt(Box)->SHAREDtype, IDENTtpt(Int)->SHAREDtype` | 08-06 |
| `APPLIED_NESTED_ARGUMENT_TAGS` | `APPLIEDtpt -> IDENTtpt(Box)->SHAREDtype, APPLIEDtpt(nested Box[Int], no IDENTtpt wrapper)-> ...` | 08-06 |
| `METHOD_TYPEPARAM_TAGS` | `TYPEPARAM -> TYPEBOUNDStpt -> TYPEREF(Nothing)->qualifier, TYPEREF(Any)->qualifier` -- NO PRIVATE/LOCAL/variance | 08-06 |
| `METHOD_TYPEPARAM_FLAGS_DIFFER_FROM_CLASS_LEVEL` | `true` -- matches `constructorLevelTypeParam`, not `classLevelTypeParam` | 08-06 |
| `METHOD_TYPEPARAM_POSITION` | `0` -- TYPEPARAM is the first DEFDEF child, before PARAM | 08-06 |
| `BOUNDED_METHOD_TYPEPARAM_TAGS` | Same shape; upper bound wrapped in `IDENTtpt(CharSequence)` when literally written | 08-06 |
| `EXTENSION_METHOD_TYPEPARAM_TAGS` | Same shape as a plain method's TYPEPARAM | 08-06 |
| `EXTENSION_WITH_TYPEPARAM_DEFDEF_TAGS` | `TYPEPARAM, PARAM` -- TYPEPARAM before the receiver, no EMPTYCLAUSE for the parens-free shape | 08-06 |
| `NESTED_CLASS_TYPEDEF_TAGS` | Outer's TEMPLATE direct children: `TYPEPARAM, TYPEPARAM, APPLY, DEFDEF(<init>), TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$), TYPEDEF(Other), VALDEF(Other), TYPEDEF(Other$)` | 08-07 |
| `NESTED_CLASS_TASTY_FILE_LAYOUT` | Exactly ONE `.tasty` (`Outer.tasty`) for Outer + both nested classes + both nested companions; separate `.class` files only | 08-07 |
| `NESTED_CLASS_REFERENCE_TAGS` | `Outer[_, _]#Inner[String]` pickles as `APPLIEDtpt -> SELECTtpt(Inner) -> APPLIEDtpt(Outer[_,_]) -> ..., IDENTtpt(String)` | 08-07 |
| `NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME` | `false` -- does NOT reuse `ownerModuleTypeRef`'s existing `THIS`/`OBJECTCLASS` chain | 08-07 |
| `NESTED_CHILD_ARGUMENT_TAGS` | `SHAREDtype` (back-reference, observed in this fixture) -- Kettle's by-name pickler cannot reuse this directly | 08-07 |

## Feasibility verdict for 08-07 (nested classes)

**GO-WITH-CAVEAT.**

- **Where the nested TYPEDEF lives:** Inside the outer class's own TEMPLATE, and inside the SAME `.tasty` file as the outer class (`NESTED_CLASS_TASTY_FILE_LAYOUT`). This means `Scala3SourceUnit`'s one-`.tasty`-per-unit shape is **unchanged**; `Scala3ClassDef` needs a new recursive field (e.g. `nestedClasses: List<Scala3ClassDef>`) whose members get pickled the same way `pickleClass()` already pickles a top-level class, just recursively invoked and concatenated into the outer TEMPLATE's own member list, immediately after the outer's own constructor. This part is a clean, low-risk GO.

- **Where the caveat is:** A cross-file reference to a class-nested (non-companion) type needs a `SELECTtpt` type-projection node (`Outer[_, _]#Inner[String]`), genuinely different from `Scala3TreePickler.ownerReference`/`ownerModuleTypeRef`'s existing `TYPEREF -> THIS -> TYPEREF <owner>$ -> TERMREFpkg` chain -- that existing shape needs a stable singleton `THIS` path, which an ordinary class (as opposed to an object) does not have. Kettle's pickler has never written a `SELECTtpt` type projection, and this plan measured only the SIGNATURE side of that reference, not the `@Child` argument's fresh (non-back-referenced) byte form, which real dotc happened to always reuse via `SHAREDtype` in this exact fixture.

- **What 08-07 should build instead of a brand-new type-projection writer:** Model Arrow-shaped nested case classes (`Either.Left`, `Either.Right`, `Ior.Left`/`Right`/`Both`) as members of the OUTER's **companion object**, not as literal class-body-nested `Scala3ClassDef`s. This is also the semantically correct translation of Kotlin's own nested-class model: a Kotlin nested class without the `inner` keyword (exactly Arrow's shape) is a static member, closest to a Scala companion-object member, not a genuine Scala inner class. Routing through `Scala3ObjectDef` (which would need a new `nestedClasses`-equivalent field of its own) lets EVERY reference -- the `@Child` argument, a cross-file signature reference, everything -- reuse the already-proven `ownerModuleTypeRef` shape (`TYPEREF <name> -> THIS -> TYPEREF <owner>$ -> TERMREFpkg`) with zero new pickler node kinds. This avoids the SELECTtpt type-projection gap entirely, at the cost of the outer class's own TEMPLATE only carrying a companion-side `nestedClasses` list rather than one on `Scala3ClassDef` directly -- a scope decision for 08-07's own planning, not this plan's to make, but one this measurement makes materially easier and lower-risk.

08-07's executor should read this verdict FIRST before writing its own plan.

## Next Phase Readiness

- 08-06 (applied generics + method-level type parameters) can proceed directly against `APPLIED_*`/`METHOD_TYPEPARAM_*`/`BOUNDED_METHOD_TYPEPARAM_TAGS`/`EXTENSION_*` constants -- both discriminators confirm existing pickler code (`appliedType()`, `constructorLevelTypeParam`) is already correct; only `KotlinToScala3Mapper`'s gates need lifting.
- 08-07 (nested classes) has an honest, evidence-based GO-WITH-CAVEAT verdict and a concrete recommended strategy (companion-object placement) rather than an unverified assumption.
- `ARROW-02` deliberately remains `[ ]` Pending in `REQUIREMENTS.md` -- this plan is measurement-only per its own scope; only 08-06/08-07 (and ultimately the phase's closing plan) may mark it complete.
- No blockers for 08-04/08-05, which do not depend on this plan's findings.

---
*Phase: 08-arrow-real-world-validation*
*Completed: 2026-08-27*
