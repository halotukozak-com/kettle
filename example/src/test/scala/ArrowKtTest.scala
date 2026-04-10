import kotlin.interop.conversions.{*, given}
import kotlin._ktInterop.*
import kotlin.interop.*
import arrow.core.*
// EitherRight(...) and EitherLeft(...) are auto-generated top-level defs in arrow.core
import arrow.core.raise.* // auto-generated: either, nullable, option, etc.

/** Integration tests for Arrow-kt - a popular Kotlin FP library. */
class ArrowKtTest extends munit.FunSuite:

  // ── Either ─────────────────────────────────────────────────

  test("Either.Right creation") {
    val right = Either.Right(42)
    assert(right.isRight)
    assert(!right.isLeft)
    assertEquals(right.getValue, 42)
  }

  test("Either.Left creation") {
    val left = Either.Left("error")
    assert(left.isLeft)
    assert(!left.isRight)
    assertEquals(left.getValue, "error")
  }

  test("Either.getOrNull") {
    val right = Either.Right(42)
    assert(right.getOrNull != null)
    val left = Either.Left("err")
    assert(left.getOrNull == null)
  }

  test("Either.swap") {
    val right = Either.Right(42)
    val swapped = right.swap()
    assert(swapped.isLeft)
  }

  test("Either.map with Kotlin Function1") {
    val right: Either[String, Int] = EitherRight(21)
    val doubler: kotlin.jvm.functions.Function1[Int, Int] = (n: Int) => n * 2
    val mapped = right.map(doubler)
    assert(mapped.isRight)
    assertEquals(mapped.getOrNull, 42)
  }

  test("Either.mapLeft with Kotlin Function1") {
    val left: Either[String, Int] = EitherLeft("err")
    val lengther: kotlin.jvm.functions.Function1[String, Int] = (s: String) => s.length
    val mapped = left.mapLeft(lengther)
    assert(mapped.isLeft)
    assertEquals(mapped.leftOrNull.asInstanceOf[Int], 3)
  }

  test("Either.fold") {
    val right = Either.Right[Int](42)
    val onLeft = (s: Any) => s"left: $s"
    val onRight = (n: Any) => s"right: $n"
    val result = right.fold(onLeft, onRight)
    assertEquals(result, "right: 42")
  }

  test("Either.onRight side effect") {
    var sideEffect = ""
    val right = Either.Right[Int](42)
    val action = (n: Any) => {
      sideEffect = s"got: $n"
      kotlin.Unit.INSTANCE
    }
    right.onRight(action)
    assertEquals(sideEffect, "got: 42")
  }

  // ── Ior ────────────────────────────────────────────────────

  test("Ior.Left") {
    val left = Ior.Left("warning")
    assert(left.isLeft)
    assert(!left.isRight)
    assert(!left.isBoth)
  }

  test("Ior.Right") {
    val right = Ior.Right(42)
    assert(right.isRight)
  }

  test("Ior.Both") {
    val both = Ior.Both("warning", 42)
    assert(both.isBoth)
  }

  test("Ior.swap") {
    val right = Ior.Right(42)
    assert(right.swap().isLeft)
  }

  test("Ior.unwrap returns Either or Pair") {
    val both = Ior.Both("w", 42)
    val unwrapped = both.unwrap()
    // Both unwraps to Either.Right(Pair("w", 42))
    assert(unwrapped.isRight)
    val pair: (String, Int) = unwrapped.getOrNull
    assertEquals(pair, ("w", 42))
  }

  // ── Combine Arrow with scope functions ─────────────────────

  test("Arrow Either with let/also") {
    import kotlin.interop.*
    val result: Unit = Either.Right(21).let(e => assert(e.isRight))
    assertEquals(result, ())
  }

  test("Arrow types are discovered by generator") {
    // This test verifies the generator processed arrow-core-jvm.jar
    // by checking that arrow.core package classes are accessible
    val right = Either.Right("hello")
    val left = Either.Left(404)
    val both = Ior.Both("a", 1)
    // If this compiles, Arrow types work from Scala
    assert(right.isRight && left.isLeft && both.isBoth)
  }

  // ── Option ─────────────────────────────────────────────────

  test("Option.fromNullable Some") {
    val opt = Option.fromNullable("hello")
    assert(opt.isSome)
    assertEquals(opt.getOrNull, "hello")
  }

  test("Option.fromNullable None") {
    assert(Option.fromNullable(null).isNone)
  }

  test("Option.map") {
    val mapped = Option.fromNullable(21).map((n: Int) => n * 2)
    assertEquals(mapped.getOrNull, 42)
  }

  test("Option.flatMap") {
    assert(Option.fromNullable(42).flatMap(n => Option.fromNullable(n)).isSome)
  }

  test("Option.filter") {
    val opt = Option.fromNullable(42)
    assert(opt.filter(n => n > 0).isSome)
    assert(opt.filter(n => n < 0).isNone)
  }

  test("Option.fold") {
    val onNone = () => "empty"
    val onSome = (n: Any) => s"value: $n"
    assertEquals(Option.fromNullable(42).fold(onNone, onSome), "value: 42")
    assertEquals(Option.fromNullable(null).fold(onNone, onSome), "empty")
  }

  test("Option.toList") {
    import scala.jdk.CollectionConverters.*
    assertEquals(Option.fromNullable(42).toList.asScala.toList, List(42))
    assertEquals(Option.fromNullable(null).toList.asScala.toList, Nil)
  }

  // ── Raise DSL (clean API via kotlin.interop.raise) ──────────


  test("either builder Right path") {
    val result = either[String, Int] {
      42
    }
    assert(result.isRight)
    assertEquals(result.getOrNull, 42)
  }

  test("either builder Left via raise") {
    val result = either[String, Int] {
      summon[Raise[String]].raise("error")
      0
    }
    assert(result.isLeft)
    assertEquals(result.leftOrNull, "error")
  }

  test("either builder bind Right - no asInstanceOf") {
    val result = either[String, Int] {
      val x = summon[Raise[String]].bind(EitherRight(21))
      x * 2
    }
    assert(result.isRight)
    assertEquals(result.getOrNull, 42)
  }

  test("either builder bind Left short-circuits") {
    val result = either[String, Int] {
      summon[Raise[String]].bind(EitherLeft("err"))
    }
    assert(result.isLeft)
    assertEquals(result.leftOrNull, "err")
  }

  test("nullable builder non-null") {
    val result = nullable[String] {
      "hello"
    }
    assertEquals(result, "hello")
  }

  test("option builder Some") {
    val result = option[Int] {
      42
    }
    assert(result.isSome)
    assertEquals(result.getOrNull, 42)
  }
