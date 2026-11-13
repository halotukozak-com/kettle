---
phase: 04-data-classes-enums
plan: 01
subsystem: kettle-tasty-emitter
tags: [scala3, tasty, ground-truth, case-classes, enums, ast-decoder]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping
    provides: "Scala3ShapeGroundTruthTest (03-01) and the AstDecoder/TastyDump/ScalaOracle test instruments this plan reuses verbatim"
provides:
  - "CaseClassGroundTruthTest — measured, re-verified-on-every-run TYPEDEF/TEMPLATE/case-accessor/synthetic-member/companion shape for Scala 3 case classes, on both matrix legs"
  - "EnumGroundTruthTest — measured, re-verified-on-every-run enum-root/companion/@Child-annotation/Mirror.Sum shape for Scala 3 enums (simple and parameterised), on both matrix legs"
  - "AstDecoder.NAME_FIRST extended with BIND/TERMREFin/TYPEREFin/REFINEDtype; LITERAL_CONST_TAGS added — a general decoder bugfix, not scoped to case classes"
  - "TastyDump.decodeNames resolveRef fallback for SIGNED-name refs that are non-index sentinels"
affects: [04-03, 04-04, 04-05, 04-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "AstDecoder's NAME_FIRST/LITERAL_CONST_TAGS sets must be derived from TastyFormat.scala's own grammar comment (every `Length NameRef ...` production, every signed-vs-unsigned category-2 tag), not from which tags happen to appear in the fixtures already measured — the case-class fixture surfaced BIND and INTconst gaps invisible to every trait/class/generic/object shape measured before this plan"
    - "When a TASTY node is a SHAREDtype/SHAREDterm back-reference, AstDecoder cannot resolve what it points at (no address bookkeeping) — ground-truth tests must assert the back-reference tag itself plus a structural/negative check, not a resolved name, and must accept either a fresh node or a back-reference when a real cross-version difference exists at that exact position (values' Array tycon: fresh TYPEREF on 3.8.4, SHAREDtype on 3.3.8 LTS)"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassGroundTruthTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumGroundTruthTest.kt
  modified:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt

key-decisions:
  - "04-RESEARCH.md's case-accessor-as-VALDEF assumption was wrong: real scalac 3.8.4/3.3.8 pickles a case class's x/y fields as PARAM nodes written directly as TEMPLATE children (siblings of the primary constructor DEFDEF), carrying exactly one extra flag, CASEaccessor — not a 4-flag VALDEF. CASE_ACCESSOR_FLAG_TAGS corrected to [CASEaccessor] only."
  - "04-RESEARCH.md's arity-0 case class claim was wrong: Empty()'s unapply still takes one (scrutinee) PARAM and returns the true.type singleton (SINGLETONtpt/TRUEconst), not a parameterless Boolean-returning method."
  - "Product/Serializable case-class parents are SELECTtpt (fully-qualified path selection), not IDENTtpt; the primary constructor's own PARAM types are IDENTtpt (name-only), not TYPEREF; unapply's result type is a SHAREDtype back-reference, not a fresh TYPEREF — three more corrections to originally-assumed shapes, all now frozen as measured fact."
  - "The synthetic member inventory includes two extra zero-arg `<tag11>` DEFDEFs (dotc-internal @uncheckedVariance cast support for _1/_2, numbered by an internal counter) — excluded from the frozen inventory by name pattern as a compiler-internal artifact, not part of the semantic Product/Mirror surface 04-04 needs to reproduce."
  - "Enum `values`' own declared result type uses APPLIEDtpt (162), distinct from the private $values field's APPLIEDtype (161) — recorded as ENUM_VALUES_APPLIED_TAG. Whether the Array tycon inside it is a fresh TYPEREF or a SHAREDtype back-reference differs between 3.8.4 and 3.3.8 (dotc's own interning-order choice for that one node) — a genuine cross-version finding, not something Kettle's pickler needs to replicate, so the test accepts either."

patterns-established:
  - "Ground-truth tests print AstDecoder.render(...) as every JUnit failure message so a real-compiler shape drift is diagnosable from the CI log alone, without re-running locally"
  - "Compiler-internal, counter-numbered synthetic names (`<tagN>`) are excluded from measured member inventories by regex pattern, not by literal name, since the exact number is not guaranteed stable"

requirements-completed: []  # DATA-01/DATA-02 deliberately NOT closed — this plan measures shapes only, emits/maps nothing

# Metrics
duration: ~70min
completed: 2026-08-17
---

# Phase 4 Plan 01: Case Class and Enum TASTY Ground Truth Summary

**CaseClassGroundTruthTest (8 tests) and EnumGroundTruthTest (7 tests) measure the exact TASTY node/flag sequences real
scalac 3.8.4/3.3.8 emit for Scala 3 case classes and enums, correcting six 04-RESEARCH.md assumptions (case-accessor
shape, arity-0 unapply, parent-reference tags, constructor-param type tags, unapply result type, synthetic member
inventory) against real compiler output, plus two general AstDecoder bugs the fixtures newly exposed.**

## Performance

- **Duration:** ~70 min across a resumed session (5 prior attempts were interrupted before any commit — session usage
  limit, agent hang, and three machine-sleep interruptions; this session started from a stale WIP
  `CaseClassGroundTruthTest.kt` with 8 known-failing tests and no `EnumGroundTruthTest.kt`)
- **Completed:** 2026-08-17
- **Tasks:** 2/2 complete
- **Files modified:** 4 (2 new ground-truth test files, 2 shared test-instrument fixes)

## Accomplishments

- `CaseClassGroundTruthTest` passes all 8 tests, byte-identical, on both `-PscalaTestVersion=3.8.4` (default) and
  `-PscalaTestVersion=3.3.8` (LTS floor)
- `EnumGroundTruthTest` passes all 7 tests on both matrix legs, with one documented, deliberately-loose cross-version
  finding (see below)
- Fixed two real bugs in `AstDecoder` (a shared test instrument used by 03-01 and every later ground-truth test) that
  made it crash on any real case class's TASTY: a missing `BIND` entry in `NAME_FIRST`, and unsigned-vs-signed nat
  decoding for literal-constant tags (`INTconst` et al.)
- Fixed `TastyDump.decodeNames` to fall back to a `<refN>` placeholder instead of throwing when a `SIGNED` name's
  param-signature slot holds a non-index sentinel (surfaced by `$asInstanceOf$`'s erased type parameter)
- `CASE_ACCESSOR_FLAG_TAGS`, `SERIALIZABLE_PARENT_DOTTED_NAME`, `ENUM_ROOT_FLAG_TAGS`, `ENUM_CASE_VALDEF_FLAG_TAGS`,
  `ENUM_VALUES_APPLIED_TAG` are all frozen literal constants, each asserted against a live measurement

## Task Commits

Each task was committed atomically (plus one prerequisite fix commit Task 1 required before its tests could even
decode):

1. **Fix: AstDecoder crashes decoding real case-class TASTY** - `21a27ee` (fix)
2. **Task 1: Measure the Scala 3 case-class TASTY shape** - `04be385` (test)
3. **Task 2: Measure the Scala 3 enum TASTY shape** - `1a904dd` (test)

**Plan metadata:** (this commit)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CaseClassGroundTruthTest.kt` - 8 tests measuring
  `case class Point(x: Int, y: Int)` and `case class Empty()` against real scalac
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumGroundTruthTest.kt` - 7 tests measuring
  `enum Color: case Red, Green, Blue` and
  `enum Level(val rank: Int): case Low extends Level(1); case High extends Level(2)` against real scalac
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt` - `NAME_FIRST` extended with `BIND`/
  `TERMREFin`/`TYPEREFin`/`REFINEDtype`; `LITERAL_CONST_TAGS` added for signed 2's-complement literal operands
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` - `decodeNames` no longer throws on a
  `SIGNED` name's non-index sentinel operand

## Decisions Made

See `key-decisions` in frontmatter — six corrections to originally-assumed TASTY shapes, all now backed by a live,
re-measured-on-every-run assertion instead of recollection or `04-RESEARCH.md`.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] AstDecoder.NAME_FIRST missing BIND (and TERMREFin/TYPEREFin/REFINEDtype)**

- **Found during:** Task 1, first real-compile run of `CaseClassGroundTruthTest`
- **Issue:** `AstDecoder` (a shared, `03-01`-authored test instrument) misdecoded any case class's synthesized `equals`
  body, which contains a `BIND` node — a length-framed tag whose content starts with a `NameRef`, per
  `TastyFormat.scala`'s own grammar comment, but `NAME_FIRST` only listed `TYPEDEF`/`VALDEF`/`DEFDEF`/`TYPEPARAM`/
  `PARAM`/`SELECTin`. Decoding the name-ref byte as a child node's tag byte instead desynchronized every subsequent
  length-framed boundary, overrunning the `ASTs` section (`ArrayIndexOutOfBoundsException`).
- **Fix:** Added `BIND`, `TERMREFin`, `TYPEREFin`, `REFINEDtype` to `NAME_FIRST` (all four are `Length NameRef ...`
  productions per the grammar; only `BIND` was actually exercised by this plan's fixtures, the other three added
  preemptively since the same class of bug would otherwise recur silently on the next fixture that happens to hit them)
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt`
- **Verification:** `CaseClassGroundTruthTest`/`EnumGroundTruthTest` both decode without exception on real compiled
  TASTY; `Scala3ShapeGroundTruthTest` (03-01, unrelated to case classes/enums) still passes unchanged
- **Committed in:** `21a27ee`

**2. [Rule 1 - Bug] AstDecoder read INTconst (and siblings) as an unsigned nat**

- **Found during:** Task 1, same run
- **Issue:** Category-2 (`tag Nat`) literal-constant tags (`BYTEconst`/`SHORTconst`/`CHARconst`/`INTconst`/`LONGconst`/
  `FLOATconst`/`DOUBLEconst`) carry a signed 2's-complement operand per `TastyFormat.scala`, but the decoder read every
  category-2 tag via the plain unsigned `TastyReader.readNat()`, which throws
  `UnpickleException("Expected a 31-bit nat")` on any value whose magnitude needs the sign bit — which a case class's
  synthesized `hashCode` reliably does (its MurmurHash seed is negative).
- **Fix:** Added `LITERAL_CONST_TAGS`; those tags are now read via `TastyReader.readLongInt()`
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt`
- **Verification:** Same as above
- **Committed in:** `21a27ee`

**3. [Rule 1 - Bug] TastyDump.decodeNames threw on a SIGNED name's non-index operand**

- **Found during:** Task 1, decoding the name table for `Point.tasty`
- **Issue:** `decodeNames`'s `SIGNED` case indexed the `names` list directly by every nat it read as a param-signature
  slot; dotc's `Signature.ParamSig` encoding for erased/polymorphic synthetic methods (e.g. `$asInstanceOf$`'s type
  parameter) packs a non-index sentinel into that same slot, causing an unguarded `ArrayIndexOutOfBoundsException`.
- **Fix:** Added a `resolveRef` fallback that renders `<refN>` instead of indexing directly when the ref is out of
  bounds, keeping the decoder read-only/never-throwing without needing to reverse-engineer the sentinel encoding (no
  ground-truth assertion in this repo depends on that specific name resolving correctly)
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt`
- **Verification:** `CaseClassGroundTruthTest` decodes `Point.tasty`'s full name table without exception
- **Committed in:** `04be385` (bundled with Task 1's test commit; the fix and the test that needed it landed together)

---

**Total deviations:** 3 auto-fixed (all Rule 1 - bugs in shared test infrastructure, not plan scope creep)
**Impact on plan:** All three were strictly blocking — none of Task 1's 8 tests could even reach their own assertions
without them. No architectural changes; all fixes are internal to test-only decode instruments the emitter itself never
uses.

## Issues Encountered

`04-RESEARCH.md` was wrong on two specific, previously-unverified claims (case-accessor-as-VALDEF, arity-0
unapply-is-parameterless-and-returns-Boolean) and silent on four more shape details it never measured (parent-reference
tag, constructor-param type tag, unapply result-type tag, the exact synthetic member set). Per this plan's own
`<ground_truth_warnings>`, every test assertion was corrected to match the real, live-measured scalac output rather than
the research document or original guesses — see `key-decisions`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `CASE_ACCESSOR_FLAG_TAGS`, `SERIALIZABLE_PARENT_DOTTED_NAME`, `ENUM_ROOT_FLAG_TAGS`, `ENUM_CASE_VALDEF_FLAG_TAGS`,
  `ENUM_VALUES_APPLIED_TAG` are ready for 04-04 (case-class pickling) and 04-06 (enum pickling) to pickle against
  directly
- The `@Child` annotation node sequence and the `Mirror.Sum` nested-type-reference node sequence are recorded verbatim
  in `EnumGroundTruthTest`'s class KDoc (see below) — the only written reference for either shape in this repo
- DATA-01/DATA-02 remain deliberately unmarked `[ ]` Pending in `.planning/REQUIREMENTS.md` per this plan's own
  objective — this plan measures shapes only, emits/maps nothing
- 04-03..04-08 (wave 2+) can now proceed with real, re-verified-on-every-run TASTY shapes instead of assumptions

### Measured node sequences (reproduced verbatim, per this plan's `<output>` directive)

**Case-class TYPEDEF+TEMPLATE header** (`case class Point(x: Int, y: Int)`, scalac 3.8.4):

```
TYPEDEF(131) len=679 name="Point"
  TEMPLATE(156) len=654
    PARAM(134) len=6 name="x"          // case-accessor field, NOT a VALDEF
      TYPEREF(117) name="Int"
        TERMREFpkg(64) name="scala"
      CASEaccessor(27)
    PARAM(134) len=4 name="y"
      SHAREDtype(61)                    // back-reference to the same Int TYPEREF
      CASEaccessor(27)
    APPLY(136) len=10                   // Object.<init>() parent call
      SELECTin(176) len=8 name="<init>[Signed():java.lang.Object]"
        NEW(95)
          TYPEREF(117) name="Object"
            TERMREFpkg(64) name="java.lang"
        SHAREDtype(61)
    SELECTtpt(113) name="Product"       // full-path parent, NOT IDENTtpt
      SELECT(112) name="scala"
        TERMREFpkg(64) name="_root_"
    SELECTtpt(113) name="Serializable"
      SELECT(112) name="scala"
        SHAREDtype(61)
    DEFDEF(130) len=20 name="<init>"    // primary constructor
      PARAM(134) len=5 name="x"
        IDENTtpt(111) name="Int"        // name-only type, NOT TYPEREF
          SHAREDtype(61)
      PARAM(134) len=5 name="y"
        IDENTtpt(111) name="Int"
          SHAREDtype(61)
      TYPEREF(117) name="Unit"
        TERMREFpkg(64) name="scala"
      STABLE(32)
    ... hashCode, equals, toString, canEqual, productArity, productPrefix,
        productElement, productElementName, copy, _1, _2 (plus two
        compiler-internal <tag11> DEFDEFs, excluded from the frozen inventory)
  CASE(12)
  ANNOTATION(173) len=18                // @SourceFile
```

**Case-accessor "field" — a PARAM, not a VALDEF** (isolated):

```
PARAM(134) len=6 name="x"
  TYPEREF(117) name="Int"
    TERMREFpkg(64) name="scala"
  CASEaccessor(27)
```

**`@Child` annotation** (on the enum root `TYPEDEF`, one per case — first occurrence is a fresh subtree; later cases
reuse it via `SHAREDtype` back-reference):

```
ANNOTATION(173) len=25
  TYPEREF(117) name="Child"
    <back-reference to scala.annotation.internal>
  APPLY(136) len=19
    TYPEAPPLY(137) len=17
      SELECTin(176) len=6 name="<init>[Signed(<ref127>):scala.annotation.internal.Child]"
        NEW(95)
          <back-reference to the Child tycon type>
        <back-reference>
      TERMREFsymbol(114)
        THIS(90)
          TYPEREFsymbol(116)
            <back-reference to the Red case symbol>
```

**`Mirror.Sum` parent** (on the enum companion module class `TEMPLATE`):

```
TYPEREF(117) name="Sum"
  THIS(90)
    TYPEREF(117) name="Mirror$"
      TERMREFpkg(64) name="scala.deriving"
```

**Enum companion `values` result type**:

```
DEFDEF(130) len=24 name="values"
  APPLIEDtpt(162) len=7                 // NOT APPLIEDtype (161) — that's $values's own field type
    TYPEREF(117) name="Array"
      SHAREDtype(61)
    SHAREDterm(60)                      // back-reference to the Color type argument
  APPLY(136) len=11
    SELECTin(176) len=9 name="clone[Signed():java.lang.Object]"
      TERMREFsymbol(114)
        SHAREDtype(61)
      SHAREDtype(61)
  SYNTHETIC(23)
```

Cross-version finding: on 3.3.8 (LTS floor) the `Array` tycon inside `APPLIEDtpt` is itself a `SHAREDtype`
back-reference rather than a fresh `TYPEREF` (dotc's own interning-order choice differs between compiler versions for
this one node) — `EnumGroundTruthTest` accepts either, since this is not a shape Kettle's pickler needs to replicate.

---
*Phase: 04-data-classes-enums*
*Completed: 2026-08-17*

## Self-Check: PASSED

All created/modified files confirmed present on disk; all cited commit hashes (`04be385`, `21a27ee`,
`1a904dd`, `f0a1271`, `6f57c1f`) confirmed present in git history.
