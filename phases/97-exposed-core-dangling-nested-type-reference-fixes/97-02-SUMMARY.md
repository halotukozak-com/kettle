---
phase: 97-exposed-core-dangling-nested-type-reference-fixes
plan: 02
subsystem: testing
tags: [kotlin, scala3, mapper, nested-class, visibility, kctfork-free-unit-test]

# Dependency graph
requires: []
provides:
  - "RED-first unit contract (InternalNestedInterfaceAcceptanceTest) pinning Fix 2's exact admission bug: an
    internal-visibility nested CLASS/INTERFACE is silently excluded from the mapper's nestedDecls candidacy,
    leaving a public sibling's own superinterface reference dangling"
  - "Empirically-confirmed scope boundary for the eventual fix: internal-visibility nested OBJECT stays
    excluded, public nested interface stays unaffected"
affects: [97-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Per-file-local PKG/ANY_REF/fileWith(...) helpers copied by value, matching this phase's established
      wave-1 convention of keeping each new acceptance test file independently buildable with no cross-file
      imports"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/InternalNestedInterfaceAcceptanceTest.kt
  modified: []

key-decisions:
  - "Combined the positive case and the ComparisonOp-already-passes half into ONE @Test (not two), sharing
    the fixture via a private deriveOpModule() helper, since the plan allowed either split"
  - "Independently verified the 'ComparisonOp already maps and references OpBoolean today' half by
    temporarily reordering the two assertions and re-running (not committed) -- confirmed it passes on its
    own, not merely unreached due to the first assertTrue's early throw -- before reverting to the plan's
    prescribed assertion order for the final committed file"

patterns-established: []

requirements-completed: []

# Metrics
duration: 12min
completed: 2026-10-22
---

# Phase 97 Plan 02: Internal-Visibility Nested Interface Admission Contract Summary

**RED-first unit test pinning that an internal-visibility nested INTERFACE (`Op.OpBoolean`-shaped) is
silently dropped from the mapper's `nestedDecls` visibility filter before it ever reaches `mapClassDef`,
while the public sibling class that implements it already emits a dangling reference to it today.**

## Performance

- **Duration:** 12 min
- **Started:** 2026-10-22T14:13:00Z (approx, pre-plan HEAD `cb061a2b`)
- **Completed:** 2026-10-22T14:25:09Z
- **Tasks:** 1
- **Files modified:** 1 (new test file)

## Accomplishments
- Added `InternalNestedInterfaceAcceptanceTest` with 3 `@Test` methods covering the positive case, the
  internal-nested-OBJECT negative control, and the public-nested-interface true control
- Confirmed the exact predicted RED/GREEN split empirically against the unmodified tree, with JUnit XML
  evidence
- Independently verified (via a temporary, uncommitted assertion reorder) that the "ComparisonOp already
  maps and its traitParents already reference OpBoolean" half genuinely holds on its own today, rather than
  merely being unreached because the preceding assertion throws first

## RED baseline

| Test | Outcome | Quoted message |
| --- | --- | --- |
| `an internal-visibility nested interface implemented by a public sibling class is excluded from mapping, leaving the sibling's superinterface reference dangling` | **RED (fails)** | `org.opentest4j.AssertionFailedError: OpBoolean never became a companion nestedClasses entry on Op: null ==> expected: <true> but was: <false>` |
| `an internal-visibility nested object stays excluded` | **GREEN (passes)** | n/a — no failure |
| `a public nested interface is unaffected` | **GREEN (passes)** | n/a — no failure |

JUnit XML evidence (`kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.InternalNestedInterfaceAcceptanceTest.xml`):
```xml
<testsuite name="dev.kettle.mapper.InternalNestedInterfaceAcceptanceTest" tests="3" skipped="0" failures="1" errors="0" ...>
  <testcase name="an internal-visibility nested interface implemented by a public sibling class is excluded from mapping, leaving the sibling's superinterface reference dangling()" ...>
    <failure message="org.opentest4j.AssertionFailedError: OpBoolean never became a companion nestedClasses entry on Op: null ==&gt; expected: &lt;true&gt; but was: &lt;false&gt;" .../>
  </testcase>
  <testcase name="a public nested interface is unaffected()" .../>
  <testcase name="an internal-visibility nested object stays excluded()" .../>
</testsuite>
```

Additionally, to confirm the "ComparisonOp's own superinterface mapping already references OpBoolean today
(the bug is OpBoolean's own missing declaration, not a broken reference)" half of the plan's narrative is a
genuine independent fact rather than an assertion that merely never gets reached: the two assertions inside
the positive-case test were temporarily reordered (traitParents assertion first, nestedClasses assertion
second) and the test re-run, uncommitted. Result: the traitParents assertion passed on its own, and the test
instead failed at the (now second) nestedClasses assertion. This confirms both halves of the plan's claim
independently, before the file was reverted to the plan's prescribed assertion order for the final commit.

## Task Commits

1. **Task 1: Write InternalNestedInterfaceAcceptanceTest, RED-first on the unmodified tree** - `8e1828a8` (test)

**Plan metadata:** this SUMMARY's own commit (docs, to follow)

## Files Created/Modified
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/InternalNestedInterfaceAcceptanceTest.kt` - RED-first unit
  contract for Fix 2 (admission of an internal-visibility nested CLASS/INTERFACE into mapping candidacy),
  using the same hand-built-`KClassDecl`/`KModule` idiom as `NestedClassMappingTest.kt`, no kctfork/jar
  derivation

## Decisions Made
- Combined Fixture 1 (positive case) and Fixture 2 (negative control) onto the SAME `deriveOpModule()`
  fixture across two separate `@Test` methods, rather than duplicating the `op`/`comparisonOp` construction
  by hand twice — avoids the duplication the plan explicitly warned against
- Kept the plan's prescribed assertion order (nestedClasses check first, traitParents check second) in the
  final committed file, even though this means the already-passing traitParents half is never reached by
  this particular test run once the first assertion throws — verified separately (see RED baseline section)
  that it does hold independently, and documented that verification here rather than changing the committed
  file's shape

## Deviations from Plan

None - plan executed exactly as written. No production code (`*/src/main/*`) was touched; no
`.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` file was touched.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- This RED-first contract is ready for 97-03 to turn GREEN by narrowing the `KClassDecl.mapTopLevelClass`
  visibility filter (line ~521 of `KotlinToScala3Mapper.kt`) to exclude only `PRIVATE`/`PROTECTED`
  visibility for `CLASS`/`INTERFACE` kind nested declarations, or equivalently to admit `INTERNAL` alongside
  `PUBLIC` for those two kinds specifically — while leaving the separate OBJECT/ENUM_CLASS structural refusal
  (lines ~571-586) completely untouched, so this plan's negative control
  (`an internal-visibility nested object stays excluded`) stays GREEN after the fix lands.
- No blockers.

---
*Phase: 97-exposed-core-dangling-nested-type-reference-fixes*
*Completed: 2026-10-22*
