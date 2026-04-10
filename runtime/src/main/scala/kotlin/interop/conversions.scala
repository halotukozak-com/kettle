package kotlin.interop

import scala.annotation.targetName
import scala.language.implicitConversions
import scala.jdk.CollectionConverters.*

object conversions {

  // ── Pair ↔ Tuple2 ───────────────────────────────────────

  given [A, B] => Conversion[kotlin.Pair[A, B], (A, B)] = p => (p.getFirst, p.getSecond)

  given [A, B] => Conversion[(A, B), kotlin.Pair[A, B]] = t => kotlin.Pair(t._1, t._2)

  // ── Triple ↔ Tuple3 ─────────────────────────────────────

  given [A, B, C] => Conversion[kotlin.Triple[A, B, C], (A, B, C)] = t => (t.getFirst, t.getSecond, t.getThird)

  given [A, B, C] => Conversion[(A, B, C), kotlin.Triple[A, B, C]] = t => kotlin.Triple(t._1, t._2, t._3)

  // ── kotlin.Unit ↔ scala.Unit ────────────────────────────
  @targetName("unitToKotlinUnit")
  given Conversion[kotlin.Unit, Unit] = _ => ()

  @targetName("kotlinUnitToUnit")
  given Conversion[Unit, kotlin.Unit] = _ => kotlin.Unit.INSTANCE

  // ── scala.Function → kotlin.jvm.functions.Function ──────

  given [R] => Conversion[() => R, kotlin.jvm.functions.Function0[R]] = f => () => f()

  given [A, R] => Conversion[A => R, kotlin.jvm.functions.Function1[A, R]] = f => (a: A) => f(a)

  given [A, B, R] => Conversion[(A, B) => R, kotlin.jvm.functions.Function2[A, B, R]] = f => (a: A, b: B) => f(a, b)

  // ── kotlin.jvm.functions.Function → scala.Function ──────

  given [R] => Conversion[kotlin.jvm.functions.Function0[R], () => R] = f => () => f.invoke()

  given [A, R] => Conversion[kotlin.jvm.functions.Function1[A, R], A => R] = f => a => f.invoke(a)

  given [A, B, R] => Conversion[kotlin.jvm.functions.Function2[A, B, R], (A, B) => R] = f => (a, b) => f.invoke(a, b)

  // ── Kotlin collections ↔ Scala collections ─────────────
  // Kotlin collections are Java collections on JVM, these provide direct .toScala/.toKotlin

  @targetName("javaListToScala")
  given [T] => Conversion[java.util.List[T], List[T]] = _.asScala.toList

  @targetName("scalaListToJava")
  given [T] => Conversion[List[T], java.util.List[T]] = _.asJava

  @targetName("javaSetToScala")
  given [T] => Conversion[java.util.Set[T], Set[T]] = _.asScala.toSet

  @targetName("scalaSetToJava")
  given [T] => Conversion[Set[T], java.util.Set[T]] = _.asJava

  @targetName("javaMapToScala")
  given [K, V] => Conversion[java.util.Map[K, V], Map[K, V]] = _.asScala.toMap

  @targetName("scalaMapToJava")
  given [K, V] => Conversion[Map[K, V], java.util.Map[K, V]] = _.asJava

  @targetName("javaIterableToScala")
  given [T] => Conversion[java.lang.Iterable[T], Iterable[T]] = _.asScala

  // ── Sequence ↔ Iterator/LazyList ───────────────────────

  @targetName("sequenceToIterator")
  given [T] => Conversion[kotlin.sequences.Sequence[T], Iterator[T]] = seq => seq.iterator().asScala

  @targetName("iteratorToSequence")
  given [T] => Conversion[Iterator[T], kotlin.sequences.Sequence[T]] = it => () => it.asJava

  // ── IntRange ↔ Range ───────────────────────────────────

  @targetName("intRangeToScala")
  given Conversion[kotlin.ranges.IntRange, Range] = r => r.getStart.intValue to r.getEndInclusive.intValue

  @targetName("scalaRangeToIntRange")
  given Conversion[Range, kotlin.ranges.IntRange] = r => kotlin.ranges.IntRange(r.start, r.last)

  // ── LongRange ↔ scala.collection.immutable.NumericRange[Long] ─────────────────────

  @targetName("longRangeToScala")
  given Conversion[kotlin.ranges.LongRange, scala.collection.immutable.NumericRange[Long]] =
    r => r.getStart.longValue to r.getEndInclusive.longValue

  @targetName("scalaRangeToLongRange")
  given Conversion[scala.collection.immutable.NumericRange[Long], kotlin.ranges.LongRange] =
    r => kotlin.ranges.LongRange(r.start, r.last)

  // ── Map.Entry → Tuple2 ────────────────────────────────

  given [K, V] => Conversion[java.util.Map.Entry[K, V], (K, V)] = e => (e.getKey, e.getValue)

  // kotlin.Result is an inline class with mangled JVM methods — conversion not practical
  // Arrow conversions are in the separate arrow-interop module (kotlin.interop.arrowConversions)

  // ── Extension methods ──────────────────────────────────

  extension [A, B](p: kotlin.Pair[A, B])
    def toScala: (A, B) = (p.getFirst, p.getSecond)

  extension [A, B](t: (A, B))
    def toKotlin: kotlin.Pair[A, B] = kotlin.Pair(t._1, t._2)

  extension [A, B, C](t: kotlin.Triple[A, B, C])
    def toScala: (A, B, C) = (t.getFirst, t.getSecond, t.getThird)

  extension [A, B, C](t: (A, B, C))
    def toKotlin: kotlin.Triple[A, B, C] = kotlin.Triple(t._1, t._2, t._3)

  extension [A, R](f: A => R)
    def toKotlin: kotlin.jvm.functions.Function1[A, R] = (a: A) => f(a)

  extension [A, R](f: kotlin.jvm.functions.Function1[A, R])
    def toScala: A => R = a => f.invoke(a)

  extension [T](seq: kotlin.sequences.Sequence[T])
    def toScalaIterator: Iterator[T] = seq.iterator().asScala
    def toScalaList: List[T] = seq.iterator().asScala.toList

  extension (r: kotlin.ranges.IntRange)
    def toScala: Range = r.getStart.intValue to r.getEndInclusive.intValue

  extension (r: Range)
    def toKotlinRange: kotlin.ranges.IntRange = kotlin.ranges.IntRange(r.start, r.last)

  extension (r: kotlin.ranges.LongRange)
    def toScala: scala.collection.immutable.NumericRange[Long] = r.getStart.longValue to r.getEndInclusive.longValue

  extension [T](kLazy: kotlin.Lazy[T])
    def value: T = kLazy.getValue

  extension [K, V](entry: java.util.Map.Entry[K, V])
    def toScala: (K, V) = (entry.getKey, entry.getValue)

  // ── Kotlin collections .toScala ────────────────────────

  extension [T](list: java.util.List[T])
    def toScala: List[T] = list.asScala.toList

  extension [T](set: java.util.Set[T])
    def toScala: Set[T] = set.asScala.toSet

  extension [K, V](map: java.util.Map[K, V])
    def toScala: Map[K, V] = map.asScala.toMap

}
