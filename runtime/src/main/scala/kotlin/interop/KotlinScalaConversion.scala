package kotlin.interop

import scala.language.implicitConversions

/**
 * Phase 22 (TYPECLASS-01, TYPECLASS-02): bidirectional conversion typeclass.
 *
 * A single `given` instance of `KotlinScalaConversion[S, K]` drives all four bridging
 * capabilities for a Scala type `S` and a Kotlin type `K`:
 *
 *   - `(s: S).toKotlin: K`  — extension method
 *   - `(k: K).toScala: S`  — extension method
 *   - implicit `Conversion[S, K]`  — derived in the companion below
 *   - implicit `Conversion[K, S]`  — derived in the companion below
 *
 * Replaces the legacy 4-way scatter (2 `given Conversion[...]` + 2 standalone `extension`
 * blocks per family) in `conversions.scala`. Migration is atomic per family — see
 * `conversions.scala` for the migrated families (Pair, Triple in 22-01; Function*, Sequence,
 * Range in 22-02). `kotlin.Unit` and `Map.Entry` are intentionally exempted (see SUMMARY).
 */
trait KotlinScalaConversion[Scala, Kotlin]:
  extension (k: Kotlin) def toScala: Scala
  extension (s: Scala) def toKotlin: Kotlin

object KotlinScalaConversion:

  /** Derive `Conversion[K, S]` from any in-scope `KotlinScalaConversion[S, K]`. */
  given conversionToScala[S, K](using c: KotlinScalaConversion[S, K]): Conversion[K, S] =
    k => c.toScala(k)

  /** Derive `Conversion[S, K]` from any in-scope `KotlinScalaConversion[S, K]`. */
  given conversionToKotlin[S, K](using c: KotlinScalaConversion[S, K]): Conversion[S, K] =
    s => c.toKotlin(s)
