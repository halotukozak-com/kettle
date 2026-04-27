package kotlin.interop

import scala.annotation.targetName
import scala.language.implicitConversions
import scala.jdk.CollectionConverters.*

object conversions:

  // Re-export companion derivations so `import kotlin.interop.conversions.given` alone
  // provides Conversion[K,S] and Conversion[S,K] for all migrated families.
  export KotlinScalaConversion.{conversionToKotlin, conversionToScala}

  // ── Pair ↔ Tuple2 (KotlinScalaConversion typeclass) ────

  given pairConversion[A, B]: KotlinScalaConversion[(A, B), kotlin.Pair[A, B]] with
    extension (k: kotlin.Pair[A, B]) def toScala: (A, B) = (k.getFirst, k.getSecond)
    extension (s: (A, B)) def toKotlin: kotlin.Pair[A, B] = kotlin.Pair(s._1, s._2)

  // ── Triple ↔ Tuple3 (KotlinScalaConversion typeclass) ──

  given tripleConversion[A, B, C]: KotlinScalaConversion[(A, B, C), kotlin.Triple[A, B, C]] with
    extension (k: kotlin.Triple[A, B, C]) def toScala: (A, B, C) = (k.getFirst, k.getSecond, k.getThird)
    extension (s: (A, B, C)) def toKotlin: kotlin.Triple[A, B, C] = kotlin.Triple(s._1, s._2, s._3)

  // ── kotlin.Unit ↔ scala.Unit (NOT migrated to KotlinScalaConversion — see TYPECLASS-10) ──
  //
  // Rationale: kotlin.Unit is a singleton; its conversion is degenerate and always returns
  // the unique inhabitant. The 4-way scatter (toScala/toKotlin/Conversion[K,S]/Conversion[S,K])
  // a typeclass would expand to is meaningless here — no caller writes
  // `kotlin.Unit.INSTANCE.toScala` because the conversion is unambiguous from context.
  // Keep as standalone givens for clarity; documented exemption per Phase 22 decisions.
  @targetName("unitToKotlinUnit")
  given Conversion[kotlin.Unit, Unit] = _ => ()

  @targetName("kotlinUnitToUnit")
  given Conversion[Unit, kotlin.Unit] = _ => kotlin.Unit.INSTANCE

  // ── Function0/1/2 (KotlinScalaConversion typeclass) ────

  given function0Conversion[R]: KotlinScalaConversion[() => R, kotlin.jvm.functions.Function0[R]] with
    extension (k: kotlin.jvm.functions.Function0[R]) def toScala: () => R = () => k.invoke()
    extension (s: () => R) def toKotlin: kotlin.jvm.functions.Function0[R] = () => s()

  given function1Conversion[A, R]: KotlinScalaConversion[A => R, kotlin.jvm.functions.Function1[A, R]] with
    extension (k: kotlin.jvm.functions.Function1[A, R]) def toScala: A => R = a => k.invoke(a)
    extension (s: A => R) def toKotlin: kotlin.jvm.functions.Function1[A, R] = (a: A) => s(a)

  given function2Conversion[A, B, R]: KotlinScalaConversion[(A, B) => R, kotlin.jvm.functions.Function2[A, B, R]] with
    extension (k: kotlin.jvm.functions.Function2[A, B, R]) def toScala: (A, B) => R = (a, b) => k.invoke(a, b)
    extension (s: (A, B) => R) def toKotlin: kotlin.jvm.functions.Function2[A, B, R] = (a: A, b: B) => s(a, b)

  // ── Kotlin collections ↔ Scala collections ─────────────
  //
  // Java↔Scala collection conversions intentionally OMITTED. Use
  // `scala.jdk.CollectionConverters.*` from the Scala stdlib:
  //
  //   import scala.jdk.CollectionConverters.*
  //   val s: List[Int]               = jList.asScala.toList
  //   val j: java.util.List[Int]     = sList.asJava
  //   val s: Set[T]                  = jSet.asScala.toSet
  //   val j: java.util.Set[T]        = sSet.asJava
  //   val s: Map[K, V]               = jMap.asScala.toMap
  //   val j: java.util.Map[K, V]     = sMap.asJava
  //   val s: Iterable[T]             = jIterable.asScala
  //
  // The kotlin-interop runtime does not duplicate stdlib functionality.
  // Removed in Phase 21 (v2.3, requirements CONV-01, CONV-02, CONV-06).

  // ── Sequence ↔ Iterator (KotlinScalaConversion typeclass) ─

  given sequenceConversion[T]: KotlinScalaConversion[Iterator[T], kotlin.sequences.Sequence[T]] with
    extension (k: kotlin.sequences.Sequence[T]) def toScala: Iterator[T] = k.iterator().asScala
    extension (s: Iterator[T]) def toKotlin: kotlin.sequences.Sequence[T] = () => s.asJava

  // ── IntRange ↔ Range (KotlinScalaConversion typeclass) ──

  given intRangeConversion: KotlinScalaConversion[Range, kotlin.ranges.IntRange] with
    extension (k: kotlin.ranges.IntRange) def toScala: Range = k.getStart.intValue to k.getEndInclusive.intValue
    extension (s: Range) def toKotlin: kotlin.ranges.IntRange = kotlin.ranges.IntRange(s.start, s.last)

  // ── LongRange ↔ NumericRange[Long] (KotlinScalaConversion typeclass) ──

  given longRangeConversion
    : KotlinScalaConversion[scala.collection.immutable.NumericRange[Long], kotlin.ranges.LongRange] with
    extension (k: kotlin.ranges.LongRange)
      def toScala: scala.collection.immutable.NumericRange[Long] = k.getStart.longValue to k.getEndInclusive.longValue
    extension (s: scala.collection.immutable.NumericRange[Long])
      def toKotlin: kotlin.ranges.LongRange = kotlin.ranges.LongRange(s.start, s.last)

  // ── Map.Entry → Tuple2 (NOT migrated to KotlinScalaConversion — see TYPECLASS-10 / 22-CONTEXT deferred) ──
  //
  // Rationale: java.util.Map.Entry → Tuple2 is ASYMMETRIC. There is no Tuple2 → Map.Entry
  // direction in the JDK / Kotlin stdlib (Map.Entry is an interface obtained from a Map, not
  // a constructible value type). KotlinScalaConversion[S, K] is bidirectional by contract;
  // forcing this asymmetric conversion into the typeclass would require a fake reverse
  // direction. Keep as standalone given + extension. Documented exemption per Phase 22.
  given [K, V] => Conversion[java.util.Map.Entry[K, V], (K, V)] = e => (e.getKey, e.getValue)

  // kotlin.Result is an inline class with mangled JVM methods — conversion not practical
  // Arrow conversions are in the separate arrow-interop module (kotlin.interop.arrowConversions)

  // ── Extension methods ──────────────────────────────────

  // toScalaList is asymmetric (no Iterator → List inverse) — kept as standalone sibling
  // of the sequenceConversion typeclass instance above.
  extension [T](seq: kotlin.sequences.Sequence[T]) def toScalaList: List[T] = seq.iterator().asScala.toList

  // Legacy alias — kept because KotlinConversionsTest line 115 uses `.toKotlinRange`.
  // Equivalent to `.toKotlin` via the intRangeConversion typeclass.
  extension (r: Range) def toKotlinRange: kotlin.ranges.IntRange = kotlin.ranges.IntRange(r.start, r.last)

  extension [T](kLazy: kotlin.Lazy[T]) def value: T = kLazy.getValue

  extension [K, V](entry: java.util.Map.Entry[K, V]) def toScala: (K, V) = (entry.getKey, entry.getValue)
