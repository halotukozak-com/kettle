---
phase: 20-core-v1-0-surface-parity-from-a-plain-jar
plan: 05
subsystem: testing
tags: [differential-testing, kotlin-metadata-jvm, kettle-metadata-frontend, kettle-compiler-plugin, ir-parity, kettle-model]

# Dependency graph
requires:
  - phase: 20-core-v1-0-surface-parity-from-a-plain-jar
    provides: "20-04's MetadataModuleExtractor (the front-end's public entry point) and 20-01's coreFixture sources/jar cross-wiring"
provides:
  - "KModuleNormalizer — deterministic-ordering + Audit-1 (KSourceLocation.line only) normalization, plus a construct-attributed describe(...) diff, reusable unchanged by Phases 21-24"
  - "DifferentialEquivalenceTest (EXTRACT-05) — one real kotlinc compile, two front-ends (IrModuleExtractor oracle + MetadataModuleExtractor), normalized structural equality, zero-diagnostics proof, per-construct attribution, and a falsifiability control"
  - "Three genuine metadata-front-end bug fixes the differential test caught: nested-class simpleName dot-vs-bare, Kotlin built-in classifiers flooding diagnostics, and the type-parameter implicit kotlin.Any? upper bound"
affects: [20-06, 20-07, 21, 22, 23, 24]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "differential-equivalence harness: compile ONCE through the shipped IR-plugin path (oracle), point the metadata front-end at that SAME compile's .class output dir, normalize both KModule trees, compare by plain data-class equality — the pattern every later v0.3 phase (21-24) reuses for every new construct"
    - "positional (zip-based) construct-attributed diffing: both sides are two extractions of the SAME compile, so after deterministic-order normalization every matching construct sits at the same index — lets a single perturbed field surface as exactly one named line instead of a cascade of spurious present/missing noise"
    - "DECLARATION vs REFERENCE name asymmetry: a KClassDecl's own simpleName is the BARE relative name (mirrors IrModuleExtractor's irClass.name.asString()); a KTypeRef's simpleName referencing that same class stays dot-qualified (mirrors classId.relativeClassName.asString()) — the two call sites were already asymmetric in IR and must stay asymmetric in metadata too"
    - "Kotlin's own built-in/magic classifiers (kotlin.Any, Int, String, CharSequence, Comparable, ...) have NO physical .class file in any real jar (MEASURED via unzip -l against the real kotlin-stdlib-2.4.0.jar) — recognized by NAME, never resolved through ClasspathIndex, mirroring the established kotlin/Any-by-name precedent from MetadataClassExtractor's superclass rule"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt

key-decisions:
  - "Fixed three genuine metadata-front-end bugs the differential test surfaced, all inside kettle-metadata-frontend/src/main per the plan's own instruction ('the divergence is a FRONT-END bug ... fix it in kettle-metadata-frontend'), never touching kettle-model/kettle-mapper/kettle-tasty-emitter: (1) MetadataClassExtractor's private splitClassName built a KClassDecl's OWN simpleName from the dot-qualified metadata tail ('Widget.Companion') instead of the bare relative name ('Companion') IrModuleExtractor uses for a declaration's own name — fixed by taking substringAfterLast('.') on the tail, confirmed against IR's own asymmetric convention (KClassDecl.simpleName reads irClass.name.asString() bare, while KTypeRef.simpleName for a REFERENCE reads classId.relativeClassName.asString() dot-qualified — deliberately left untouched in MetadataTypeMapper's own separate splitClassName); (2) MetadataTypeMapper.classifierRef unconditionally called ClasspathIndex.resolve for EVERY classifier reference, and Kotlin's own built-in/magic types (Any, Int, Long, String, CharSequence, Comparable, Number, Throwable, Array, Enum, Annotation, the collection interfaces, the primitive array types) have NO physical .class file in ANY real jar (measured via unzip -l against the real kotlin-stdlib-2.4.0.jar) — every ordinary type reference was flooding the diagnostics list with a spurious 'unresolved classifier' entry; fixed with a small, measured, cited KOTLIN_BUILTIN_CLASSIFIERS set that skips both the resolve call and the diagnostic for these names only (a genuinely unresolved classifier is still diagnosed exactly as before); (3) MetadataTypeMapper.toKTypeParam's upperBounds was empty for an unbounded type parameter, while IR's IrTypeParameter.superTypes always carries an explicit kotlin.Any? bound (Fir2Ir materializes it) — fixed by synthesizing the SAME implicit bound (nullable, matching Kotlin's own 'default upper bound is Any?' language rule) when metadata's own upperBounds list is empty."
  - "Updated 3 pre-existing 20-04 tests (MetadataClassExtractionTest x2, MetadataModuleExtractionTest x1) whose expected values had encoded the first two bugs' WRONG behavior ('Widget.Companion' as a bare simpleName; an empty upperBounds list) — this is correcting a stale assertion to match now-fixed, IR-parity-confirmed behavior, not a scope change."
  - "KModuleNormalizer's describe(...) diffs POSITIONALLY (zip, not by-name lookup) rather than matching constructs by name/arity: both sides are two extractions of the exact SAME compile, so after normalize()'s deterministic ordering every matching construct pair sits at the same list index — this is what makes the falsifiability control (Task 2 Test 4) surface a single renamed function as exactly ONE line (the 'name' field diverging at that index) instead of a two-line 'missing/present' cascade a name-keyed lookup would produce."
  - "KModuleNormalizerTest (Task 1's 3 self-tests) lives in the SAME file as KModuleNormalizer itself (not inside DifferentialEquivalenceTest) — keeps DifferentialEquivalenceTest's own test count at exactly 4, its own acceptance criterion."

requirements-completed: []  # This plan carries requirements: [] per its own frontmatter — EXTRACT-05 bookkeeping (and EXTRACT-01/02/03/06/CPARITY-01) is deferred to this phase's closing plan (20-07), matching 20-01/02/03/04's established per-plan discipline

# Metrics
duration: ~55min
completed: 2026-09-04
---

# Phase 20 Plan 05: Differential-Equivalence Harness (EXTRACT-05) Summary

**One real kotlinc compile, two front-ends (the shipped IR-plugin oracle and the new metadata path), normalized structural equality with a construct-attributed diff — a harness that also caught and fixed three genuine metadata-front-end fidelity bugs (nested-class naming, built-in-classifier diagnostic noise, and a missing implicit type-parameter bound) before Phase 20 ever reaches its rung-3 proof.**

## Performance

- **Duration:** ~55 min
- **Started:** 2026-09-04T17:15:02Z (continuing from 20-04's completion)
- **Completed:** 2026-09-04T17:30:00Z (approx)
- **Tasks:** 2/2 completed
- **Files modified:** 6 (2 created, 4 modified)

## Accomplishments
- **`KModuleNormalizer`** makes two independently-extracted `KModule` trees comparable by plain `data class`
  equality: zeroes `KSourceLocation.line` (the ONE Audit-1 expected-divergent field) on every location-bearing
  declaration, and sorts every list whose order is NOT semantic (files, classes, functions, properties,
  typealiases, superInterfaces, nested, secondaryConstructors) while deliberately leaving
  `primaryConstructorParams`/`valueParameters`/`typeParameters`/`enumEntries` untouched (their order IS
  semantic). Its `describe(...)` walks both normalized trees POSITIONALLY and names the exact
  file/class/member/field that diverged — proven by its own 3 self-tests (idempotence, order-invariance,
  line-invariance with zero reported divergence) plus the differential test's own falsifiability control.
- **`DifferentialEquivalenceTest`** (`kettle-compiler-plugin/src/test`, never `kettle-metadata-frontend` —
  `checkFrontendPurity` forbids kctfork there) compiles all five core-fixture `.kt` files ONCE via
  `KettleCompilation.compileFiles`, takes the IR-plugin's own extracted `KModule` as the oracle, and points
  `MetadataModuleExtractor.extractFrom` at that SAME compile's `.class` output directory. 4/4 tests green:
  normalized structural equality; zero metadata-path diagnostics on the clean fixture (proving no construct
  was silently skipped); independent per-construct attribution across all five locked rung-3 constructs
  (`Point`, `Greeter`/`EnglishGreeter`, `Crate<out T>`, `Sink<in T>`, `Registry`/`Widget.Companion`, the
  `UtilsA.kt`/`UtilsB.kt` multifile facade); and a falsifiability control proving a single perturbed field
  (a renamed function) surfaces as exactly one named divergence line, not a vacuous always-pass harness.
- **Three genuine metadata-front-end bugs found and fixed** (all inside `kettle-metadata-frontend/src/main`,
  zero changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`):
  1. `MetadataClassExtractor`'s nested-class `KClassDecl.simpleName` carried the dot-qualified metadata tail
     (`"Widget.Companion"`) instead of the bare relative name (`"Companion"`) `IrModuleExtractor` uses for a
     DECLARATION's own name — fixed with `tail.substringAfterLast('.')`, confirmed against IR's own
     asymmetric convention (a declaration's `simpleName` is bare; a *reference*'s `KTypeRef.simpleName`
     correctly stays dot-qualified, deliberately left untouched).
  2. `MetadataTypeMapper.classifierRef` unconditionally resolved EVERY classifier through `ClasspathIndex`,
     and Kotlin's own built-in/magic types (`Any`, `Int`, `Long`, `String`, `CharSequence`, `Comparable`,
     `Number`, `Throwable`, `Array`, `Enum`, `Annotation`, the collection interfaces, the primitive array
     types) have NO physical `.class` file in any real jar (MEASURED: `unzip -l` against the real
     `kotlin-stdlib-2.4.0.jar` — zero matches for all 34 names checked, only `kotlin/Unit.class` and the
     unsigned-integer value classes resolve normally) — every ordinary type reference was flooding the
     diagnostics list. Fixed with a small, cited `KOTLIN_BUILTIN_CLASSIFIERS` set that skips both the resolve
     call and the diagnostic for these names only; a genuinely unresolved classifier is still diagnosed
     exactly as before.
  3. `MetadataTypeMapper.toKTypeParam`'s `upperBounds` was empty for an unbounded type parameter
     (`Crate<out T>`/`Sink<in T>`), while IR's `IrTypeParameter.superTypes` always carries an explicit
     `kotlin.Any?` bound (a real Fir2Ir fact `IrModuleExtractor` merely reads verbatim) — fixed by
     synthesizing the same implicit, NULLABLE `kotlin.Any?` bound when metadata's own list is empty,
     matching Kotlin's own "default upper bound is `Any?`" language rule (measured directly against the IR
     oracle — a first `isNullable = false` attempt still failed the differential test).
- Updated 3 pre-existing 20-04 tests whose expected values had encoded the first two bugs' wrong behavior.

## Task Commits

Each task was committed atomically:

1. **Task 1: KModuleNormalizer — deterministic ordering + Audit-1 divergence normalization** - `b80df01` (test, RED) / `11176f1` (feat, GREEN)
2. **Task 2: DifferentialEquivalenceTest — one compile, two front-ends, per-construct diff (EXTRACT-05)** - `1ab0ef9` (feat — includes the 3 front-end bug fixes it required)

**Plan metadata:** (this commit) `docs(20-05): complete differential-equivalence harness plan`

## Files Created/Modified
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt` - `KModuleNormalizer` object (`normalize`/`describe`) + its own `KModuleNormalizerTest` (3 self-tests)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt` - the EXTRACT-05 harness, 4 tests
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - `splitClassName` fixed to return a bare relative `simpleName` for a declaration
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - `KOTLIN_BUILTIN_CLASSIFIERS` set + `classifierRef`'s resolve/diagnostic skip + `toKTypeParam`'s implicit `kotlin.Any?` synthesis
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt` - 2 assertions updated to the now-correct (IR-parity-confirmed) expected values
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt` - 1 assertion updated to the now-correct expected value

## Decisions Made
See `key-decisions` in the frontmatter for the full reasoning behind each of the three bug fixes, the
positional (zip-based) `describe(...)` diffing choice, and keeping `KModuleNormalizerTest` in the same file
as `KModuleNormalizer` itself.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] `MetadataClassExtractor`'s nested-class `simpleName` was dot-qualified instead of bare**
- **Found during:** Task 2, Test 1 (the headline structural-equality test) — first real run against production code.
- **Issue:** `Widget.Companion`'s own `KClassDecl.simpleName` was `"Widget.Companion"`, not `"Companion"`.
- **Fix:** `MetadataClassExtractor`'s private `splitClassName` now takes `tail.substringAfterLast('.')`.
- **Files modified:** `MetadataClassExtractor.kt`, `MetadataClassExtractionTest.kt`, `MetadataModuleExtractionTest.kt`
- **Verification:** `DifferentialEquivalenceTest`'s Test 1/3 green; `kettle-metadata-frontend:test` green.
- **Committed in:** `1ab0ef9` (Task 2 commit)

**2. [Rule 1 - Bug] Kotlin built-in classifiers flooded the diagnostics list**
- **Found during:** Task 2, Test 2 (zero-diagnostics proof) — first real run.
- **Issue:** every reference to `kotlin.Any`/`Int`/`String`/etc. produced an "unresolved classifier" diagnostic, since these compiler built-ins have no physical `.class` file anywhere.
- **Fix:** `MetadataTypeMapperImpl`'s new `KOTLIN_BUILTIN_CLASSIFIERS` set, cited and measured via `unzip -l`.
- **Files modified:** `MetadataTypeMapper.kt`
- **Verification:** `DifferentialEquivalenceTest`'s Test 2 green; `kettle-metadata-frontend:test` green.
- **Committed in:** `1ab0ef9` (Task 2 commit)

**3. [Rule 1 - Bug] Type-parameter implicit `kotlin.Any?` upper bound missing at the metadata level**
- **Found during:** Task 2, Test 1 — first real run.
- **Issue:** `Crate<out T>`/`Sink<in T>`'s `T` had `upperBounds = []` at the metadata level vs IR's `[kotlin.Any?]`.
- **Fix:** `MetadataTypeMapper.toKTypeParam` synthesizes the same nullable `kotlin.Any?` bound when metadata's own list is empty.
- **Files modified:** `MetadataTypeMapper.kt`, `MetadataClassExtractionTest.kt`
- **Verification:** `DifferentialEquivalenceTest`'s Test 1/3 green; `kettle-metadata-frontend:test` green.
- **Committed in:** `1ab0ef9` (Task 2 commit)

---

**Total deviations:** 3 auto-fixed (all Rule 1 — genuine metadata-front-end bugs the differential test was
explicitly built to catch, per the plan's own text: "this is where a metadata-path fidelity bug is caught
cheaply, BEFORE the expensive rung-3 both-legs proof"). All three fixes are confined to
`kettle-metadata-frontend/src/main`; `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` are
byte-unchanged (`git status --porcelain` confirmed empty for all three).
**Impact on plan:** No scope creep — exactly the class of divergence the plan anticipated and instructed how
to handle ("the single most likely first failure is the implicit-kotlin.Any supertype rule ... fix it in
kettle-metadata-frontend").

## Issues Encountered
None beyond the three deviations above (which are the point of this plan, not incidental issues).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- The differential-equivalence harness (`KModuleNormalizer` + `DifferentialEquivalenceTest`) is complete,
  green, and reusable UNCHANGED by Phases 21-24 for every new construct they add — exactly the plan's stated
  goal ("the pattern every later v0.3 phase reuses").
- The metadata front-end's extraction logic (20-03/20-04) is now confirmed IR-parity-correct for all five
  locked rung-3 constructs, not merely internally self-consistent — the three bugs this plan caught would
  otherwise have surfaced much more expensively during 20-06's rung-3 proof (a real Scala 3 consumer +ivm
  execution) or, worse, silently in a later phase's construct.
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.DifferentialEquivalenceTest" --tests "dev.kettle.plugin.IrModuleExtractorTest" --rerun` green; `:kettle-metadata-frontend:test`, `:kettle-metadata-frontend:checkFrontendPurity`, `:kettle-model:checkModelPurity` all green.
  `git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'` and `.planning/REQUIREMENTS.md` both confirmed empty.
- No blockers identified. Next: `20-06-PLAN.md` (rung-3 both-legs proof).

---
*Phase: 20-core-v1-0-surface-parity-from-a-plain-jar*
*Completed: 2026-09-04*

## Self-Check: PASSED

All 5 created/key-modified files (`KModuleNormalizer.kt`, `DifferentialEquivalenceTest.kt`,
`MetadataClassExtractor.kt`, `MetadataTypeMapper.kt`, this SUMMARY.md) confirmed present on disk. All 3
commit hashes (`b80df01`, `11176f1`, `1ab0ef9`) confirmed present in `git log --oneline --all`.
