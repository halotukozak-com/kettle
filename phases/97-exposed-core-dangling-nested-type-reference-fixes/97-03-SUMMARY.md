---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 03
subsystem: mapper
tags: [kotlin-to-scala3-mapper, nested-class-refusal, visibility, tasty]

# Dependency graph
requires:
  - phase: 97-01
    provides: "RED-first NestedTypeReferenceRefusalAcceptanceTest pinning Fix 1's root cause"
  - phase: 97-02
    provides: "RED-first InternalNestedInterfaceAcceptanceTest pinning Fix 2's root cause"
provides:
  - "Fix 1 (EXPOSED-01): a module-wide refusedNestedTypeNames registry, populated by the structural
    NESTED_CLASS refusal loop and consulted by refuseAndAbortIfUnrepresentable, so any declaration
    referencing an already-refused nested enum class/object is refused too instead of emitting a
    dangling reference"
  - "Fix 2 (EXPOSED-02): the nestedDecls visibility filter in mapTopLevelClass now admits an
    internal-visibility nested CLASS/INTERFACE into mapping candidacy, same as a public one"
affects: ["97-04 (flips exposed-core's real-library pinned-gap tests to value assertions)", "97-05 (docs/requirements closure)"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Mapper-instance-level mutable registry (refusedNestedTypeNames, mirroring the existing `unsupported`
      field) threaded into a shared representability-check function, so a structural refusal made while
      processing one declaration can retroactively affect the representability of another, unrelated
      declaration processed later in the same mapModule() call"

key-files:
  created: []
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt

key-decisions:
  - "Also outer-qualified the structural NESTED_CLASS refusal's own declarationName (e.g. 'Outer.E'
    instead of bare 'E') while touching that loop -- the bare form was both ambiguous and, measured
    against 97-01's own test, did not match the qualified dotted name a referencing KTypeRef actually
    carries, which the new registry lookup depends on for its key equality."
  - "Did not add nested-type-argument handling (e.g. List<UuidVersion>) to the registry check -- out of
    this phase's measured scope per the plan's own explicit instruction; only a direct dottedName
    equality check was added."

requirements-completed: []

# Metrics
duration: 20min
completed: 2026-10-22
---

# Phase 97 Plan 03: Fix 1 (refusal-propagation registry) and Fix 2 (internal nested CLASS/INTERFACE admission) Summary

**Both of Phase 97's production fixes landed entirely inside `KotlinToScala3Mapper.kt`: a module-wide
`refusedNestedTypeNames` registry closes the dangling-reference gap for refused nested enum/object types,
and a narrowed `nestedDecls` visibility filter admits internal-visibility nested CLASS/INTERFACE
declarations into companion `nestedClasses` candidacy.**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-10-22T14:15:00Z (approx)
- **Completed:** 2026-10-22T14:33:00Z
- **Tasks:** 2 completed
- **Files modified:** 1

## Accomplishments
- Fix 1 (EXPOSED-01): added `private val refusedNestedTypeNames = mutableSetOf<String>()`, populated it
  at the exact point the structural `NESTED_CLASS` refusal loop refuses a nested `object`/`enum class`,
  and made `refuseAndAbortIfUnrepresentable` consult it (as a `NESTED_TYPE_REFERENCE` refusal) whenever
  `Scala3TypeMapping.unrepresentableReason` finds nothing wrong but the reference's `dottedName` names an
  already-refused nested type.
- Discovered and fixed, in the same loop, that the structural `NESTED_CLASS` refusal's own
  `declarationName` was bare (e.g. `"pkg.E"`) rather than outer-qualified (`"pkg.Outer.E"`) -- required for
  the new registry's key to match a referencing `KTypeRef`'s `dottedName`, and also makes the user-visible
  diagnostic unambiguous.
- Fix 2 (EXPOSED-02): narrowed the `nestedDecls` visibility filter so a nested `CLASS`/`INTERFACE` is
  admitted regardless of Kotlin-level visibility (`internal` has no JVM-level representation for a type
  itself), while a nested `OBJECT`/`ENUM_CLASS` still requires `PUBLIC` visibility to reach the (unchanged)
  structural `NESTED_CLASS` refusal loop below it.
- Verified both 97-01's and 97-02's RED-first acceptance tests are now fully GREEN, and the full
  `:kettle-mapper:test` module (404 tests across 34 test classes) builds green with zero regressions.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fix 1 -- thread a refused-nested-type registry into refuseAndAbortIfUnrepresentable** -
   `83e2d647` (fix)
2. **Task 2: Fix 2 -- admit an internal-visibility nested CLASS/INTERFACE into mapping candidacy** -
   `1ffe67a1` (fix)

**Plan metadata:** (this commit, below)

## Diff Regions Touched

**Fix 1** (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`):
- Lines 139-144: new `refusedNestedTypeNames` field (KDoc + declaration), alongside the pre-existing
  `unsupported` field at line 137.
- Lines 592-609: the structural `NESTED_CLASS` refusal loop (`emittableNested...filter{OBJECT||ENUM_CLASS}.forEach{bad->...}`)
  now builds `qualifiedName = "${this.fullName}.${bad.simpleName}"` once, adds it to
  `refusedNestedTypeNames`, and passes it (instead of the bare `bad.fullName`) as the refusal's own
  `declarationName`.
- Lines 2242-2260: `refuseAndAbortIfUnrepresentable` now has an `else if (dottedName in refusedNestedTypeNames)`
  branch that refuses the referencing declaration as `NESTED_TYPE_REFERENCE` when the ordinary
  `Scala3TypeMapping` check found nothing wrong but the reference names an already-refused nested type.

**Fix 2** (same file):
- Lines 525-538: the `nestedDecls` filter inside `mapTopLevelClass`'s `CLASS, INTERFACE ->` branch now
  reads `.filter { it.visibility == KVisibility.PUBLIC || it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE }`
  (previously `.filter { it.visibility == KVisibility.PUBLIC }`), with a comment explaining the JVM-level
  rationale. The separate structural `OBJECT`/`ENUM_CLASS` refusal loop (now at lines ~588-610) and
  `mapClassDef`'s member-level visibility filters are untouched.

## RED-to-GREEN Table

| Test file | Test | 97-01/97-02 RED baseline | This plan's HEAD |
| --- | --- | --- | --- |
| `NestedTypeReferenceRefusalAcceptanceTest` | `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped` | RED (FAILED) | **GREEN (PASSED)** |
| `NestedTypeReferenceRefusalAcceptanceTest` | `a representable ordinary nested-class reference still maps cleanly` | GREEN (PASSED, negative control) | **GREEN (PASSED)**, unchanged |
| `NestedTypeReferenceRefusalAcceptanceTest` | `a refused nested enum referenced from a different class in the same module also refuses the referencing function` | RED (FAILED) | **GREEN (PASSED)** |
| `InternalNestedInterfaceAcceptanceTest` | `an internal-visibility nested interface implemented by a public sibling class is excluded from mapping, leaving the sibling's superinterface reference dangling` | RED (FAILED) | **GREEN (PASSED)** |
| `InternalNestedInterfaceAcceptanceTest` | `an internal-visibility nested object stays excluded` | GREEN (PASSED, negative control) | **GREEN (PASSED)**, unchanged |
| `InternalNestedInterfaceAcceptanceTest` | `a public nested interface is unaffected` | GREEN (PASSED, true control) | **GREEN (PASSED)**, unchanged |

JUnit XML evidence:
- `TEST-dev.kettle.mapper.NestedTypeReferenceRefusalAcceptanceTest.xml`: `tests="3" failures="0" errors="0"`
- `TEST-dev.kettle.mapper.InternalNestedInterfaceAcceptanceTest.xml`: `tests="3" failures="0" errors="0"`
- `TEST-dev.kettle.mapper.NestedClassMappingTest.xml`: `tests="8" failures="0" errors="0"` (unregressed)
- `TEST-dev.kettle.mapper.NestedObjectSealedChildTest.xml`: `tests="8" failures="0" errors="0"` (unregressed)
- Full `:kettle-mapper:test` module (34 test classes): `BUILD SUCCESSFUL`, 404 tests, 0 failures, 0 errors,
  0 skipped (aggregated from all `TEST-*.xml` files under `kettle-mapper/build/test-results/test/`)

## Files Created/Modified
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - Both fixes; see "Diff Regions
  Touched" above for exact line ranges.

## Decisions Made
- Outer-qualified the structural `NESTED_CLASS` refusal's own `declarationName` (see key-decisions in
  frontmatter) -- a Rule 1 (auto-fix bug) deviation, directly discovered while implementing Task 1 and
  directly required for the registry key to match a referencing `KTypeRef.dottedName`.
- Did not thread the new registry into the two direct call sites of `Scala3TypeMapping.unrepresentableReason`
  that bypass `refuseAndAbortIfUnrepresentable` (sealed-hierarchy child-emittability check, extension-receiver
  check) -- per the plan's scope guard, confirmed neither is on the measured `Table.autoGenerate` carrier
  path and no RED test exercised them.
- Did not add nested-type-argument handling (e.g. a refused type appearing inside `List<...>`) to the new
  check -- out of this phase's measured scope; only the direct, bare-reference `dottedName` equality shape
  measured by 97-01's fixtures was implemented.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Outer-qualified the structural NESTED_CLASS refusal's own declarationName**
- **Found during:** Task 1
- **Issue:** The pre-existing `refuse(UnsupportedConstruct.NESTED_CLASS, kindLabel, bad.fullName, ...)` call
  used `bad.fullName`, which is bare (a nested `KClassDecl`'s own `packageName`/`simpleName` never carry the
  outer class's segment, e.g. `"kettle.fx.E"` rather than `"kettle.fx.Outer.E"`). 97-01's own
  `NestedTypeReferenceRefusalAcceptanceTest` asserts `it.declarationName == "$PKG.Outer.E"` for this exact
  refusal entry, which failed against the bare form once the test's two earlier (previously RED-blocking)
  assertions started passing.
- **Fix:** Built `val qualifiedName = "${this.fullName}.${bad.simpleName}"` once in the loop and used it both
  as the registry key and as the refusal's own `declarationName` argument.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** `NestedTypeReferenceRefusalAcceptanceTest` (3/3 GREEN), `NestedObjectSealedChildTest`
  (8/8 GREEN, which only ever asserts `endsWith(...)` or `contains(...)` on `declarationName`/`reason` for
  `NESTED_CLASS` refusals, never bare equality), `NestedClassMappingTest` (8/8 GREEN) all confirmed
  unaffected/passing.
- **Committed in:** `83e2d647` (part of Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 bug fix)
**Impact on plan:** Necessary for Task 1's own acceptance test to pass; narrowly scoped to the exact loop
the task was already editing. No scope creep -- no other refusal message's `declarationName` format was
touched (e.g. `INNER_CLASS`'s own refusal at a different loop stays bare, matching its own existing test
`InnerClassMappingTest`'s `assertEquals("kettle.sample.Middle", ...)`).

## Issues Encountered
None beyond the one auto-fixed issue documented above.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Both of Phase 97's measured production gaps (EXPOSED-01, EXPOSED-02) are closed, entirely inside
  `KotlinToScala3Mapper.kt`; `git diff --stat 22267ecf..HEAD -- '*/src/main/*'` lists exactly that one file.
- `Scala3TypeMapping.kt` and every other `*/src/main/*` file remain untouched, as required by the plan's
  scope guard.
- 97-04 can now flip exposed-core's real-library pinned-gap tests (for `Table.autoGenerate`'s `UuidVersion`
  parameter and `ComparisonOp`'s `OpBoolean` superinterface) from pinned-failure assertions to positive
  value assertions, since both underlying mapper gaps are fixed.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*

## Self-Check: PASSED
- FOUND: .planning/phases/97-exposed-core-dangling-nested-type-reference-fixes/97-03-SUMMARY.md
- FOUND commit: 83e2d647
- FOUND commit: 1ffe67a1
