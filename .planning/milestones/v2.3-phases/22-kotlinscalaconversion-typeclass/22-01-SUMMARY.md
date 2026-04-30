---
phase: 22-kotlinscalaconversion-typeclass
plan: 01
subsystem: runtime
tags: [scala3, typeclass, given, conversion, kotlin-interop, pair, triple]

requires:
  - phase: 21-collection-givens-removal
    provides: cleaned conversions.scala with legacy Java collection givens removed

provides:
  - KotlinScalaConversion[S, K] trait + companion with Conversion[K,S] + Conversion[S,K] derivations
  - given pairConversion: single typeclass instance replacing 4-way Pair scatter
  - given tripleConversion: single typeclass instance replacing 4-way Triple scatter
  - KotlinScalaConversionTest: 15-test suite covering trait resolution, implicit conversions, extensions, round-trips, negative arity mismatch

affects: [22-02-PLAN.md, Function0/1/2, Sequence, IntRange, LongRange migration]

tech-stack:
  added: []
  patterns:
    - "KotlinScalaConversion typeclass: one given drives toScala + toKotlin extensions + both Conversion directions"
    - "companion export re-export: object conversions exports KotlinScalaConversion.{conversionToScala, conversionToKotlin} so import conversions.given alone is sufficient"
    - "atomic per-family migration: REMOVE old givens + extensions AND ADD typeclass instance in one commit"

key-files:
  created:
    - runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala
    - runtime/src/test/scala/kotlin/interop/KotlinScalaConversionTest.scala
  modified:
    - runtime/src/main/scala/kotlin/interop/conversions.scala

key-decisions:
  - "Re-export companion derivations from object conversions via `export KotlinScalaConversion.{conversionToScala, conversionToKotlin}` so callers need only `import kotlin.interop.conversions.given`"
  - "Generic type parameters in typeclass instances use Scala native types (Int, String, Boolean) not boxed types (Integer); autoboxing happens at JVM level, not in type signatures"
  - "No @targetName annotations on typeclass instances — single given of KotlinScalaConversion type, no JVM signature collision to disambiguate"

patterns-established:
  - "Migration template: remove 2 given Conversion + 2 extension blocks, add 1 given [X]Conversion: KotlinScalaConversion[S, K] with — reuse in 22-02 for Function*/Sequence/Range"
  - "Test pattern: summon[KotlinScalaConversion[S, K]] + implicit ascription + extension + round-trip + negative typeChecks arity mismatch"

requirements-completed:
  - TYPECLASS-01
  - TYPECLASS-02
  - TYPECLASS-03
  - TYPECLASS-04
  - TYPECLASS-09

duration: 6min
completed: 2026-04-27
---

# Phase 22, Plan 01: KotlinScalaConversion Trait + Pair/Triple Migration Summary

**`KotlinScalaConversion[S, K]` trait + companion established; Pair and Triple migrated from legacy 4-way scatter to single typeclass instance each, proven by 15-test suite with summon, implicit conversion, extension, and round-trip assertions**

## Performance

- **Duration:** ~6 min
- **Started:** 2026-04-27T15:47:38Z
- **Completed:** 2026-04-27T15:53:31Z
- **Tasks:** 4 (RED test, trait/companion, Pair migration, Triple migration)
- **Files modified:** 3 (1 created main, 1 created test, 1 modified)

## Accomplishments

- Introduced `trait KotlinScalaConversion[Scala, Kotlin]` with `toScala`/`toKotlin` extension methods and companion `given conversionToScala` + `given conversionToKotlin` Conversion derivations
- Migrated `Pair[A,B] ↔ (A,B)` atomically: removed 2 `given Conversion` + 2 `extension` blocks, replaced with `given pairConversion: KotlinScalaConversion[(A,B), kotlin.Pair[A,B]] with`
- Migrated `Triple[A,B,C] ↔ (A,B,C)` atomically: same swap pattern, single `given tripleConversion` instance
- Added `export KotlinScalaConversion.{conversionToScala, conversionToKotlin}` to `object conversions` so `import kotlin.interop.conversions.given` is the only import callers need — backward compatible with all existing tests
- All 15 new `KotlinScalaConversionTest` pass; all 578 example + 261 plugin + 54 prior runtime tests continue to pass; total runtime = 69 tests

## Test Breakdown

| Suite | Count | Status |
|-------|-------|--------|
| KotlinScalaConversionTest (new) | 15 | pass |
| CollectionGivensRemovalTest | 14 | pass |
| DurationSyntaxTest + others | 40 | pass |
| **runtime total** | **69** | **pass** |
| example total | 578 | pass |
| plugin total | 261 | pass |
| **grand total** | **908** | **pass** |

Prior v2.2 baseline: 839. Phase 21 added 14 (runtime). Phase 22-01 adds 15 more. Total: 908 (exceeds 853 plan target).

## Task Commits

Each task was committed atomically:

1. **Task 1: RED test** — `d9a74bc` (test — failing KotlinScalaConversionTest, confirmed NOT FOUND errors)
2. **Task 2: Trait + companion** — `28d228a` (feat — KotlinScalaConversion.scala, runtime/Compile compile success)
3. **Task 3: Pair migration** — `193ca22` (refactor — pairConversion typeclass instance + test file type corrections + re-export)
4. **Task 4: Triple migration** — `12c9992` (refactor — tripleConversion typeclass instance, all 15 tests GREEN)

## Files Created/Modified

- `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala` — new trait + companion with bidirectional Conversion derivations
- `runtime/src/test/scala/kotlin/interop/KotlinScalaConversionTest.scala` — 15-test suite: summon resolution, implicit conversions (both directions), extension methods, round-trips, arity-mismatch negative
- `runtime/src/main/scala/kotlin/interop/conversions.scala` — Pair + Triple migrated; `export KotlinScalaConversion.{...}` added for backward-compatible import

## Still-Legacy Families (22-02 migrates)

The following 4 families remain in the legacy 4-way scatter and are untouched in this plan:
- `Function0[R]` / `Function1[A,R]` / `Function2[A,B,R]` (3 families)
- `Sequence[T] ↔ Iterator[T]`
- `IntRange ↔ Range`
- `LongRange ↔ NumericRange[Long]`

Intentionally exempted (not typeclass candidates):
- `kotlin.Unit ↔ scala.Unit` — singleton degenerate case, standalone givens are clearer
- `Map.Entry → Tuple2` — asymmetric (no Tuple2→Map.Entry direction), standalone given + extension kept

## Decisions Made

**Re-export from object conversions:** The companion derivations (`conversionToScala`, `conversionToKotlin`) live in `object KotlinScalaConversion`. Scala 3's implicit scope does not automatically include the companion of a typeclass when searching for `Conversion[S, K]` — it only searches companions of types that appear in `Conversion`'s type arguments (S and K). To keep all existing callers working with just `import kotlin.interop.conversions.given`, we `export KotlinScalaConversion.{conversionToScala, conversionToKotlin}` from `object conversions`.

**Generic type parameters use Scala native types:** `pairConversion[A, B]: KotlinScalaConversion[(A, B), kotlin.Pair[A, B]]` — the A and B are Scala types (Int, String, etc.). JVM autoboxing happens transparently. Test assertions use Scala `Int` not `java.lang.Integer` in type signatures.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Test file used `java.lang.Integer` in type ascriptions incompatible with generic `pairConversion[Int, Int]`**
- **Found during:** Task 3 (Pair migration) — first test compile run
- **Issue:** Test wrote `val p: kotlin.Pair[Integer, Integer] = (1, 2)` and `(1, 2).toKotlin: kotlin.Pair[Integer, Integer]`. The `pairConversion[A, B]` instance produces `kotlin.Pair[Int, Int]` when A=Int, B=Int; Scala does not unify `Int` with `java.lang.Integer` at compile-time in generic position. 3 type errors.
- **Fix:** Changed test assertions to use `kotlin.Pair[Int, Int]` (or unparameterized `kotlin.Pair(1, 2)` where inference suffices) and `assertEquals(p.getFirst, 1)` without `.intValue` coercion.
- **Files modified:** `runtime/src/test/scala/kotlin/interop/KotlinScalaConversionTest.scala`
- **Verification:** All 15 tests compile and pass
- **Committed in:** 193ca22 (Task 3 commit)

**2. [Rule 2 - Missing Critical] Companion Conversion derivations not in scope for callers using only `import conversions.given`**
- **Found during:** Task 3 (Pair migration) — implicit conversion type mismatch `val p: kotlin.Pair[Int, Int] = (1, 2)` failed
- **Issue:** `given conversionToKotlin` lives in `object KotlinScalaConversion` companion. When caller writes `import kotlin.interop.conversions.given`, Scala 3 doesn't scan `KotlinScalaConversion`'s companion for `Conversion[S, K]` because `KotlinScalaConversion` doesn't appear in the type `Conversion[S, K]` itself.
- **Fix:** Added `export KotlinScalaConversion.{conversionToScala, conversionToKotlin}` to `object conversions` so the derivations are part of `conversions`' given scope.
- **Files modified:** `runtime/src/main/scala/kotlin/interop/conversions.scala`
- **Verification:** `KotlinConversionsTest` (22 tests), `KotlinConversionsExtendedTest` (25 tests), `KotlinFunctionConversionsTest` (8 tests) all pass without modification.
- **Committed in:** 193ca22 (Task 3 commit)

---

**Total deviations:** 2 auto-fixed (1 type-signature bug in test, 1 missing critical implicit scope re-export)
**Impact on plan:** Both fixes necessary for correctness. No scope creep. The re-export pattern is now the established convention for 22-02.

## Issues Encountered

None beyond the auto-fixed deviations above.

## Next Phase Readiness

- 22-02 can now follow the exact migration template established here: one `given [X]Conversion: KotlinScalaConversion[S, K] with` block replaces 2 given Conversion + 2 extension blocks per family
- The `export KotlinScalaConversion.{...}` re-export in `object conversions` is already in place — no additional changes needed for the remaining 4 families
- Function1 has existing `toKotlin`/`toScala` extensions that must be removed when migrating (same as Pair/Triple pattern)
- Sequence, IntRange, LongRange retain `@targetName` on their legacy givens — check if these are still needed after typeclass migration (disambiguation may no longer apply once the 2 old givens are removed)

---

## Self-Check: PASSED

| Item | Status |
|------|--------|
| `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala` exists | FOUND |
| `runtime/src/test/scala/kotlin/interop/KotlinScalaConversionTest.scala` exists | FOUND |
| `.planning/phases/22-kotlinscalaconversion-typeclass/22-01-SUMMARY.md` exists | FOUND |
| Commit d9a74bc (RED test) | FOUND |
| Commit 28d228a (trait + companion) | FOUND |
| Commit 193ca22 (Pair migration) | FOUND |
| Commit 12c9992 (Triple migration) | FOUND |

*Phase: 22-kotlinscalaconversion-typeclass*
*Completed: 2026-04-27*
