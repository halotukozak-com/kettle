---
phase: 16-generic-constructor-type-inference-f-bounds
plan: 03
subsystem: kotlin-to-scala3-mapper
tags: [bounds-02, f-bounds, unsupported-construct-registry, arrow-coverage-ratchet, kotlin-scala3-bridge]

# Dependency graph
requires:
  - phase: 16-02
    provides: "primaryConstructor pickled like a generic method (GENINFER-02); incidentally stopped class-level f-bound emit from THROWING, but did not make it consumer-usable"
  - phase: 16-01
    provides: "16-PROTOTYPE-FINDINGS.md root cause: classLevelTypeParam writes the tree-position APPLIEDtpt (162) tag for ANY class-level APPLIED upper bound, where real scalac's class-level TYPEBOUNDS hi-slot expects the semantic APPLIEDtype (161) tag -- scala.MatchError: 162 at unpickle time; user decision (2026-09-03) to refuse-and-defer-to-v2 rather than fix the tag now"
  - phase: 15-02
    provides: "Problem B (15-02-SUMMARY.md): JvmErasure erases a bounded method type-param to Object in the module-facade forwarder, mismatching kotlinc's real bound-erased method -- runtimeBacking.skipped"
provides:
  - "KotlinToScala3Mapper.mapTypeParam's ownerIsClass guard: refuses a class/trait/enum-class-level type parameter with ANY applied upper bound (CLASS_LEVEL_APPLIED_FBOUND), before it ever reaches the emitter's broken classLevelTypeParam tag path"
  - "KotlinToScala3Mapper.mapTypeParam's ownerIsMethod guard: refuses a method/function-level type parameter whose own upper bound transitively self-references (FBOUNDED_METHOD_TYPE_PARAMETER), matching Phase 15's measured Problem B"
  - "FBoundAcceptanceTest.kt: rung-3 proof both refusals fire with a located diagnostic, the module still compiles, and an unrelated sibling declaration still emits"
  - "ARROW-COVERAGE-BASELINE.md updated for the resulting deliberate warning-count rise (128 -> 132) against real vendored Arrow"
affects: [16-04, 18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "mapTypeParam now takes two owner-kind flags (ownerIsClass, ownerIsMethod, both default false) so the SAME shared bound-mapping function can host two structurally different refuse guards without duplicating the unrepresentable-bound filter or the BOUNDS-01 intersection-bound logic."
    - "boundReferencesTypeParam: a small recursive helper (KTypeRef.typeArguments walk) that distinguishes a genuine self-reference (T : Comparable<T>) from a sibling-typed bound (U : V) -- the discriminator that keeps Arrow's Atomic.update <V, U: V, R> unaffected."

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md

key-decisions:
  - "Class-level applied f-bounds are REFUSED, not shipped (user decision 2026-09-03, mirrors BOUNDS-01/Phase 15). classLevelTypeParam itself is untouched -- the APPLIEDtpt/APPLIEDtype tag fix is deferred to v2."
  - "The class-level guard was applied at BOTH class-shaped mapTypeParam call sites (mapClassDef AND mapEnumClass), not only the class one the plan's <interfaces> section named -- a generic enum class with an applied upper bound would hit the identical classLevelTypeParam tag bug, so leaving that call site unguarded would have been a latent, un-tested gap. No enum-level applied-f-bound fixture exists in real Kotlin source today, so this is a defensive extension, not something separately proven end-to-end here."
  - "Method-level self-referential f-bounds are REFUSED, not shipped. Measured first with NO production change (the plan's own required step): fun <T : Comparable<T>> maxOf hits Phase 15's own Problem B (runtimeBacking.skipped lists MaxOf; a real Scala consumer's call also fails to typecheck against the emitted bound) -- the identical failure mode Phase 15 already found for the multi-bound self-referential case. JvmErasure is untouched; the fix is deferred to v2."
  - "The self-reference detector (boundReferencesTypeParam) only refuses when the type parameter's OWN name appears, transitively, inside one of its own upper bounds' type arguments -- a sibling-typed bound (Arrow's Atomic.update <V, U: V, R>, where U's bound is V, not U) is structurally distinct and is NOT caught. Verified against real Arrow, not just the synthetic fixture."
  - "ARROW-COVERAGE-BASELINE.md's ratchet (`arrow coverage does not regress`) needed a deliberate update, not a code fix: real vendored Arrow declares 9 genuine self-referential method-level f-bounds (Either/Ior/Iterable/Option.compareTo -- 4 previously-silent gaps, now correctly refused; NonEmptyList.compareTo/minBy/maxBy/min/max -- 5 declarations that were ALREADY refused before this guard, under @JvmInline value class, now re-categorized to fire earlier and more precisely). Net unsupportedCount rise: 128 -> 132 (+4), matching the FUTURE-01/FUTURE-05 precedent already documented in that file."
  - "FBoundGroundTruthTest's 16-01 throw-pin test is DELETED, not converted -- that test class calls Scala3TastyEmitter directly over a hand-built Scala3SourceUnit, with no access to KotlinToScala3Mapper.mapTypeParam (the layer this plan's guards live in). FBoundAcceptanceTest.kt (real Kotlin source through the real mapper) is now the sole owner of proving the class-level refusal."
  - "The plan's own suggestion to shell out to `git status --porcelain` from inside a JUnit test (Task 1, Step 3, test 3) was NOT implemented literally -- fragile (working-directory dependence, no existing precedent in this codebase) for no additional coverage beyond what the plan's own <verify>/<verification> shell-level checks already assert more reliably. The test instead asserts the OBSERVABLE behavior (no warning for the plain-trait shape, sibling TASTY still emits) and documents the byte-unmoved confirmation as the shell-level job it already is."

requirements-completed: []  # 16-03 carries NO requirement IDs; 16-04 owns BOUNDS-02's final documentation.

# Metrics
duration: ~75min
completed: 2026-09-03
---

# Phase 16 Plan 03: BOUNDS-02 (class-level + method-level f-bounds) Summary

**Both class-level and method-level self-referential/applied f-bounds are REFUSED with a located `UnsupportedConstruct` diagnostic (deferred to v2), not shipped — `KotlinToScala3Mapper.mapTypeParam` gained two owner-kind-scoped guards (`CLASS_LEVEL_APPLIED_FBOUND`, `FBOUNDED_METHOD_TYPE_PARAMETER`) that fire before Kettle ever emits a shape a real scalac consumer would reject or silently mis-call at runtime.**

## Performance

- **Duration:** ~75 min (2 tasks, both `type="auto"`)
- **Tasks:** 2
- **Files modified:** 4 (1 new test, 3 modified: 1 production `kettle-mapper`, 1 production `kettle-model`, 1 test `kettle-tasty-emitter`, 1 fixture doc `kettle-compiler-plugin` test resources)

## Accomplishments

- **Class-level applied f-bounds refused (Task 1).** `class Sorter<T : Comparable<T>>` and
  `class Ranked<T> where T : Comparable<T>, T : java.io.Serializable` (an applied f-bound component inside a
  multi-bound clause) are both refused with a single located `CLASS_LEVEL_APPLIED_FBOUND` diagnostic naming
  the class + source line, via a new `mapTypeParam(..., ownerIsClass = true)` guard that fires whenever ANY
  mapped upper bound `isApplied`. Applied at both class-shaped call sites (`mapClassDef` — classes and
  traits — and `mapEnumClass`), not only the one the plan's own `<interfaces>` section named, since a generic
  enum class would hit the identical `classLevelTypeParam` tag bug (see Decisions).
- **Phase 15's plain-trait class-level multi-bound shape is unaffected.** A new `PlainMultiBound<T> where
  T : Named, T : Aged` (two plain, non-applied traits) fixture is NOT refused — proven both in
  `FBoundAcceptanceTest` (mapper layer, real Kotlin) and by re-running `IntersectionBoundGroundTruthTest` /
  `IntersectionBoundShapeAcceptanceTest` (emitter layer, hand-built IR — a structurally different layer this
  plan's guard cannot reach) — both green, byte-unmoved (`git status --porcelain` on both files: empty).
- **`FBoundGroundTruthTest`'s 16-01 throw-pin test retired.** Deleted (not converted) — it operates below the
  mapper and has no access to the guard's layer; `FBoundAcceptanceTest.kt` is the new sole owner of proving
  the class-level refusal. `FBoundGroundTruthTest` keeps its two native-shape/native-execution measurement
  tests unchanged.
- **Method-level self-referential f-bounds refused (Task 2).** Measured FIRST with zero production change
  (a PROBE test, later replaced): `fun <T : Comparable<T>> maxOf(a: T, b: T): T` hits Phase 15's own Problem
  B — `out.attribution.runtimeBacking.skipped` listed `MaxOf.maxOf` verbatim
  (`"kettle/sample/MaxOf$.maxOf expected kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but that host declares under 'maxOf': [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]"`),
  and a real Scala consumer's `maxOf[Int](3, 7)` independently failed to typecheck against the emitted bound.
  Branch B confirmed → refused, not shipped. A new `mapTypeParam(..., ownerIsMethod = true)` guard plus a
  `boundReferencesTypeParam` recursive helper detects a type parameter whose own upper bound transitively
  references itself and refuses it with a located `FBOUNDED_METHOD_TYPE_PARAMETER` diagnostic.
  `JvmErasure` was NOT touched.
- **Sibling-typed bounds unaffected.** `ArrowExtensionFunctionAcceptanceTest` (which exercises Arrow's
  `Atomic.update <V, U: V, R>`, a sibling-typed, non-self-referential bound) stays green — the detector only
  matches when the parameter's OWN name appears inside its own bound's type arguments.
- **Arrow coverage ratchet updated deliberately, not silently.** Real vendored Arrow surfaces 9 genuine
  self-referential method-level f-bounds: `Either.compareTo`, `Ior.compareTo`, `Iterable.compareTo`,
  `Option.compareTo` (4 previously-silent gaps, now correctly refused for the first time) plus
  `NonEmptyList.compareTo`/`.minBy`/`.maxBy`/`.min`/`.max` (5 declarations that were ALREADY refused before
  this guard, under `@JvmInline value class` — `NonEmptyList` is itself a value class; this guard now fires
  earlier and more precisely for those same 5). Net: `@JvmInline value class` drops 111 → 106, a new
  `f-bounded method type parameter` row appears at 9, for a net `unsupportedCount` rise of 128 → 132.
  `ARROW-COVERAGE-BASELINE.md` updated with a dedicated dated note (matching the FUTURE-01/FUTURE-05
  precedent already in that file); `ArrowModuleCompileSmokeTest > arrow coverage does not regress` re-run
  green against the updated baseline.

## Task Commits

Each task was committed atomically:

1. **Task 1: Refuse class-level applied f-bounds with a located diagnostic** — `cd97b79` (feat)
2. **Task 2: Resolve the method-level f-bound fork — ship it, or refuse it with a located diagnostic** —
   `88e579c` (feat)

_Both tasks are `type="auto"` (no `tdd="true"`); Task 2's own "measure first, no production change" step is
the plan's built-in equivalent of a RED gate — the probe test observed Branch B (refuse) before any guard
code existed._

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` (new) — rung-3 proof for
  both refusals: `Sorter`/`Ranked` class-level refusal + `Plain` sibling still emits; `PlainMultiBound`
  (Phase-15-shaped plain multi-bound) unaffected; `MaxOf.maxOf` method-level refusal + genuinely absent from
  emitted TASTY (not merely warned about).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapTypeParam` gained
  `ownerIsClass`/`ownerIsMethod` parameters and two refuse guards; new `boundReferencesTypeParam` private
  helper; `KTypeRef` import added; the two class-shaped call sites (`mapEnumClass` ~:382, `mapClassDef`
  ~:632) now pass `ownerIsClass = true`; the function/method call site (`mapFunction` ~:1139) now passes
  `ownerIsMethod = true`.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — two new
  `UnsupportedConstruct` entries: `CLASS_LEVEL_APPLIED_FBOUND` and `FBOUNDED_METHOD_TYPE_PARAMETER`, both
  tracked as `"BOUNDS-02 residual (v2)"`, each with a KDoc-on-constant explaining its exact root cause.
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/FBoundGroundTruthTest.kt` — class KDoc rewritten;
  the inverted 16-01 throw-pin test and its now-unused `sorterUnit()` fixture deleted; the two native-shape
  measurement tests (native tag sequence, native execution `== 5`) unchanged.
- `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md` — `unsupportedCount` 128 →
  132; `@JvmInline value class` 111 → 106; two new rows (`class-level applied type-parameter bound`: 0,
  `f-bounded method type parameter`: 9); a dated note explaining the deliberate rise with the exact 9
  declarations named.

## Decisions Made

See `key-decisions` in the frontmatter for the full list. Summary:

- Class-level applied f-bounds: **REFUSED, deferred to v2** (user decision 2026-09-03, mirrors BOUNDS-01).
  `classLevelTypeParam` untouched.
- The class-level guard was extended to `mapEnumClass` in addition to `mapClassDef` — a scope decision made
  during execution (Rule 2, missing-critical-functionality reasoning: the identical tag bug applies to any
  class-shaped `TEMPLATE`/`TYPEPARAM`, and leaving one call site unguarded would ship the same broken shape
  for a generic enum class). No enum fixture exercises this end-to-end (no real Kotlin `enum class <T :
  Comparable<T>>` construct was tested), so this is a defensive, not independently rung-3-proven, extension.
- Method-level self-referential f-bounds: **REFUSED, deferred to v2** — measured to hit Phase 15's Problem B
  exactly as the plan anticipated as a possible outcome. `JvmErasure` untouched.
- `ARROW-COVERAGE-BASELINE.md`'s ratchet required a deliberate, documented update (not a code change) — the
  new refusals are correct, intended diagnostics of previously-silent gaps in real Arrow.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - missing critical functionality] Extended the class-level guard to `mapEnumClass`, not only `mapClassDef`**

- **Found during:** Task 1, while re-reading the mapper's 3 `mapTypeParam` call sites to decide which is
  "the class site" (the plan's own `<interfaces>` section instructed confirming this at execution time).
- **Issue:** `mapEnumClass` (line ~382) also builds a `Scala3ClassDef` with class-level `typeParams`, pickled
  through the SAME `classLevelTypeParam` path `mapClassDef` (line ~632) uses. Guarding only `mapClassDef`
  would leave a generic enum class with an applied upper bound (e.g. `enum class Sorter<T :
  Comparable<T>>`) able to slip past the new guard and still emit the broken-for-consumers TASTY shape
  16-01 found — the exact defect this plan exists to prevent.
- **Fix:** Passed `ownerIsClass = true` at BOTH class-shaped call sites (`mapEnumClass` and `mapClassDef`),
  not only the one line the plan's interfaces section named.
- **Files modified:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`
- **Verification:** Full Task 1 `<verify>` command green; no existing enum test regressed
  (`SimpleEnumAcceptanceTest` suite green in the full `./gradlew build --continue` gate).
- **Committed in:** `cd97b79` (Task 1 commit).

**2. [Rule 1 - bug/gap in a false-positive-avoidance requirement] `ARROW-COVERAGE-BASELINE.md`'s ratchet needed updating for a deliberate, correct rise**

- **Found during:** Task 2's full verify command — `ArrowModuleCompileSmokeTest > arrow coverage does not
  regress` FAILED: "unsupported-construct warning count REGRESSED (rose): baseline was 128, now 132."
- **Issue:** The new method-level self-reference guard correctly, newly refuses 4 real Arrow declarations
  (`Either`/`Ior`/`Iterable`/`Option.compareTo`) that were previously silently broken, and re-categorizes 5
  more (`NonEmptyList.compareTo`/`.minBy`/`.maxBy`/`.min`/`.max`, previously counted under `@JvmInline value
  class`) — exactly the kind of "newly-added, correctly diagnosing refusal" the ratchet test's own failure
  message anticipates and instructs the operator to update the baseline for.
- **Fix:** Verified each of the 9 flagged declarations by reading real Arrow source (confirmed genuine
  `<A : Comparable<A>>`-shaped self-references, not a detector false positive), then updated
  `ARROW-COVERAGE-BASELINE.md`'s `unsupportedCount` (128 → 132), its per-construct table, and added a dated
  explanatory note matching the file's own established documentation convention (FUTURE-01/FUTURE-05
  precedent).
- **Files modified:** `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`
- **Verification:** `ArrowModuleCompileSmokeTest` re-run green against the updated baseline; the full Task 2
  `<verify>` command (including the full Arrow suite) green afterward; the full `./gradlew build --continue
  -PscalaTestVersion=3.8.4` gate green.
- **Committed in:** `88e579c` (Task 2 commit — the plan's own `<files_modified>` frontmatter did not name
  this file, since it wasn't yet known the guard would surface a real Arrow regression to triage; committed
  alongside Task 2's production change per the "auto-fix inline, same task" deviation protocol).

---

**Total deviations:** 2 auto-fixed (1 missing-critical-functionality, 1 bug/false-positive-avoidance)
**Impact on plan:** Both were necessary for correctness/completeness of the plan's own stated invariant
("GENERAL to any class-level type parameter with an applied upper bound") and for keeping the Arrow
coverage ratchet meaningful (a silently-stale baseline would have masked a real, intended improvement as a
regression). No scope creep — neither touches `classLevelTypeParam`, `JvmErasure`, or
`Scala3TreePickler.kt`.

## Issues Encountered

- None beyond the two deviations above (which were anticipated, self-contained, and resolved within scope).

## Next Phase Readiness

- **16-04** ticks GENINFER-02 (16-02) and documents BOUNDS-02 as **REFUSED with a located diagnostic,
  deferred to v2, for BOTH the class-level and method-level cases** — NOT a "Validated" tick for either half.
  Per this plan's own `<output>` instruction: class-level is scoped/refused (mirroring how 15-03 documented
  BOUNDS-01's descope); method-level is ALSO refused here (Branch B), so 16-04's BOUNDS-02 text should read
  "refused with a located diagnostic, deferred to v2" uniformly for both levels, not conditionally.
- `classLevelTypeParam`, `JvmErasure`, and 16-02's `Scala3TreePickler.kt` primary-constructor change are all
  untouched — confirmed by `git status --porcelain`/`git diff --stat` on each, both mid-plan (per-task
  acceptance criteria) and in the final whole-plan `<verification>` block.
- `.planning/REQUIREMENTS.md` / `.planning/FEATURE-PARITY.md` are untouched by this plan (no requirement IDs
  ticked) — 16-04 owns that.
- No blockers for 16-04. `git stash list` empty; working tree fully clean after both task commits.

---
*Phase: 16-generic-constructor-type-inference-f-bounds*
*Completed: 2026-09-03*

## Self-Check: PASSED

All claimed files confirmed present on disk; both claimed commits (`cd97b79`, `88e579c`) confirmed present in
`git log --oneline`.
