---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 01
subsystem: testing
tags: [tasty, scala3, dotc, kotlin-ir, name-table, ast-decoder, ground-truth]

# Dependency graph
requires:
  - phase: 02-tasty-emitter-core
    provides: NameTableWriter, TastyFileWriter, TastyDump, ScalaOracle — the frozen Phase 2 primitives this plan extends and reads through, never modifies structurally
provides:
  - "AstDecoder: a grammar-driven TASTY ASTs section decoder (tags/decode/render) driven by TastyFormat's own boundary constants, reusable by any later plan that needs to assert on TASTY tree structure"
  - "NameTableWriter.objectClass(baseNameRef) and NameTableWriter.signedRef(originalRef, resultRef, paramRefs): ref-based name-table entries the general pickler needs (OBJECTCLASS tag 23, ref-based SIGNED tag 63) without disturbing Phase 2's string-based API or golden bytes"
  - "TastyDump.decodeNames OBJECTCLASS branch so any .tasty containing a module-class name can be parsed without throwing"
  - "Scala3ShapeGroundTruthTest: six Scala 3 TASTY shapes (trait, class-with-mixin, three variance cases, generic constructor, object, companion pair, top-level $package module) locked as permanent, two-matrix-leg regression tests — the spec plans 03-03/03-05 pickle against"
affects: [03-03, 03-05]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Grammar-driven TASTY decoding via TastyFormat's own boundary statics (firstNatTreeTag/firstASTTreeTag/firstNatASTTreeTag/firstLengthTreeTag) instead of hardcoded byte ranges, so a future TASTY minor-version tag move cannot silently mis-decode"
    - "Ref-based NameTableWriter overloads (objectClass/signedRef) live alongside Phase 2's string-based ones with deliberately separate Key variants — additive extension, not modification, of a frozen writer"

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NameTableWriterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt

key-decisions:
  - "NameTableWriter.objectClass/signedRef are additive-only: Phase 2's utf8/qualified/signed/toByteArray/intern and the UTF8/QUALIFIED/SIGNED constants are untouched; ClassPickler.kt has a zero-line diff, proving Phase 2's golden bytes are undisturbed"
  - "AstDecoder is a TEST-only instrument (kettle-tasty-emitter/src/test), never a production dependency — the emitter never reads TASTY back at runtime"
  - "The six measured shapes are proven byte-identical (apart from embedded source-file path strings) between scalac 3.3.8 and 3.8.4, confirming the general pickler in 03-03/03-05 has one target shape, not two"

patterns-established:
  - "Structural TASTY assertions go through AstDecoder.tags()/decode()/render() rather than raw byte comparison, giving later pickler plans (03-03, 03-05) a readable diff surface instead of opaque bytes"

requirements-completed: []  # TYPE-02/03/04/05 are contributed to (target shapes pinned) but not closed — no Kotlin read, no TASTY emitted by this plan; per the plan's own objective these stay unchecked until 03-03/03-05 land.

duration: 20min
completed: 2026-08-04
---

# Phase 3 Plan 01: Ground-Truth Shapes and Name-Table Extensions Summary

**Six Scala 3 TASTY shapes (trait, multi-parent class, variance, generic constructor, object, companion pair, top-level
`$package`) locked as permanent two-leg regression tests via a new grammar-driven `AstDecoder`, plus
`NameTableWriter.objectClass`/`signedRef` additions Phase 2's API couldn't express.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-08-04T15:50:00Z (approx, session resume)
- **Completed:** 2026-08-04T16:07:00Z
- **Tasks:** 2
- **Files modified:** 4 (1 created new test-support file, 1 created new test file, 2 modified, 1 modified test)

## Accomplishments

- `AstDecoder` decodes any TASTY `ASTs` section purely from `TastyFormat`'s own grammar-boundary statics — no hardcoded
  tag ranges anywhere in the decoder
- `NameTableWriter` can now intern `OBJECTCLASS` (tag 23) and ref-based `SIGNED` (tag 63) names, unblocking the
  module/companion encoding the general pickler needs, with Phase 2's golden bytes and `ClassPickler` completely
  untouched (verified via `git diff --stat` showing zero lines changed)
- Six Scala 3 shapes — trait, class+mixin, `+`/`-`/invariant generics, generic-constructor `TYPEBOUNDStpt`
  re-declaration, standalone object, class+companion pair, and top-level `def`/`val` `$package` module — are now
  permanent, named, two-matrix-leg regression tests instead of prose in a planning doc
- 03-RESEARCH.md's "top-level defs never produce a facade in TASTY" claim is explicitly refuted by an executable, named
  test (`top-level defs live in a dollar-package MODULE, refuting the no-facade research claim`)

## Task Commits

1. **Task 1: Grammar-driven ASTs decoder plus the two new name-table entry kinds** - `cf80f93` (feat)
2. **Task 2: Lock the six measured Scala 3 shapes as two-leg regression tests** - `37dd882` (test)

**Plan metadata:** (this commit) `docs(03-01): complete ground-truth shapes and name-table extensions plan`

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/AstDecoder.kt` - new grammar-driven ASTs decoder
  (`AstNode`, `AstDecoder.tags/decode/render`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt` - new: six locked Scala 3
  TASTY shapes, 8 tests, both matrix legs
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt` - additive:
  `objectClass(baseNameRef)`, `signedRef(originalRef, resultRef, paramRefs)`, `Key.ObjectClass`/`Key.SignedRef`,
  `OBJECTCLASS` constant
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NameTableWriterTest.kt` - additive: 3 new tests for
  `objectClass`/`signedRef`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` - additive: `OBJECTCLASS` decode branch
  (`names[nat] + "$"`) so module-class names no longer throw

## Decisions Made

- Kept `objectClass`/`signedRef` on genuinely separate `Key` variants from `signed`/`qualified`, per the plan's explicit
  note, so `signed`+`signedRef` for the same logical name intentionally produce two name-table entries — acceptable
  because the general pickler (03-03/03-05) will use `signedRef` exclusively and Phase 2's `ClassPickler` keeps using
  `signed`
- Rendered the object/companion/`$package` shapes via a temporary, uncommitted scratch test to capture
  `AstDecoder.render` output for this summary (see Ground Truth Renderings below), then deleted the scratch file — it
  added no value beyond this document and wasn't part of the plan's `files_modified`

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed a nat-encoding assumption in the plan's own `objectClass` byte-golden test**

- **Found during:** Task 1
- **Issue:** The plan's test asserted `assertEquals(1, bytes[bytes.size - 2].toInt() and 0xFF)` for the OBJECTCLASS
  entry's payload-length byte, assuming a literal length value. TASTY nat encoding always sets the continuation bit on
  the terminal byte (`0x80 | value`, per 02-04's own recorded finding), so a payload length of 1 encodes as `0x81`
  (129), not `1`. First run failed with `expected: <1> but was: <129>`.
- **Fix:** Changed the assertion to `assertEquals(0x80 or 1, ...)`, matching the same nat-encoding convention already
  used one line below for the payload byte itself.
- **Files modified:** `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NameTableWriterTest.kt`
- **Verification:** Both matrix legs green after the fix.
- **Committed in:** `cf80f93` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 bug fix in test code, caught on first run)
**Impact on plan:** Purely a test-assertion correction consistent with the project's own documented nat-encoding
behavior; no production code or shape semantics changed.

## Issues Encountered

- The plan's own acceptance-criteria check `grep -c 'Tops.package' ... at least 3` uses a single-character regex
  wildcard, but the source uses the two-character Kotlin escape `\$` (e.g. `Tops\$package`), so the literal pattern
  needs two wildcard characters (`grep -c 'Tops..package'`) to match — that variant returns 4, satisfying the acceptance
  criteria's intent. No code change needed; documenting so this grep spec isn't re-run verbatim and reported as a false
  failure later.

## Ground Truth Renderings (per Task 2's action instructions)

Captured via a temporary scratch test (`AstDecoder.render`), then removed — not part of the committed deliverables.
Structurally identical between scalac 3.3.8 and 3.8.4 (differing only in the embedded source-file temp-path string
inside the `SourceFile` annotation). Note per `AstDecoder`'s own documented caveat: `SHAREDtype`/`SHAREDterm` nodes'
`name` field is a coincidental resolution of a byte address against the name table, not a real name reference — ignore
those names below.

**Shape 4 — `object Solo`:**

```
PACKAGE(128) len=99
  TERMREFpkg(64) name="kettle.ref"
  VALDEF(129) len=18 name="Solo"
    IDENTtpt(111) name="Solo$"
      TYPEREFsymbol(116) name="scala.runtime.ModuleSerializationProxy"
        TERMREFpkg(64) name="kettle.ref"
    APPLY(136) len=8
      SELECTin(176) len=6 name="<init>[Signed():kettle.ref.Solo$]"
        NEW(95)
          SHAREDterm(60)
        SHAREDtype(61)
    OBJECT(19)
  TYPEDEF(131) len=75 name="Solo$"
    TEMPLATE(156) len=53
      APPLY(136) len=10
        SELECTin(176) len=8 name="<init>[Signed():java.lang.Object]"
          NEW(95)
            TYPEREF(117) name="Object" -> TERMREFpkg(64) name="java.lang"
          SHAREDtype(61)
      SELFDEF(118) name="_"
        SINGLETONtpt(101) -> TERMREFsymbol(114) name="Solo" -> SHAREDtype(61)
      DEFDEF(130) len=7 name="<init>" EMPTYCLAUSE(45) TYPEREF(117) name="Unit"->TERMREFpkg(64) name="scala" STABLE(32)
      DEFDEF(130) len=23 name="writeReplace" ... (ModuleSerializationProxy ctor call) PRIVATE(6) SYNTHETIC(23)
    OBJECT(19)
    ANNOTATION(173) len=16 (@SourceFile)
```

**Shape 5 — `class Pair; object Pair`:**

```
PACKAGE(128) len=137
  TERMREFpkg(64) name="kettle.ref"
  TYPEDEF(131) len=42 name="Pair"
    TEMPLATE(156) len=21
      APPLY(136) ... SELECTin "<init>[Signed():java.lang.Object]" -> NEW -> TYPEREF "Object"->TERMREFpkg "java.lang"
      DEFDEF(130) len=7 name="<init>" EMPTYCLAUSE TYPEREF "Unit"->TERMREFpkg "scala" STABLE
    ANNOTATION(173) len=16 (@SourceFile)
  VALDEF(129) len=18 name="Pair"
    IDENTtpt(111) name="Pair$" -> TYPEREFsymbol(116) -> TERMREFpkg(64) name="kettle.ref"
    APPLY(136) len=8 SELECTin "<init>[Signed():kettle.ref.Pair$]" -> NEW -> SHAREDterm
    OBJECT(19)
  TYPEDEF(131) len=69 name="Pair$"
    TEMPLATE(156) len=49
      APPLY(136) len=8 SELECTin "<init>[Signed():java.lang.Object]" -> NEW -> SHAREDtype
      SELFDEF(118) name="_" -> SINGLETONtpt(101) -> TERMREFsymbol(114)
      DEFDEF(130) len=5 name="<init>" EMPTYCLAUSE SHAREDtype "kettle.ref.Pair$" STABLE(32)
      DEFDEF(130) len=23 name="writeReplace" ... PRIVATE(6) SYNTHETIC(23)
    OBJECT(19)
    ANNOTATION(173) len=14 (@SourceFile)
```

Order confirmed: `TYPEDEF "Pair"`, then `VALDEF "Pair"`, then `TYPEDEF "Pair$"` — no explicit companion-link node
anywhere.

**Shape 6 — top-level `def topFun`/`val topVal` (`Tops.scala`):**

```
PACKAGE(128) len=127
  TERMREFpkg(64) name="kettle.ref"
  VALDEF(129) len=19 name="Tops$package"
    IDENTtpt(111) name="Tops$package$" -> TYPEREFsymbol(116) name="Class" -> TERMREFpkg(64) name="kettle.ref"
    APPLY(136) len=8 SELECTin "<init>[Signed():kettle.ref.Tops$package$]" -> NEW -> SHAREDterm
    OBJECT(19) SYNTHETIC(23)
  TYPEDEF(131) len=102 name="Tops$package$"
    TEMPLATE(156) len=79
      APPLY(136) len=10 SELECTin "<init>[Signed():java.lang.Object]" -> NEW -> TYPEREF "Object"->TERMREFpkg "java.lang"
      SELFDEF(118) name="_" -> SINGLETONtpt(101) -> TERMREFsymbol(114) name="Tops$package"
      DEFDEF(130) len=6 name="<init>" EMPTYCLAUSE TYPEREF "Unit"->TERMREFpkg "scala"
      DEFDEF(130) len=23 name="writeReplace" ... PRIVATE(6) SYNTHETIC(23)
      DEFDEF(130) len=16 name="topFun"
        PARAM(134) len=7 name="x" -> IDENTtpt(111) name="Int" -> TYPEREF(117) name="Int"->TERMREFpkg(64) name="scala"
        IDENTtpt(111) name="Int" -> SHAREDtype(61)
        TERMREFdirect(62)
      VALDEF(129) len=7 name="topVal"
        IDENTtpt(111) name="Int" -> SHAREDtype(61)
        INTconst(70)
    OBJECT(19) SYNTHETIC(23)
    ANNOTATION(173) len=16 (@SourceFile)
```

No top-level `DEFDEF`/`VALDEF` sits directly under `PACKAGE` — `topFun`/`topVal` are members of the
`TYPEDEF "Tops$package$"`'s `TEMPLATE`, confirming 03-RESEARCH.md's "no facade" claim is wrong: the `$package` module
**is** materialized in TASTY.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `AstDecoder` and the six locked shapes give plans 03-03/03-05 a structural spec to pickle against instead of prose or
  opaque byte diffs — no further ground-truth measurement is needed for the general pickler's core
  class/generic/object/companion/top-level shapes
- `NameTableWriter.objectClass`/`signedRef` are ready for the general pickler's module/companion encoding
- No blockers. Wave 1 (03-01, 03-02) does not block Wave 2 (03-03, 03-04) on anything beyond both wave-1 plans landing.

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-04*

## Self-Check: PASSED

All created files and commit hashes verified present on disk / in git history.
