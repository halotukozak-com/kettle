---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 01
subsystem: testing
tags: [kotlin-to-scala3-mapper, nested-class-refusal, tasty, acceptance-test]

# Dependency graph
requires: []
provides:
  - "RED-first unit contract (NestedTypeReferenceRefusalAcceptanceTest) pinning Fix 1's root cause: a
    type reference to a structurally-refused nested enum/object passes the representability gate silently
    and the referencing declaration still maps with a dangling reference"
  - "Measured answer to 97-RESEARCH.md Open Question 1: the cross-class variant reproduces the identical
    RED shape as the same-class case -- the eventual fix cannot assume same-class-only registry lifetime"
affects: ["97-03 (production fix lands here, against this test)"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Parallel, independent KClassDecl/KModule fixture file per NestedClassMappingTest's own established
      idiom (local PKG/ANY_REF/fileWith, no shared import) -- used again for a sibling acceptance test"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedTypeReferenceRefusalAcceptanceTest.kt
  modified: []

key-decisions:
  - "UnsupportedFeature has no `fullName` property (only `declarationName`, `construct`, `declarationKind`,
    `reason`, `location`) -- the plan's interface-block pseudocode used `.fullName` as shorthand; the test
    uses the real field `declarationName` instead, confirmed against every other test file in the package
    (`CompanionFactoryRelocationTest`, `ContextParameterMappingTest`, etc.), none of which reference a
    `fullName` property on `UnsupportedFeature`."

requirements-completed: []

# Metrics
duration: 12min
completed: 2026-10-22
---

# Phase 97 Plan 01: RED-first nested-type-reference refusal contract Summary

**New `NestedTypeReferenceRefusalAcceptanceTest` (3 tests, no production code touched) empirically confirms
the predicted RED/GREEN split on the unmodified `KotlinToScala3Mapper`: a sibling function referencing a
structurally-refused nested `enum class` still maps with a dangling reference, in both the same-class and
cross-class shapes, while an unrelated sibling and an ordinary nested-class reference stay correctly
unaffected.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-10-22T14:12:00Z (approx, pre-plan HEAD read)
- **Completed:** 2026-10-22T14:24:29Z
- **Tasks:** 1 completed
- **Files modified:** 1 (new file)

**Pre-phase base hash:** `cb061a2b1af179e2272b8ee108fe85609ec210ff`

## Accomplishments
- Wrote a RED-first unit contract (`NestedTypeReferenceRefusalAcceptanceTest`) against the mapper's own
  hand-built `KClassDecl`/`KModule` intermediate representation -- no kctfork compile, no real jar,
  matching `NestedClassMappingTest`'s own established idiom.
- Ran the new test class against the UNMODIFIED tree and recorded the exact pass/fail outcome for all three
  tests, with JUnit XML evidence (see "RED baseline" table below).
- Answered 97-RESEARCH.md Open Question 1empirically: the cross-class variant (enum-owner class `A`
  declared before the referencing class `B`) reproduces the IDENTICAL RED failure shape as the same-class
  case -- `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct` check the reference's shape
  only and never cross-check the module-wide `NESTED_CLASS` refusal registry, regardless of which class
  declares the reference. This measured result tells 97-03 its fix's registry needs MODULE-WIDE lifetime,
  not merely same-class lifetime.

## Task Commits

Each task was committed atomically:

1. **Task 1: Write NestedTypeReferenceRefusalAcceptanceTest, RED-first on the unmodified tree** - `ac59fa16` (test)

**Plan metadata:** (this commit, below)

## RED baseline (recorded against the unmodified tree)

| Test | Outcome | Quoted failure message (JUnit XML) |
| --- | --- | --- |
| `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped` | **RED (FAILED)**, exactly as predicted | `org.opentest4j.AssertionFailedError: f still mapped with a dangling reference to the refused nested enum E: [f, g] ==> expected: <true> but was: <false>` |
| `a representable ordinary nested-class reference still maps cleanly` | **GREEN (PASSED)**, exactly as predicted (negative control) | n/a — no failure; `result.diagnostics.isEmpty()` and `h` is present in `classDef.methods` |
| `a refused nested enum referenced from a different class in the same module also refuses the referencing function` | **RED (FAILED)**, exactly as predicted (cross-class generality probe) | `org.opentest4j.AssertionFailedError: B.uses still mapped with a dangling reference to A's refused nested enum E2: [uses] ==> expected: <true> but was: <false>` |

Source: `kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.NestedTypeReferenceRefusalAcceptanceTest.xml`
(`tests="3" failures="2"`), captured at `2026-10-22T14:23:56.511Z`.

Note on the first test's "true control" half (`g (no reference to E) must stay mapped`): this assertion is
never reached within the test method because the preceding `assertTrue` for `f` throws first (JUnit stops
at the first failed assertion in a method body). The behavior block calls this half "a true control, not a
RED half" — it was not independently re-verified in isolation in this plan, since the plan's own acceptance
criteria only require the overall test-level RED/GREEN split (same-class RED, cross-class RED, ordinary
nested-class-reference control GREEN), which is exactly what the JUnit XML confirms. No deviation: this is
the predicted shape, not an unexpected outcome.

E's own stable-control assertion (`NESTED_CLASS` refusal for `$PKG.Outer.E` staying present) is likewise
inside the same short-circuited test body and was not independently isolated — consistent with the plan's
framing of it as "unaffected... stays present," which is what the eventual 97-03 fix must preserve, not a
claim this plan measured in isolation.

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedTypeReferenceRefusalAcceptanceTest.kt` - New
  RED-first acceptance test, 3 tests, hand-built `KClassDecl`/`KModule` fixtures, no production code touched

## Decisions Made
- `UnsupportedFeature.fullName` does not exist on the real type (only `declarationName`). The plan's
  interface-block code sample used `.fullName` as informal shorthand; the actual test uses
  `it.declarationName == "$PKG.Outer.f"` (and the `B.uses`/`Outer.E` equivalents), confirmed against the
  real `UnsupportedFeature` data class (`construct`, `declarationKind`, `declarationName`, `reason`,
  `location`) and against how every other test file in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/`
  reads `result.unsupported` entries.

## Deviations from Plan

None - plan executed exactly as written, modulo the one field-name correction noted above (not a behavioral
deviation -- the plan's own interface block was pseudocode, and the correction was needed purely to make
the file compile against the real `UnsupportedFeature` API).

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- 97-03 can implement the production fix directly against this test file: flip the same-class and
  cross-class tests from RED to GREEN without touching the negative control, and without needing a
  same-class-only registry (the measured cross-class RED result rules that scope out).
- No `*/src/main/*` files were touched; confirmed via `git diff --stat cb061a2b1af179e2272b8ee108fe85609ec210ff..HEAD -- '*/src/main/*'` returning empty.
- No `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` files were touched by this plan (requirements: []).

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*

## Self-Check: PASSED
- FOUND: kettle-mapper/src/test/kotlin/dev/kettle/mapper/NestedTypeReferenceRefusalAcceptanceTest.kt
- FOUND commit: ac59fa16
