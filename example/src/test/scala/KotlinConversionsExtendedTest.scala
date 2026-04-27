import kotlin.interop.conversions.{*, given}
import kotlin.interop.arrowConversions.{*, given}
import arrow.core.*
import scala.jdk.CollectionConverters.*

class KotlinConversionsExtendedTest extends munit.FunSuite:

  // ── Kotlin collections ↔ Scala collections ─────────────

  test("java.util.List → scala.List implicit") {
    val jList: java.util.List[Int] = java.util.List.of(1, 2, 3)
    val sList: List[Int] = jList.asScala.toList
    assertEquals(sList, List(1, 2, 3))
  }

  test("scala.List → java.util.List implicit") {
    val sList = List(1, 2, 3)
    val jList: java.util.List[Int] = sList.asJava
    assertEquals(jList.size(), 3)
  }

  test("java.util.Set → scala.Set implicit") {
    val jSet: java.util.Set[String] = java.util.Set.of("a", "b")
    val sSet: Set[String] = jSet.asScala.toSet
    assertEquals(sSet, Set("a", "b"))
  }

  test("scala.Set → java.util.Set implicit") {
    val sSet = Set("x", "y")
    val jSet: java.util.Set[String] = sSet.asJava
    assertEquals(jSet.size(), 2)
  }

  test("java.util.Map → scala.Map implicit") {
    val jMap: java.util.Map[String, Int] = java.util.Map.of("a", 1, "b", 2)
    val sMap: Map[String, Int] = jMap.asScala.toMap
    assertEquals(sMap("a"), 1)
    assertEquals(sMap("b"), 2)
  }

  test("scala.Map → java.util.Map implicit") {
    val sMap = Map("x" -> 1)
    val jMap: java.util.Map[String, Int] = sMap.asJava
    assertEquals(jMap.get("x"), 1)
  }

  test("java.util.List .toScala extension") {
    val list = java.util.List.of(1, 2, 3).asScala.toList
    assertEquals(list, List(1, 2, 3))
  }

  test("java.util.Set .toScala extension") {
    val set = java.util.Set.of("a", "b").asScala.toSet
    assertEquals(set, Set("a", "b"))
  }

  test("java.util.Map .toScala extension") {
    val map = java.util.Map.of("k", 42).asScala.toMap
    assertEquals(map("k"), 42)
  }

  // ── LongRange ↔ NumericRange[Long] ─────────────────────

  test("LongRange → NumericRange[Long] implicit") {
    val lr = kotlin.ranges.LongRange(1L, 10L)
    val nr: scala.collection.immutable.NumericRange[Long] = lr
    assertEquals(nr.start, 1L)
    assertEquals(nr.last, 10L)
    assertEquals(nr.size, 10)
  }

  test("NumericRange[Long] → LongRange implicit") {
    val nr = 1L to 5L
    val lr: kotlin.ranges.LongRange = nr
    assertEquals(lr.getStart.longValue, 1L)
    assertEquals(lr.getEndInclusive.longValue, 5L)
  }

  test("LongRange .toScala extension") {
    val lr = kotlin.ranges.LongRange(0L, 4L)
    val nr = lr.toScala
    assertEquals(nr.toList, List(0L, 1L, 2L, 3L, 4L))
  }

  // ── Arrow Either ↔ Scala Either ────────────────────────

  test("Arrow Either.Right → scala.Right implicit") {
    val arrowRight: arrow.core.Either[String, Int] = EitherRight(42)
    val scalaEither: scala.Either[String, Int] = arrowRight
    assertEquals(scalaEither, scala.Right(42))
  }

  test("Arrow Either.Left → scala.Left implicit") {
    val arrowLeft: arrow.core.Either[String, Int] = EitherLeft("err")
    val scalaEither: scala.Either[String, Int] = arrowLeft
    assertEquals(scalaEither, scala.Left("err"))
  }

  test("scala.Right → Arrow Either implicit") {
    val scalaRight: scala.Either[String, Int] = scala.Right(42)
    val arrowEither: arrow.core.Either[String, Int] = scalaRight
    assert(arrowEither.isRight)
    assertEquals(arrowEither.getOrNull, 42)
  }

  test("scala.Left → Arrow Either implicit") {
    val scalaLeft: scala.Either[String, Int] = scala.Left("err")
    val arrowEither: arrow.core.Either[String, Int] = scalaLeft
    assert(arrowEither.isLeft)
    assertEquals(arrowEither.leftOrNull, "err")
  }

  test("Arrow Either .toScalaEither extension") {
    val r: arrow.core.Either[String, Int] = EitherRight(42)
    assertEquals(r.toScalaEither, scala.Right(42))
  }

  test("scala.Either .toArrow extension") {
    val e: scala.Either[String, Int] = scala.Right(42)
    assert(e.toArrow.isRight)
  }

  // ── Arrow Option ↔ Scala Option ────────────────────────

  test("Arrow Some → scala.Some implicit") {
    val arrowOpt: arrow.core.Option[Int] = arrow.core.Option.fromNullable(42)
    val scalaOpt: scala.Option[Int] = arrowOpt
    assertEquals(scalaOpt, scala.Some(42))
  }

  test("Arrow None → scala.None implicit") {
    val arrowOpt: arrow.core.Option[String] = arrow.core.Option.fromNullable[String](null)
    val scalaOpt: scala.Option[String] = arrowOpt
    assertEquals(scalaOpt, scala.None)
  }

  test("scala.Some → Arrow Option implicit") {
    val scalaOpt: scala.Option[String] = scala.Some("hello")
    val arrowOpt: arrow.core.Option[String] = scalaOpt
    assert(arrowOpt.isSome)
  }

  test("scala.None → Arrow Option implicit") {
    val scalaOpt: scala.Option[String] = scala.None
    val arrowOpt: arrow.core.Option[String] = scalaOpt
    assert(arrowOpt.isNone)
  }

  test("Arrow Option .toScalaOption extension") {
    val o: arrow.core.Option[Int] = arrow.core.Option.fromNullable(42)
    assertEquals(o.toScalaOption, scala.Some(42))
  }

  test("scala.Option .toArrow extension") {
    assertEquals(scala.Some(42).toArrow.isSome, true)
    assertEquals((scala.None: scala.Option[Int]).toArrow.isNone, true)
  }

  // ── Iterable conversion ────────────────────────────────

  test("java.lang.Iterable → scala.Iterable implicit") {
    val jIterable: java.lang.Iterable[Int] = java.util.List.of(1, 2, 3)
    val sIterable: Iterable[Int] = jIterable.asScala
    assertEquals(sIterable.toList, List(1, 2, 3))
  }
