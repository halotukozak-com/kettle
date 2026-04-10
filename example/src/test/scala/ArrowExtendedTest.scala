import arrow.core._ktInterop.*
import arrow.core.*
import arrow.core.raise.*
import scala.jdk.CollectionConverters.*

class ArrowExtendedTest extends munit.FunSuite:

  // ── Raise DSL builders ─────────────────────────────────────

  test("either nested bind") {
    val inner: Either[String, Int] = either[String, Int] {
      21
    }
    val outer: Either[String, Int] = either[String, Int] {
      val x = summon[Raise[String]].bind(inner)
      x * 2
    }
    assert(outer.isRight)
    assertEquals(outer.getOrNull, 42)
  }

  test("nullable returns non-null") {
    val result = nullable[String] {
      "hello"
    }
    assertEquals(result, "hello")
  }

  test("option builder success") {
    val o = option[Int] {
      42
    }
    assert(o.isSome)
  }

  // ── Arrow collection extensions ────────────────────────────

  private def jList[T](items: T*): java.util.List[T] = java.util.ArrayList(java.util.List.of(items *))

  test("Iterable.firstOrNone") {
    val some = jList(1, 2, 3).firstOrNone()
    assert(some.isSome)
    assertEquals(some.getOrNull, 1)

    val none = jList[Int]().firstOrNone()
    assert(none.isNone)
  }

  test("Iterable.lastOrNone") {
    val some = jList(1, 2, 3).lastOrNone()
    assertEquals(some.getOrNull, 3)
  }

  test("Iterable.singleOrNone") {
    val some = jList(42).singleOrNone()
    assertEquals(some.getOrNull, 42)

    val none = jList(1, 2).singleOrNone()
    assert(none.isNone)
  }

  test("Iterable.elementAtOrNone") {
    val some = jList(10, 20, 30).elementAtOrNone(1)
    assertEquals(some.getOrNull, 20)

    val none = jList(1).elementAtOrNone(5)
    assert(none.isNone)
  }

  test("Iterable.tail") {
    val result = jList(1, 2, 3, 4).tail()
    assertEquals(result.asScala.toList, List(2, 3, 4))
  }

  test("Iterable.split returns non-null for non-empty") {
    val result = jList("a", "b", "c").split()
    assert(result != null)
    // split returns Pair<List<T>, T> - decomposed list
  }

  test("Iterable.interleave") {
    val a = jList(1, 3, 5)
    val b = jList(2, 4, 6)
    val result = a.interleave(b)
    assertEquals(result.asScala.toList, List(1, 2, 3, 4, 5, 6))
  }

  test("Iterable.align") {
    val a = jList(1, 2, 3)
    val b = jList("a", "b")
    val aligned = a.align(b)
    assertEquals(aligned.size(), 3)
    assert(aligned.get(0).isBoth)
    assert(aligned.get(2).isLeft)
  }

  test("Iterable.separateEither") {
    val list: java.util.List[Either[String, Integer]] = java.util.ArrayList()
    list.add(EitherRight[String, Integer](1))
    list.add(EitherLeft[String, Integer]("err"))
    list.add(EitherRight[String, Integer](2))
    val result = list.separateEither()
    assertEquals(result.getFirst.asScala.toList, List("err"))
  }

  // ── Arrow type constructors ────────────────────────────────

  test("Any.some wraps in Option") {
    val opt = (42: Integer).some()
    assert(opt.isSome)
  }

  test("String.escaped") {
    val result = "hello\nworld".escaped()
    assert(result.contains("\\n"))
  }

  // ── Arrow Pair/Triple extensions ───────────────────────────

  test("Pair.bothIor creates Ior.Both") {
    val pair = kotlin.Pair("warning", 42)
    val ior = pair.bothIor()
    assert(ior.isBoth)
  }

  test("Pair + C creates Triple") {
    val pair = kotlin.Pair(1, 2)
    val triple = pair.plus(3)
    assertEquals(triple.getFirst, 1)
    assertEquals(triple.getThird, 3)
  }

  // ── Arrow Map extensions ───────────────────────────────────

  test("Map.getOrNone") {
    val map = java.util.Map.of("a", 1, "b", 2)
    val some = map.getOrNone("a")
    assert(some.isSome)
    val none = map.getOrNone("missing")
    assert(none.isNone)
  }

  // ── Factory methods ────────────────────────────────────────

  test("EitherRight factory") {
    val e: Either[String, Int] = EitherRight(42)
    assert(e.isRight)
    assertEquals(e.getOrNull, 42)
  }

  test("EitherLeft factory") {
    val e: Either[String, Int] = EitherLeft("err")
    assert(e.isLeft)
    assertEquals(e.leftOrNull, "err")
  }

  test("IorRight factory") {
    val i: Ior[String, Int] = IorRight(42)
    assert(i.isRight)
  }

  test("IorLeft factory") {
    val i: Ior[String, Int] = IorLeft("warning")
    assert(i.isLeft)
  }
