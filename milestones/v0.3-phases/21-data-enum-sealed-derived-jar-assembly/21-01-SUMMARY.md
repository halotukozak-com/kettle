---
phase: 21-data-enum-sealed-derived-jar-assembly
plan: 01
subsystem: testing
tags: [kotlin-metadata, asm, fixtures, gradle, kettle-metadata-frontend, kettle-testkit, kettle-compiler-plugin]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: MetadataReader, ClasspathIndex, AsmClassFacts, MetadataClassExtractor/MetadataMemberExtractor
      (the front-end this plan's probe reads through, unchanged), the coreFixture source-set pattern this
      plan mirrors verbatim
provides:
  - a new dataEnumSealedFixture source set/jar (kettle.dataenum.*: Money/Ratio data classes, Palette/Suit
    enums, a 2-level multi-file Shape/Polygon/Circle/Square/Triangle sealed hierarchy), plain-kotlinc,
    stdlib-only, wired into :kettle-testkit:test, :kettle-metadata-frontend:test (as a file) and
    :kettle-compiler-plugin:test (as sources)
  - DataEnumSealedFixtureHygieneTest (permanent CI regression guard): unsigned/single-release/dev.kettle-free
    jar, all 10 locked class entries present, MEASURED Palette InnerClasses = [Palette$GREEN] only
  - SynthesizedMemberKindProbeTest (measurement only): the FILTER DECISION 21-02 Task 1 consumes
affects: [21-02, 21-03, 21-04, 21-05, 21-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Third parallel plain-kotlinc fixture source set (kettle.dataenum), mirroring coreFixture's
       source-set/Jar/consumable-configuration/cross-module-wiring pattern exactly"
    - "Measure-before-filter discipline: a MemberKind probe test decides a production filter's shape
       before any filter code is written"

key-files:
  created:
    - kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Money.kt
    - kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Palette.kt
    - kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Shape.kt
    - kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/ShapeExtras.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/DataEnumSealedFixtureHygieneTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SynthesizedMemberKindProbeTest.kt
  modified:
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt

key-decisions:
  - "FILTER DECISION: kind-based — every measured Kotlin-generated data-class member (Money/Circle:
     copy/component1/component2/equals/hashCode/toString) reads MemberKind.SYNTHESIZED, and Ratio's
     user-overridden toString reads DECLARATION. 21-02 filters MetadataMemberExtractor on
     fn.kind == MemberKind.SYNTHESIZED / property.kind == MemberKind.SYNTHESIZED for data classes; no
     name-heuristic fallback needed."
  - "New measured finding beyond the plan's anticipated decision-rule branches: an enum's values/valueOf/
     entries never appear in KmClass.functions/.properties AT ALL (Palette and the minimal Suit both
     measured empty besides Palette's own user-declared label). MetadataMemberExtractor needs NO
     enum-specific synthesized-member filter — there is nothing synthesized to filter on the metadata
     surface for an enum's own KmClass."

patterns-established:
  - "Pattern: measure MemberKind against a real fixture (with a user-override variant) BEFORE writing any
     synthesized-member filter — this plan's whole Task 3 exists to prevent 20-03's deferred Open Question 1
     from being guessed at implementation time."

requirements-completed: []

# Metrics
duration: 28min
completed: 2026-09-05
---

# Phase 21 Plan 01: Data/Enum/Sealed Fixture Set + MemberKind Measurement Summary

**A plain-kotlinc `kettle.dataenum` fixture jar (data class, bodied-entry enum, 2-level multi-file sealed
hierarchy) wired into three consuming modules, mechanically proven un-Kettled/unsigned, with the
`MemberKind.SYNTHESIZED` Open Question answered by measurement: `kind-based`, and a second unanticipated
finding — enums need no synthesized-member filter at all.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-09-05T10:02:00Z
- **Completed:** 2026-09-05T10:30:20Z
- **Tasks:** 3 completed
- **Files modified:** 10 (4 fixture sources, 3 build.gradle.kts, 2 new test files, 1 extended test-helper file)

## Accomplishments
- Built and wired a new `dataEnumSealedFixture` source set (package `kettle.dataenum`, distinct from
  `kettle.sample`/`kettle.core`) into `:kettle-testkit:test` (as a jar file), `:kettle-metadata-frontend:test`
  (as a non-purity-scanned resolvable configuration), and `:kettle-compiler-plugin:test` (as an original-sources
  directory input for 21-02's future differential IR oracle)
- `DataEnumSealedFixtureHygieneTest` (6 tests, permanent) mechanically proves the fixture jar is genuinely
  plain, unsigned, and structurally complete, and PINS the measured bodied-enum-entry ASM signal
- `SynthesizedMemberKindProbeTest` (6 tests, measurement only) answers 21-RESEARCH.md's Open Question 1
  with a recorded `FILTER DECISION:` line, writing zero production code

## Task Commits

Each task was committed atomically:

1. **Task 1: the dataEnumSealedFixture source set, its jar, and the cross-module wiring** - `8e3a155` (feat)
2. **Task 2: DataEnumSealedFixtureHygieneTest** - `ba9dc28` (test)
3. **Task 3: SynthesizedMemberKindProbeTest** - `544c1d6` (test)

**Plan metadata:** commit for this SUMMARY/STATE/ROADMAP update follows separately.

## Files Created/Modified
- `kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Money.kt` - `Money` (2-property data
  class) + `Ratio` (data class with a user-overridden `toString`, the Open-Question-1 discriminator variant)
- `kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Palette.kt` - `Palette` (3-entry enum,
  `GREEN` carries a body override) + `Suit` (minimal 3-entry enum, no bodied entry, no declared member)
- `kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/Shape.kt` - `sealed class Shape`, level-1
  leaf `Circle`, level-2 `sealed class Polygon`
- `kettle-testkit/src/dataEnumSealedFixture/kotlin/kettle/dataenum/ShapeExtras.kt` - `Polygon`'s own leaves
  `Square`/`Triangle`, in a SEPARATE file (the multi-file half of the hierarchy)
- `kettle-testkit/build.gradle.kts` - new `dataEnumSealedFixture` source set, `dataEnumSealedFixtureJar` task,
  `dataEnumSealedFixtureElements` consumable configuration, `tasks.test` wiring, plus
  `testImplementation(libs.asm.tree)` (Rule 3 blocking-issue fix for Task 2's `ClassNode` reads)
- `kettle-metadata-frontend/build.gradle.kts` - new `dataEnumSealedFixture` resolvable, non-purity-scanned,
  non-transitive configuration + `-Dkettle.dataEnumSealedFixture.jar` injection; `checkFrontendPurity` and its
  four scanned classpaths untouched
- `kettle-compiler-plugin/build.gradle.kts` - `dataEnumSealedFixtureSrcDir` + `-Dkettle.dataEnumSealedFixture.srcDir`
  injection for 21-02's differential IR oracle
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/DataEnumSealedFixtureHygieneTest.kt` - 6 permanent tests
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt` - added
  `dataEnumSealedFixtureJar`/`dataEnumEntry`/`dataEnumEntryNames`, mirroring the `coreFixture` triple
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SynthesizedMemberKindProbeTest.kt` - 6
  measurement tests, no production code

## Measured Palette InnerClasses (Task 2, verbatim)

```
MEASURED Palette InnerClasses: [kettle/dataenum/Palette$GREEN]
```

Only the bodied `GREEN` entry appears; `Palette$RED`/`Palette$BLUE` do not — confirmed at the ASM level, not
assumed. This is exactly the shape 21-02's `KEnumEntry.hasBodyOverride` wiring depends on.

## Measured per-class name -> MemberKind table (Task 3, verbatim)

```
MEASURED Palette functions (name -> kind): [(label, DECLARATION)]
MEASURED Palette properties (name): []
MEASURED Suit functions (name -> kind): []
MEASURED Suit properties (name): []
MEASURED Ratio functions (name -> kind): [(component1, SYNTHESIZED), (component2, SYNTHESIZED), (copy, SYNTHESIZED), (equals, SYNTHESIZED), (hashCode, SYNTHESIZED), (toString, DECLARATION)]
MEASURED Ratio properties (name): [denominator, numerator]
MEASURED Money functions (name -> kind): [(component1, SYNTHESIZED), (component2, SYNTHESIZED), (copy, SYNTHESIZED), (equals, SYNTHESIZED), (hashCode, SYNTHESIZED), (toString, SYNTHESIZED)]
MEASURED Money properties (name): [amount, currency]
MEASURED Circle functions (name -> kind): [(component1, SYNTHESIZED), (copy, SYNTHESIZED), (equals, SYNTHESIZED), (hashCode, SYNTHESIZED), (toString, SYNTHESIZED)]
MEASURED Circle properties (name): [radius]
```

**FILTER DECISION: kind-based** — every Kotlin-generated data-class member reads `SYNTHESIZED`
(`Money`/`Circle`: `copy`/`component1`/`component2`/`equals`/`hashCode`/`toString`), and `Ratio`'s
user-overridden `toString` reads `DECLARATION` — the decisive discriminator the decision rule
(21-01-PLAN.md Task 3) names as the `kind-based` trigger condition.

A second finding beyond what the plan's decision rule anticipated: an enum's `values`/`valueOf`/`entries`
**never appear in `KmClass.functions`/`.properties` at all** — `Palette` (3 entries, one bodied) and `Suit`
(3 entries, no bodied entry, no declared member) both measured with an empty function/property list besides
`Palette`'s own user-declared `label` (which correctly reads `DECLARATION`). Consequence for 21-02: no
enum-specific synthesized-member filter is needed in `MetadataMemberExtractor` — there is nothing
synthesized to filter out on the metadata surface for an enum's own `KmClass`; only the data-class filter
(`fn.kind == MemberKind.SYNTHESIZED` / `property.kind == MemberKind.SYNTHESIZED`) is real, new work.

## Decisions Made
- **FILTER DECISION: kind-based** (see measured table above) — 21-02 Task 1 filters
  `MetadataMemberExtractor` on `MemberKind.SYNTHESIZED`, not the IR path's name-heuristic.
- Enums need no synthesized-member filter at all (new measured finding, not anticipated by the plan's
  decision-rule branches, but unambiguous from the data: `Palette`/`Suit` both measured empty).
- Fixture design followed 21-RESEARCH.md's Open Question 2 recommendation: the sealed hierarchy is built
  entirely from TOP-LEVEL classes across 2 files, sidestepping the known, out-of-scope
  `MetadataTypeMapper.classifierRef` dot-vs-`$` nested-name gap.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added `testImplementation(libs.asm.tree)` to `kettle-testkit`**
- **Found during:** Task 2 (`DataEnumSealedFixtureHygieneTest`)
- **Issue:** The test needed ASM `ClassNode`-level reads (`innerClasses`, `sourceFile`) to measure the
  `Palette` InnerClasses record and the `Shape.kt`/`ShapeExtras.kt` SourceFile split; `kettle-testkit` only
  had `libs.asm` (the low-level `ClassReader`/`Opcodes` API `CoreFixtureHygieneTest` uses), not `asm-tree`.
- **Fix:** Added `testImplementation(libs.asm.tree)` — the same dependency `kettle-metadata-frontend`
  already uses for the identical recipe.
- **Files modified:** `kettle-testkit/build.gradle.kts`
- **Verification:** `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.DataEnumSealedFixtureHygieneTest"` green, 6/6.
- **Committed in:** `ba9dc28` (Task 2 commit)

**2. [Rule 1 - Bug in my own draft, self-corrected via measurement] Corrected the Palette/Suit assertions to
match the measured metadata surface, not the plan's anticipated shape**
- **Found during:** Task 3 (`SynthesizedMemberKindProbeTest`), first test run
- **Issue:** My initial draft assumed (per 21-RESEARCH.md's own framing) that `values`/`valueOf`/`entries`
  would appear in `KmClass.functions`/`.properties` with `MemberKind.SYNTHESIZED`. The first real test run
  measured otherwise: both appear NOWHERE in `Palette`'s or `Suit`'s `KmClass` surface.
- **Fix:** Corrected the assertions (and the `FILTER DECISION` prose) to the MEASURED values — this is
  exactly the "measured, not assumed" discipline the plan itself names; the test was never allowed to assert
  an assumption, so the failing first run was caught and corrected before commit, not shipped as a false
  assertion.
- **Files modified:** `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/SynthesizedMemberKindProbeTest.kt`
- **Verification:** `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.SynthesizedMemberKindProbeTest"` green, 6/6, after correction.
- **Committed in:** `544c1d6` (Task 3 commit, corrected before commit — no separate fix commit needed)

---

**Total deviations:** 2 auto-fixed (1 blocking dependency, 1 measurement self-correction before commit)
**Impact on plan:** Both fixes strengthen the plan's own "measured, not assumed" discipline; no scope creep,
no architectural change.

## Issues Encountered
None beyond the two deviations above (both resolved within the same task, no rework needed on a later task).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- 21-02 has everything it needs to write `MetadataMemberExtractor`'s synthesized-member filter:
  `fn.kind == MemberKind.SYNTHESIZED` for data-class functions, no filter needed for enums, and the
  `AsmClassFacts.innerClassNamesOf` fallback for `KEnumEntry.hasBodyOverride` is proven against a real,
  measured `Palette$GREEN` InnerClasses record.
- The fixture jar, its original sources, and both fixture-adjacent test-helper functions
  (`dataEnumEntry`/`dataEnumEntryNames`) are all in place for 21-02's differential IR oracle and any
  further data/enum/sealed extraction test.
- No blockers identified.

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Completed: 2026-09-05*

## Self-Check: PASSED

All 7 created files found on disk; all 3 task commits (`8e3a155`, `ba9dc28`, `544c1d6`) found in git history.
