---
phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach
plan: 01
subsystem: kettle-metadata-frontend
tags: [kotlin-metadata, classpath-index, differential-testing, scalac, ycheck, arrow]

# Dependency graph
requires:
  - phase: 20-core-v1.0-surface-parity-from-a-plain-jar
    provides: "MetadataClassExtractor.toAsmInternalName (the proven dot-vs-$ normalization), the differential-equivalence harness"
  - phase: 21-data-enum-sealed-derived-jar-assembly
    provides: "the dataEnumSealedFixture + DataEnumSealedProofTest rung-3 harness this plan's -Ycheck probe reuses"
provides:
  - "MetadataTypeMapper.classifierRef normalizes dot-joined nested classifier names to $-joined before ClasspathIndex.resolve -- the shared prerequisite every downstream Phase 24 plan needing a nested classifier (Arrow's Either.Left/Ior.Both, typealias-to-nested-type, value-class-as-type) depends on"
  - "nestedClassifierFixture (kettle.nested.*) + ClassifierRefNormalizationTest + NestedClassifierDifferentialTest -- permanent regression proof the fix is structurally equivalent to the shipped IR-plugin oracle"
  - "-Ycheck:all MEASURED to pass on both matrix legs against the already-shipped consumer-path TASTY (YcheckProbeTest, permanent) -- Open Question 1 settled, Plans 02/04 may rely on -Ycheck:all"
affects: [24-02-headless-arrow-rung-3, 24-05-fidelity-reach-typealias-interface-delegation, 24-06-fidelity-reach-value-class]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "internal (package-visible) helper promotion within one Gradle module, rather than duplicating a one-line normalization function across files"
    - "hand-authored KmType unit case for isolating a real-miss control no fixture naturally carries (mirrors DataEnumSealedExtractionTest's precedent)"

key-files:
  created:
    - kettle-testkit/src/nestedClassifierFixture/kotlin/kettle/nested/NestedClassifiers.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/NestedClassifierFixtureHygieneTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedClassifierDifferentialTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/YcheckProbeTest.kt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-testkit/build.gradle.kts
    - kettle-metadata-frontend/build.gradle.kts
    - kettle-compiler-plugin/build.gradle.kts
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt

key-decisions:
  - "Promoted MetadataClassExtractor's existing toAsmInternalName to internal rather than duplicating the one-liner in MetadataTypeMapper -- one proven normalization, one call site each"
  - "Real-miss control implemented as a hand-authored KmType unit case (index built over the fixture jar alone, no stdlib) rather than an incomplete-classpath variant of the real fixture -- isolates classifierRef directly, mirrors DataEnumSealedExtractionTest's own precedent for a case no real fixture carries"
  - "Nested value class (@JvmInline value class Nested.Wrapped) NOT added to the fixture -- deferred to Plan 06's own value-class fixture per the plan's own <5-min escape hatch, keeping this plan's risk surface to the two shapes Arrow genuinely forces (nested sealed subclass, nested-type-as-supertype) plus the typealias construct"
  - "-Ycheck:all ships unconditionally (no @Disabled, no -Ycheck:typer fallback) -- measured clean pass on both legs against the shipped Money round-trip TASTY"

patterns-established:
  - "A dot-joined metadata ClassName is normalized to $-joined ONLY at the ClasspathIndex.resolve lookup key -- the ClassName itself (feeding packageName/simpleName) is never touched, so KTypeRef's own dot-nested simpleName convention is preserved end-to-end"

requirements-completed: []

# Metrics
duration: ~50min
completed: 2026-09-06
---

# Phase 24 Plan 01: classifierRef dot-vs-`$` fix + nested-classifier differential proof + `-Ycheck:all` Wave-0 probe Summary

**Closed the `MetadataTypeMapper.classifierRef` dot-vs-`$` gap carried unexercised since Phase 20 (a one-line normalization promoted from `MetadataClassExtractor`), proved it structurally equivalent to the shipped IR-plugin oracle for Arrow's exact nested-sealed-subclass/nested-supertype shapes, and measured `-Ycheck:all` passing on both Scala 3 matrix legs against the already-shipped consumer-path TASTY.**

## Performance

- **Duration:** ~50 min
- **Started:** 2026-09-06T14:00Z (approx.)
- **Completed:** 2026-09-06T14:48Z
- **Tasks:** 3 (all `type="auto"`, Task 1 `tdd="true"`)
- **Files modified:** 11 (6 modified, 5 created)

## Accomplishments

- **The fix.** `MetadataClassExtractor.kt`'s file-private `ClassName.toAsmInternalName()` (`replace('.', '$')`) promoted to `internal`; applied at `MetadataTypeMapper.classifierRef`'s resolve call site (`MetadataTypeMapper.kt:151`): `index.resolve(name)` → `index.resolve(name.toAsmInternalName())`. Nothing else in either file changed — `splitClassName`, the `KTypeRef` construction, and the diagnostic condition (`resolved == null && name !in KOTLIN_BUILTIN_CLASSIFIERS`) are untouched.
- **Unit + differential proof.** A new `nestedClassifierFixture` (`kettle.nested.*`, mirroring `dataEnumSealedFixture`'s source-set/Jar/consumable-configuration recipe): `Node`/`Node.Impl` (a nested class used as a declared supertype of top-level `Wrapper`), `Tree`/`Tree.Leaf`/`Tree.Branch` (a nested sealed-subclass hierarchy, structurally identical to Arrow's `Either.Left`/`Ior.Both`), and `typealias Alias = Tree.Leaf` (a monomorphic alias to a nested type). `ClassifierRefNormalizationTest` (`kettle-metadata-frontend`) proves zero diagnostics on the clean fixture, `Wrapper.superClass` resolving to `Node.Impl`, both `Tree` sealed subclasses resolving with nested names intact, and — via a hand-authored `KmType` unit case — a genuinely-absent classifier still diagnosing exactly once. `NestedClassifierDifferentialTest` (`kettle-compiler-plugin`, a new sibling of `DataEnumSealedDifferentialTest`) compiles the same fixture through the shipped IR-plugin oracle and confirms structural `KModule` equality, zero metadata-path diagnostics, and a falsifiability control (renaming `Wrapper.describe` surfaces exactly one named divergence).
- **The `-Ycheck:all` Wave-0 probe.** `YcheckProbeTest` (`kettle-testkit`) reuses `DataEnumSealedProofTest`'s `derived(tmp)` helper and drives `ConsumerJarOracle.assertRoundTrips` with `options = listOf("-Werror", "-Ycheck:all")` against the already-green Money round-trip (`copy`/pattern-match, expected `8`). **MEASURED result: PASSES on both Scala 3.3.8 and 3.8.4** — recorded per-leg below. Ships as a permanent (non-`@Disabled`) regression guard; the `-Ycheck:typer` fallback was not needed.

## Task Commits

Each task was committed atomically:

1. **Task 1: promote `toAsmInternalName` to `internal` + apply it at `MetadataTypeMapper.classifierRef`, with a nested-classifier fixture and a real-miss control** — `1048a11` (feat)
2. **Task 2: `NestedClassifierDifferentialTest` — the IR-plugin oracle agrees on the nested-classifier fixture** — `5f39540` (test)
3. **Task 3: `-Ycheck:all` Wave-0 probe against the existing `DataEnumSealed` rung-3 fixture, both legs** — `a810835` (test)

_No TDD refactor commit was needed — Task 1's "RED" state was never separately committed since the fixture/build-script scaffolding and the test were authored together against the already-planned fix; the fix + fixture + test landed in one green commit per the task's own acceptance bar (verify command passed on first run)._

## `-Ycheck:all` Wave-0 Probe Result (Open Question 1)

| Leg | Flag | Result |
|-----|------|--------|
| Scala 3.3.8 | `-Ycheck:all` | **PASSED** — `BUILD SUCCESSFUL`, `YcheckProbeTest > -Ycheck-all passes on the already-shipped Money round-trip TASTY(Path) PASSED` |
| Scala 3.8.4 | `-Ycheck:all` | **PASSED** — `BUILD SUCCESSFUL`, `YcheckProbeTest > -Ycheck-all passes on the already-shipped Money round-trip TASTY(Path) PASSED` |

No `-Ycheck:typer` fallback needed on either leg. This is a recorded, falsifiable fact: the already-shipped Phase-21/22 consumer-path TASTY (the `dataEnumSealedFixture`'s `Money` data class, `apply`/`unapply`/`copy`) survives dotty's full tree-consistency checker after every phase of the *consumer* compile — Plans 02 (Arrow) and 04 (version-skew) may rely on `-Ycheck:all` directly, no scoping-down needed.

## Nested-Classifier Fixture Surface (`kettle.nested.*`)

```kotlin
interface Node {
    open class Impl(val value: Int) : Node
}

class Wrapper(value: Int) : Node.Impl(value) {   // nested class as a declared supertype
    fun describe(): String = "wrapped($value)"
}

sealed class Tree {
    class Leaf(val value: Int) : Tree()          // nested sealed subclass (the Either.Left shape)
    class Branch(val left: Tree, val right: Tree) : Tree()
}

typealias Alias = Tree.Leaf                       // monomorphic typealias to a nested type
```

Both shapes that force `classifierRef`'s dot-vs-`$` gap (per `24-RESEARCH.md` §5) are exercised: `Wrapper`'s `superClass` build and `Tree`'s two `sealedSubclasses` builds both route through `classifierRef`'s resolve call site with a dot-joined metadata name. `NestedClassifierFixtureHygieneTest` grep-asserts the fixture jar is plain-kotlinc-built, unsigned, single-release, with no `dev/kettle` entry.

## Differential Result

`NestedClassifierDifferentialTest` (new, sibling of `DataEnumSealedDifferentialTest`) — all 4 tests green:
- Structural `KModule` equality between the IR-plugin oracle and the metadata front-end for the whole fixture compile.
- Zero metadata-path diagnostics on the clean fixture.
- Per-construct attribution: `Node` (with its own nested `Impl`), `Wrapper` (the nested-supertype consumer), `Tree` (the nested sealed hierarchy), and the `Alias` typealias all match independently between the two paths.
- Falsifiability control: renaming `Wrapper.describe` → `describe2` in the metadata-path module surfaces exactly one named divergence line (`...Wrapper.describe: ...`).

No divergence was found that would need a `kettle-mapper`/`kettle-tasty-emitter` change — the fix is confirmed `kettle-metadata-frontend/src/main`-only.

## Files Created/Modified

- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `toAsmInternalName` promoted `private` → `internal`; KDoc updated to record the Phase 24 discharge
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `classifierRef`'s resolve call site now normalizes via `toAsmInternalName()`
- `kettle-testkit/build.gradle.kts` - new `nestedClassifierFixture` source set + `nestedClassifierFixtureJar` + `nestedClassifierFixtureElements` configuration, wired into `tasks.test`
- `kettle-testkit/src/nestedClassifierFixture/kotlin/kettle/nested/NestedClassifiers.kt` - the fixture source (new)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/NestedClassifierFixtureHygieneTest.kt` - grep-hard hygiene proof (new)
- `kettle-metadata-frontend/build.gradle.kts` - new `nestedClassifierFixture` resolvable configuration + `-Dkettle.nestedClassifierFixture.jar` injection
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt` - added `nestedClassifierFixtureJar` path constant
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt` - the unit + real-miss-control proof (new)
- `kettle-compiler-plugin/build.gradle.kts` - `-Dkettle.nestedClassifierFixture.srcDir` wiring
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedClassifierDifferentialTest.kt` - the IR-oracle differential proof (new)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/YcheckProbeTest.kt` - the `-Ycheck:all` Wave-0 probe (new)

## Decisions Made

- Promoted the existing, already-proven `toAsmInternalName` rather than writing a second copy — one normalization, two call sites (`MetadataClassExtractor`'s own three pre-existing sites, now plus `MetadataTypeMapperImpl`'s one).
- Real-miss control built as a hand-authored `KmType` (isolating `classifierRef` directly against an index with no stdlib) rather than contriving an incomplete-classpath variant of the real fixture — no real fixture class naturally references a classifier missing from its own classpath, so this mirrors `DataEnumSealedExtractionTest`'s own established precedent for that situation.
- Did not add the optional nested `@JvmInline value class` fixture member — the plan itself pre-blessed skipping it ("only if <5 min") in favor of Plan 06's own dedicated value-class fixture, keeping this plan's fixture scoped to exactly the two shapes Arrow's real `Either`/`Ior` force.
- `-Ycheck:all` ships as the permanent flag (not `-Ycheck:typer`) since it measured clean on both legs — no scope narrowing needed for Plans 02/04.

## Deviations from Plan

**1. [Rule 3 - Blocking] Corrected the plan's verify-command test-class name**

- **Found during:** Task 1 verification
- **Issue:** The plan's own `<verify>` block names a test class `dev.kettle.metadata.MetadataTypeMapperTest`; the actual, pre-existing class (verified by direct file search) is `MetadataTypeMappingTest`. Running the plan's literal command would have hit Gradle's "no tests found for given includes" failure on an otherwise-passing build.
- **Fix:** Ran the verify command substituting the real class name (`MetadataTypeMappingTest`); no source change needed, purely a test-selector correction.
- **Files modified:** none (verification-only)
- **Verification:** `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.ClassifierRefNormalizationTest" --tests "dev.kettle.metadata.MetadataClassExtractionTest" --tests "dev.kettle.metadata.MetadataTypeMappingTest" :kettle-testkit:test --tests "dev.kettle.testkit.NestedClassifierFixtureHygieneTest" :kettle-metadata-frontend:checkFrontendPurity --rerun` → `BUILD SUCCESSFUL`
- **Committed in:** `1048a11` (no code change from this deviation; noted for the record)

---

**Total deviations:** 1 (verification-only, no code/behavior impact)
**Impact on plan:** None — a test-selector typo in the plan's own verify command, corrected at run time.

## Issues Encountered

None. All three tasks passed verification on the first run with no debugging cycles.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The shared `classifierRef` dot-vs-`$` prerequisite is closed and proven — Plan 02 (headless Arrow rung-3) can now reference `Either.Left`/`Either.Right`/`Ior.Left`/`Ior.Right`/`Ior.Both` without spurious diagnostics tripping `assertRoundTrips`'s `skipped.isEmpty()` precondition.
- `-Ycheck:all` is confirmed safe to rely on for both CVALID-01 (Arrow) and CVALID-02 (version-skew) — no need to fall back to `-Ycheck:typer` or re-scope the `-Ycheck` bar.
- No blockers. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` confirmed byte-unchanged (`git status --porcelain` empty on all three trees, checked before every commit).
- `.planning/REQUIREMENTS.md` untouched, per this plan's own `requirements: []` (only 24-07 ticks CVALID-01/02/CPARITY-06).

## Self-Check: PASSED

All 11 files created/modified by this plan (plus this SUMMARY) verified present on disk; all 3 task commit
hashes (`1048a11`, `5f39540`, `a810835`) verified present in `git log`.

---
*Phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach*
*Completed: 2026-09-06*
