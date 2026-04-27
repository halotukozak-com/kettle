# Phase 22: KotlinScalaConversion Typeclass - Context

**Gathered:** 2026-04-27 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Introduce `trait KotlinScalaConversion[Scala, Kotlin]` (with `extension (k: Kotlin) def toScala: Scala` + `extension (s: Scala) def toKotlin: Kotlin`) and a companion that derives `given Conversion[S,K]` + `given Conversion[K,S]` from a single in-scope instance. Migrate all 6 conversion families currently scattered across `runtime/src/main/scala/kotlin/interop/conversions.scala` (Pair, Triple, Function0/1/2, Sequence, IntRange, LongRange) to the typeclass. Existing test suites must continue to pass unchanged — semantic equivalence is the bar, not API compatibility for *internals*.

</domain>

<decisions>
## Implementation Decisions

### Two-plan split

**Plan 22-01 (Wave 1): Typeclass + Pair/Triple proof**
- Define `KotlinScalaConversion` trait + companion in new file `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala`.
- Companion provides `given fromKtScConversion` / `given toKtScConversion` derivations producing `Conversion[K,S]` and `Conversion[S,K]` respectively from a `using KotlinScalaConversion[S,K]`.
- Migrate Pair[A,B] ↔ (A,B) and Triple[A,B,C] ↔ (A,B,C) to typeclass instances. Verify both extension calls AND implicit-conversion call sites still work.
- New `KotlinScalaConversionTest` exercises trait directly: `summon[KotlinScalaConversion[(Int,Int), kotlin.Pair[Integer, Integer]]]` resolves; `(1,2).toKotlin` AND `kotlin.Pair(1,2).toScala` AND `val p: kotlin.Pair[Integer,Integer] = (1,2)` AND `val t: (Int,Int) = kotlin.Pair(1,2)` all compile and produce correct values.
- Existing `KotlinConversionsTest` (Pair/Triple cases) keep passing.
- Requirements: TYPECLASS-01, TYPECLASS-02, TYPECLASS-03, TYPECLASS-04, TYPECLASS-09 partial.

**Plan 22-02 (Wave 2, depends on 22-01): Migrate remaining families + finalize**
- Migrate Function0/1/2 (3 instances; Function1 already has `.toScala`/`.toKotlin` extensions — typeclass replaces those).
- Migrate Sequence ↔ Iterator (preserve standalone `toScalaList` convenience extension as a sibling, not in typeclass — typeclass is symmetric, `toScalaList` is asymmetric).
- Migrate IntRange ↔ Range and LongRange ↔ NumericRange[Long].
- Decide kotlin.Unit ↔ Unit (TYPECLASS-10): Unit is a singleton — typeclass shape adds no value. Keep as standalone givens with a doc comment explaining the exemption. Document in SUMMARY.
- Decide Map.Entry → Tuple2 (asymmetric, no Scala→Kotlin direction). Keep as standalone given + extension. Document.
- All `KotlinConversionsTest` + `KotlinConversionsExtendedTest` + `KotlinFunctionConversionsTest` cases must continue to pass without modification.
- Requirements: TYPECLASS-05, TYPECLASS-06, TYPECLASS-07, TYPECLASS-08, TYPECLASS-09 completion, TYPECLASS-10.

### Trait shape (locked)

```scala
package kotlin.interop

import scala.language.implicitConversions

trait KotlinScalaConversion[Scala, Kotlin]:
  extension (k: Kotlin) def toScala: Scala
  extension (s: Scala) def toKotlin: Kotlin

object KotlinScalaConversion:
  given conversionToScala[S, K](using c: KotlinScalaConversion[S, K]): Conversion[K, S] =
    k => c.toScala(k)

  given conversionToKotlin[S, K](using c: KotlinScalaConversion[S, K]): Conversion[S, K] =
    s => c.toKotlin(s)
```

Each migrated family becomes a `given KotlinScalaConversion[(A, B), kotlin.Pair[A, B]] with` block.

### Risk: implicit ambiguity
- Scala 3 may complain about ambiguous `given Conversion` if both old and new givens coexist during migration. Solution: in each migration commit, REMOVE the old givens + extensions and ADD the typeclass instance simultaneously. Atomic per-family.
- Runtime test suite catches semantic regressions; compile errors catch ambiguity.

### Risk: extension method shadowing
- The typeclass exposes `toScala`/`toKotlin` extensions via `using` resolution. The old standalone `extension (p: kotlin.Pair[A,B]) def toScala` ALSO exposes `toScala`. After migration, only the typeclass-derived extension should be in scope. Removing the old extensions is mandatory.

### Claude's Discretion
- Whether to use `with` syntax or `def`-style for typeclass instances (Scala 3 supports both for `given ... with`).
- Whether to put typeclass instances in the `KotlinScalaConversion` companion (locked-in scope) or in `kotlin.interop.conversions` (current file). Recommend: keep in `conversions.scala` so existing `import kotlin.interop.conversions.{*, given}` keeps working unchanged.
- Function* signatures — Function0 has no `extension (f: () => R)` form for `.toKotlin` because `() => R` is `Function0[R]` and Scala extension on it is fine. Verify that ambiguity with built-in Function* doesn't occur.

</decisions>

<code_context>
## Existing Code Insights

### Files
- `runtime/src/main/scala/kotlin/interop/conversions.scala` — current home of all 6 families. Migration target.
- New file: `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala`.
- Tests: `KotlinConversionsTest`, `KotlinConversionsExtendedTest`, `KotlinFunctionConversionsTest` — must keep green unmodified.
- New: `runtime/src/test/scala/kotlin/interop/KotlinScalaConversionTest.scala`.

### Reusable Assets
- Scala 3 `Conversion` typeclass + `given X using Y` pattern — well-supported.
- Existing file uses `@targetName` annotations — preserve where they prevent JVM signature collisions.

### Established Patterns
- Phase 21 just removed Java collection givens. `import scala.jdk.CollectionConverters.*` still imported for Sequence block.

</code_context>

<specifics>
## Specific Ideas

Migration template per family (Pair example):

```scala
// Before (in conversions.scala):
given [A, B] => Conversion[kotlin.Pair[A, B], (A, B)] = p => (p.getFirst, p.getSecond)
given [A, B] => Conversion[(A, B), kotlin.Pair[A, B]] = t => kotlin.Pair(t._1, t._2)
extension [A, B](p: kotlin.Pair[A, B]) def toScala: (A, B) = (p.getFirst, p.getSecond)
extension [A, B](t: (A, B)) def toKotlin: kotlin.Pair[A, B] = kotlin.Pair(t._1, t._2)

// After (in conversions.scala):
given pairConversion[A, B]: KotlinScalaConversion[(A, B), kotlin.Pair[A, B]] with
  extension (k: kotlin.Pair[A, B]) def toScala: (A, B) = (k.getFirst, k.getSecond)
  extension (s: (A, B)) def toKotlin: kotlin.Pair[A, B] = kotlin.Pair(s._1, s._2)
```

Single declaration → 4 capabilities (toScala, toKotlin, Conversion[K,S], Conversion[S,K]) for free.

</specifics>

<deferred>
## Deferred Ideas

- Auto-derivation for arbitrary case classes — out of scope (out of REQUIREMENTS.md).
- Migrating Map.Entry → Tuple2 to typeclass — asymmetric, no Tuple2→Map.Entry, skip.
- Migrating kotlin.Lazy[T].value extension — not a conversion, separate utility, skip.

</deferred>
