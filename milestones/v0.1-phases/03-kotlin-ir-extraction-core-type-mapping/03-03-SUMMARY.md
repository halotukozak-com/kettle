---
phase: 03-kotlin-ir-extraction-core-type-mapping
plan: 03
subsystem: emitter
tags: [tasty, scala3, dotc, pickler, variance, inheritance, kotlin-ir]

# Dependency graph
requires:
  - phase: 03-kotlin-ir-extraction-core-type-mapping (03-01)
    provides: AstDecoder (structural TASTY assertions), NameTableWriter.objectClass/signedRef, six locked ground-truth shapes
  - phase: 03-kotlin-ir-extraction-core-type-mapping (03-02)
    provides: Scala3SourceUnit/Scala3ClassDef/Scala3TypeParam/Scala3TypeRef/Scala3DefDef/Scala3ValDef — the pure target-shaped tree model this pickler consumes
provides:
  - "Scala3TreePickler: general PACKAGE/TYPEDEF/TEMPLATE/TYPEPARAM/DEFDEF/VALDEF pickling for classes and traits, with class+mixin inheritance, declaration-site variance, and members typed by an enclosing type parameter — all with zero address bookkeeping"
  - "EmittedDependency: test-only helper assembling a pickled Scala3SourceUnit into an on-disk .tasty + TASTY-attributed companion .class classpath entry, reusable by 03-05/03-07"
  - "Scala3TreePicklerTest: golden 86-byte Box shape plus structural assertions (trait/mixin parent order, variance triple, parameter-clause states, type-parameter-typed members, two rejection cases)"
  - "ClassShapeAcceptanceTest: real-scalac evidence for TYPE-02 (inheritance hierarchy, supertype direction enforced) and TYPE-03 (COVARIANT/CONTRAVARIANT/INVARIANT widen/narrow matrix), both matrix legs"
affects: [03-05, 03-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Address-free pickling: every dotc back-reference (SHAREDtype/SHAREDterm/TYPEREFdirect/TYPEREFsymbol) is replaced by writing the referenced node out again by name — the pickler is a pure function of Scala3SourceUnit with no reserveAddr/fillAddr anywhere"
    - "Intern-order-as-contract: a declaration's own name must be interned before anything nested inside it (bounds, parent types) — violating this silently shifts every later name-table index without any compile or type error to catch it"
    - "EmittedDependency compiles its companion-class Java stub into a sibling temp directory, never a subdirectory of the classpath root, so the stub's own package tree cannot shadow the real TASTY-attributed .class"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassShapeAcceptanceTest.kt
  modified: []

key-decisions:
  - "Fixed an intern-order bug in the plan's own <action> code: classLevelTypeParam/constructorLevelTypeParam originally computed the TYPEBOUNDS(tpt) val before the name-ref val, interning Nothing/scala/Any ahead of the type parameter's own name and shifting every later name-table index off the golden 19-entry sequence. Captured the name ref into its own val evaluated first, matching 03-03-PLAN.md's documented intern order exactly."
  - "EmittedDependency compiles its JavaClassStub into Files.createTempDirectory(...), not outDir/__stub as the plan's draft code showed, per the plan's own explicit fallback instruction — proactive, not reactive: a stub package tree living inside outDir could in principle shadow the real companion .class on the same classpath entry"
  - "TYPE-02 and TYPE-03 are deliberately NOT marked complete in REQUIREMENTS.md, despite this plan's frontmatter requirements field listing both. The plan's own <objective> states this plan 'contributes to' but does not 'close' either requirement — REQUIREMENTS.md's own wording ('Generated TASTY represents...') needs the Kotlin IR extraction path landing in 03-07. Left [ ] Pending, consistent with 03-01/03-02's precedent and the project's own documented multi-plan requirements-bookkeeping caution."

patterns-established:
  - "A pickler for a target-shaped tree model (Scala3ClassDef) built bottom-up exactly like Phase 2's ClassPickler idiom (buffer/lengthFramed/concat), but generalized to arbitrary declaration counts and nesting instead of one hardcoded shape"
  - "Real-compiler variance proof via a compile/reject matrix (6 cells: 3 variances x widen/narrow), never by asserting a byte tag is merely present — the only assertion that proves a flag was both written AND correctly interpreted"

requirements-completed: []  # TYPE-02/TYPE-03 contributed to (real-compiler round trip over hand-built trees) but deliberately not closed — see Decisions Made. No Kotlin IR is read by this plan.

# Metrics
duration: 30min
completed: 2026-08-04
---

# Phase 3 Plan 03: General Class/Trait Tree Pickler and Real-Compiler Acceptance Summary

**`Scala3TreePickler` — a general PACKAGE/TYPEDEF/TEMPLATE pickler for classes, traits, class+mixin inheritance,
declaration-site variance, and type-parameter-typed members — proven byte-exact against a measured golden shape and, via
`EmittedDependency` + `ClassShapeAcceptanceTest`, proven to compile and be correctly enforced by a real Scala 3 compiler
on both matrix legs.**

## Performance

- **Duration:** ~30 min
- **Started:** 2026-08-04T16:11:00Z (approx)
- **Completed:** 2026-08-04T16:41:00Z
- **Tasks:** 2 completed
- **Files modified:** 4 (2 created main/support, 2 created test)

## Accomplishments

- `Scala3TreePickler` pickles a `Scala3ClassDef` (with type parameters, class+mixin parents, and members) into the exact
  byte sequence real scalac 3.3.8/3.8.4 produce for the equivalent Scala 3 source — verified against the plan's measured
  86-byte golden `Box[+A]` shape, byte for byte, on both matrix legs
- Zero address bookkeeping anywhere in the pickler: every place dotc would emit `SHAREDtype`/`SHAREDterm`/
  `TYPEREFdirect`/`TYPEREFsymbol`, this pickler writes the referenced type out again by name, keeping it a pure function
  of its `Scala3SourceUnit` input
- `EmittedDependency` + `ClassShapeAcceptanceTest` give TYPE-02 and TYPE-03 real-compiler evidence: a trait/class
  inheritance hierarchy round-trips and its supertype direction is enforced (not merely present), and the full `+A`/
  `-A`/`A` widen/narrow compile-or-reject matrix (6 cells) passes on both matrix legs with no test-heap adjustment
  needed
- Phase 2's `ClassPickler` has a zero-line diff (`git diff --stat` empty) — the new general pickler is a sibling, not a
  modification

## Task Commits

Each task followed strict TDD (RED test confirmed failing to compile, then GREEN implementation):

1. **Task 1: Pickle Scala3ClassDef into an ASTs section**
    - `53b3f6e` (test) - `Scala3TreePicklerTest`, confirmed failing to compile with `Scala3TreePickler` absent
    - `e5d2c56` (feat) - `Scala3TreePickler.kt`, all 11 tests green on both matrix legs
2. **Task 2: Prove TYPE-02 and TYPE-03 through a real Scala 3 compiler on both legs**
    - `125f102` (test) - `ClassShapeAcceptanceTest`, confirmed failing to compile with `EmittedDependency` absent
    - `13d1530` (feat) - `EmittedDependency.kt`, all 5 tests green on both matrix legs

**Plan metadata:** (this commit) `docs(03-03): complete general class/trait tree pickler plan`

_No refactor commit was needed for either task — GREEN passed on the first implementation attempt once the intern-order
bug (below) was fixed before the first commit._

## Files Created/Modified

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - general tree pickler:
  `pickle(unit)` plus private per-node encoders (`pickleClass`, `pickleParents`, `constructorApply`,
  `primaryConstructor`, `defDef`, `valDef`, `classLevelTypeParam`, `constructorLevelTypeParam`, `tpt`/`identTpt`/
  `typeRef`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt` - golden 86-byte `Box[+A]` bytes
  plus 10 structural tests (trait/mixin shapes, variance triple, three parameter-clause states, type-parameter member
  reference, both rejection cases)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt` - test-only helper:
  `Scala3SourceUnit` -> on-disk `.tasty` + TASTY-attributed companion `.class`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassShapeAcceptanceTest.kt` - 5 real-compiler tests:
  inheritance hierarchy round trip, supertype-direction enforcement, and the 3-variance x 2-direction compile/reject
  matrix

## Decisions Made

- See `key-decisions` in frontmatter for the intern-order bug fix, the stub-directory proactive fix, and the deliberate
  non-closure of TYPE-02/TYPE-03 in REQUIREMENTS.md.
- Chose one `@Test` method per variance/direction cell (rather than a single `@ParameterizedTest`) so each cell's
  failure message is self-describing and greppable independently — matches the plan's "table-driven... assert all six
  cells" intent without hiding cell identity behind a parameter index.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed a type-parameter intern-order bug in the pickler's own golden-byte derivation**

- **Found during:** Task 1, first test run (golden byte assertion failed at byte index 11)
- **Issue:** The plan's own `<action>` code block for `classLevelTypeParam` (and `constructorLevelTypeParam`) computed
  the `TYPEBOUNDS(tpt)` `val` — which interns the lower/upper bound type names — before interning the type parameter's
  own name via `names.utf8(param.name)` inside the final `buffer{...}` call. Per the plan's own `<ground_truth>`
  intern-order table, the parameter's name (index 5, `"A"`) must be interned strictly before its bounds (indices 6-8,
  `Nothing`/`scala`/`Any`). The as-written code shifted the whole name table by three entries, producing the wrong byte
  at every downstream `TYPEREF`/name-ref site.
- **Fix:** Captured `names.utf8(param.name)` into its own `val nameRef` evaluated first, before computing `bounds`, in
  both `classLevelTypeParam` and `constructorLevelTypeParam`. Left a comment explaining why the ordering is
  load-bearing, mirroring the plan's own warning about not reordering `pickleClass`'s top-level `val`s.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- **Verification:** `Scala3TreePicklerTest`'s golden-byte assertion (`assertArrayEquals(GOLDEN_BOX_ASTS, ...)`) and
  `assertEquals(19, names.size)` both pass after the fix, on both matrix legs.
- **Committed in:** `e5d2c56` (Task 1 feat commit) — the fix was applied before the first commit of the implementation,
  so no separate fix commit was needed.

---

**Total deviations:** 1 auto-fixed (1 bug fix in the pickler's own type-parameter encoder, caught by the plan's own
golden-byte test on first run)
**Impact on plan:** Purely an ordering correction inside two private encoder functions; no shape, tag, or API surface
changed. The plan's documented ground truth (intern order, golden bytes, TEMPLATE child order) was followed exactly —
only the draft code's own internal `val` ordering needed correcting to match its own spec.

## Issues Encountered

- The plan's overall `<verification>` step 4
  (`grep -rn 'SHAREDtype\|SHAREDterm\|reserveAddr\|fillAddr' kettle-tasty-emitter/src/main/` returns nothing) is not
  literally satisfiable while keeping the plan's own prescribed doc comments: both `Scala3TreePickler.kt` and the
  pre-existing, untouched `ClassPickler.kt` mention `SHAREDtype` in prose explaining *why* no address back-reference is
  used. Confirmed via `javap`/code inspection that neither file calls `TastyFormat.SHAREDtype()`/`SHAREDterm()`/
  `reserveAddr()`/`fillAddr()` anywhere — the grep only matches documentation prose, not actual address-bookkeeping
  code. Same category of false-positive grep spec as 03-01's `Tops.package` finding; not auto-fixed, since the comments
  are accurate and valuable and the plan's own `<action>` code block for `ClassPickler`-derived comments already
  contains this exact wording.
- The plan's Task 1 acceptance criterion
  `grep -c 'SHAREDtype\|SHAREDterm\|reserveAddr\|fillAddr\|TYPEREFdirect\|TYPEREFsymbol' Scala3TreePickler.kt returns 0`
  has the identical false-positive cause (2 matching lines, both doc comments) and was not treated as a real failure for
  the same reason.
- `./gradlew build --continue` (whole-milestone verification) ran clean end-to-end (`BUILD SUCCESSFUL`), including
  `kettle-compiler-plugin` and `kettle-testkit`'s own real-compiler suites — no regression from this plan's additions.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `Scala3TreePickler` is ready for 03-05 (module/object pickling) to extend, and for 03-07 (Kotlin IR extraction
  integration) to drive with real Kotlin-derived `Scala3SourceUnit` values instead of hand-built fixtures.
- `EmittedDependency` is a ready-made, reusable classpath-assembly helper for any later plan needing a real-scalac round
  trip over pickled output.
- TYPE-02/TYPE-03 have real-compiler evidence over hand-built trees but remain `[ ]` Pending in REQUIREMENTS.md —
  closing them for real needs the Kotlin extractor (03-04) and mapper (03-06) landing so the pickler is driven by
  genuine Kotlin IR, not fixtures. Verified REQUIREMENTS.md still shows both `Pending` after this plan, per the
  project's known multi-plan requirements-bookkeeping caution.
- No blockers. Both `Scala3TreePickler.kt` and `EmittedDependency.kt`/`ClassShapeAcceptanceTest.kt` are additive; Phase
  2's `ClassPickler` and its goldens remain untouched (`git diff --stat` empty).

---
*Phase: 03-kotlin-ir-extraction-core-type-mapping*
*Completed: 2026-08-04*

## Self-Check: PASSED

All 4 created files and all 4 task commit hashes verified present on disk / in git history.
