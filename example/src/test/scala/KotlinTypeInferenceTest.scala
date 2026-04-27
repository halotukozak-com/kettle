import kotlin.interop.conversions.{*, given}
import kotlin.interop.arrowConversions.{*, given}
import kotlin._ktInterop.*
import kotlin.interop.*
import arrow.core.{given, *}
import arrow.core.raise.*
import scala.jdk.CollectionConverters.*

/**
 * Tests that type inference works correctly across Kotlin interop boundaries.
 * Each test deliberately omits explicit type annotations to verify the compiler
 * infers the right types.
 */
class KotlinTypeInferenceTest extends munit.FunSuite:

  // ── Scope functions infer receiver and return types ─────

  test("let infers input and output types") {
    // String.let((String) => Int) should infer Int
    val result = "hello".let(_.length)
    val _: Int = result // compile-time proof
    assertEquals(result, 5)
  }

  test("also preserves original type") {
    // String.also should return String, not Unit
    val result = "hello".also(_ => ())
    val _: String = result
    assertEquals(result, "hello")
  }

  test("run infers block return type via context function") {
    // "hello".run { summon[String]; ... } should return Int
    val result = "hello".run {
      summon[String].length
    }
    val _: Int = result
    assertEquals(result, 5)
  }

  test("apply preserves receiver type via context function") {
    val sb = java.lang.StringBuilder()
    val result = sb.`apply` {
      summon[java.lang.StringBuilder].append("hi")
    }
    val _: java.lang.StringBuilder = result
    assertEquals(result.toString, "hi")
  }

  test("takeIf infers nullable return type") {
    val result = 42.takeIf(_ > 0)
    // result should be Int | Null
    val _: Int | Null = result
    assertEquals(result, 42)
  }

  test("with infers both receiver and return type") {
    val result = kotlin.`with`(java.lang.StringBuilder()) {
      val sb = summon[java.lang.StringBuilder]
      sb.append("test")
      sb.length()
    }
    val _: Int = result
    assertEquals(result, 4)
  }

  // ── Chain inference across multiple scope functions ─────

  test("let → also → let chain infers correctly") {
    val result = "  hello  "
      .let(_.trim) // String
      .also(_ => ()) // String (preserves)
      .let(_.length) // Int
    val _: Int = result
    assertEquals(result, 5)
  }

  test("takeIf → let chain with nullable") {
    val result = "hello"
      .takeIf(_.nonEmpty)
    // result is String | Null
    val _: String | Null = result
    assert(result != null)
  }

  // ── Generic extension method type inference ────────────

  test("zip infers pair type") {
    import kotlin.collections._ktInterop.*
    val a: java.lang.Iterable[Int] = java.util.List.of(1, 2)
    val b: java.lang.Iterable[String] = java.util.List.of("a", "b")
    val zipped = a.zip(b)
    val pair = zipped.get(0)
    val _: kotlin.Pair[?, ?] = pair
    assertEquals(pair.getFirst, 1)
    assertEquals(pair.getSecond, "a")
  }

  test("Iterable extensions preserve element type") {
    import kotlin.collections._ktInterop.*
    val list: java.lang.Iterable[String] = java.util.List.of("a", "b", "c")
    val f = list.first()
    val l = list.last()
    val _: String = f
    val _: String = l
    assertEquals(f, "a")
    assertEquals(l, "c")
  }

  // ── Kotlin string extension return types ───────────────

  test("substringBefore infers String") {
    import kotlin.text._ktInterop.*
    val result = "hello.world".substringBefore('.', "")
    val _: String = result
    assertEquals(result, "hello")
  }

  test("toIntOrNull infers nullable boxed type") {
    import kotlin.text._ktInterop.*
    val result = "42".toIntOrNull()
    // result is Integer | Null (boxed)
    assert(result != null)
    assertEquals(result.intValue, 42)
  }

  test("toRegex returns kotlin.text.Regex") {
    import kotlin.text._ktInterop.*
    val regex = "\\d+".toRegex()
    val _: kotlin.text.Regex = regex
    assert(regex.containsMatchIn("abc123"))
  }

  // ── Arrow type inference ───────────────────────────────

  test("either block infers error and value types") {
    val result = either[String, Int] {
      val x = summon[Raise[String]].bind(EitherRight(21))
      x * 2
    }
    // result should be Either[String, Int]
    val _: Either[String, Int] = result
    assert(result.isRight)
  }

  test("EitherRight infers phantom type parameter") {
    // EitherRight(42) should let caller specify the error type
    val e: Either[String, Int] = EitherRight(42)
    assert(e.isRight)
    // without explicit type, the phantom param is unbound — still compiles
    val untyped = EitherRight(42)
    assert(untyped.isRight)
  }

  test("EitherLeft infers phantom type parameter") {
    val e: Either[String, Int] = EitherLeft("err")
    assert(e.isLeft)
  }

  // ── Conversion type inference ──────────────────────────

  test("Pair implicit conversion infers tuple type") {
    val pair = kotlin.Pair("a", 1)
    val tuple: (String, Int) = pair
    assertEquals(tuple._1, "a")
    assertEquals(tuple._2, 1)
  }

  test("collection implicit conversion infers element type") {
    val jList = java.util.List.of(1, 2, 3)
    val sList: List[Int] = jList.asScala.toList
    assertEquals(sList.sum, 6)
  }

  test("Arrow Either → scala.Either preserves types") {
    val arrowEither: Either[String, Int] = EitherRight(42)
    val scalaEither: scala.Either[String, Int] = arrowEither
    assertEquals(scalaEither, scala.Right(42))
  }

  test("Arrow Option → scala.Option preserves types") {
    val arrowOpt = Option.fromNullable("hello")
    val scalaOpt: scala.Option[String] = arrowOpt
    assertEquals(scalaOpt, scala.Some("hello"))
  }

  // ── Numeric extension inference ────────────────────────

  test("BigDecimal operator types infer correctly") {
    val a = java.math.BigDecimal("10.5")
    val b = java.math.BigDecimal("3.2")
    val sum = a + b
    val _: java.math.BigDecimal = sum
    assertEqualsDouble(sum.doubleValue, 13.7, 0.001)
  }

  test("downTo infers progression type") {
    import kotlin.ranges._ktInterop.*
    val prog = 10L.downTo(1L)
    val _: kotlin.ranges.LongProgression = prog
    assertEquals(prog.getFirst, 10L)
  }

  // ── Mirror type inference ──────────────────────────────

  test("Mirror.SumOf resolves for Either without explicit type args") {
    import scala.deriving.Mirror
    def ordinalOf[A, B](e: Either[A, B])(using m: Mirror.SumOf[Either[A, B]]): Int =
      m.ordinal(e)
    // Type args should be inferred from the value
    assertEquals(ordinalOf(EitherRight[String, Int](42)), 1)
    assertEquals(ordinalOf(EitherLeft[String, Int]("err")), 0)
  }

  // ── Sequence extension type inference ──────────────────

  test("Sequence operations preserve element type through chain") {
    import kotlin.sequences._ktInterop.*
    val seq = java.util.List.of(1, 2, 3, 4, 5).iterator().asSequence()
    val result = seq
      .take(3)
      .distinct()
      .toList()
    val _: java.util.List[Int] = result
    assertEquals(result.size(), 3)
  }

  // ── Kotlinx datetime extension inference ───────────────

  test("String.toLocalDate infers correct datetime type") {
    import kotlinx.datetime._ktInterop.*
    val date = "2024-03-15".toLocalDate()
    val _: kotlinx.datetime.LocalDate = date
    assertEquals(date.getYear, 2024)
  }

  // ── Complex chained inference ──────────────────────────

  test("full pipeline: create → transform → convert → use") {
    import kotlin.text._ktInterop.*
    // Kotlin string extension → scope function → Arrow → Scala
    val input = "42"
    val result: scala.Either[String, Int] = either[String, Int] {
      val parsed = input.toIntOrNull()
      if parsed == null then summon[Raise[String]].raise("not a number")
      parsed.intValue
    }
    assertEquals(result, scala.Right(42))
  }

  test("collection pipeline with mixed Kotlin/Scala") {
    val jList = java.util.List.of(1, 2, 3, 4, 5)
    val reversed = jList.reversed()
    val result: List[Int] = reversed.asScala.toList
    assertEquals(result, List(5, 4, 3, 2, 1))
  }
