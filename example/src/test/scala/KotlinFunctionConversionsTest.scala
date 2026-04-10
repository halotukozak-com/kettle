import kotlin.interop.conversions.given
import kotlin.interop.conversions.*

class KotlinFunctionConversionsTest extends munit.FunSuite:

  // ── scala.Function → kotlin.jvm.functions.Function ─────────

  test("Scala Function0 converts to Kotlin Function0") {
    val scalaFn: () => String = () => "hello"
    val kotlinFn: kotlin.jvm.functions.Function0[String] = scalaFn
    assertEquals(kotlinFn.invoke(), "hello")
  }

  test("Scala Function1 converts to Kotlin Function1") {
    val scalaFn: Int => String = n => s"number: $n"
    val kotlinFn: kotlin.jvm.functions.Function1[Int, String] = scalaFn
    assertEquals(kotlinFn.invoke(42), "number: 42")
  }

  test("Scala Function2 converts to Kotlin Function2") {
    val scalaFn: (Int, String) => String = (n, s) => s"$s=$n"
    val kotlinFn: kotlin.jvm.functions.Function2[Int, String, String] = scalaFn
    assertEquals(kotlinFn.invoke(42, "answer"), "answer=42")
  }

  // ── kotlin.jvm.functions.Function → scala.Function ─────────

  test("Kotlin Function0 converts to Scala Function0") {
    val kotlinFn:kotlin.jvm.functions.Function0[String] = () => "from kotlin"
    val scalaFn: () => String = kotlinFn
    assertEquals(scalaFn(), "from kotlin")
  }

  test("Kotlin Function1 converts to Scala Function1") {
    val kotlinFn = new kotlin.jvm.functions.Function1[Int, Int] {
      def invoke(x: Int): Int = x * 2
    }
    val scalaFn: Int => Int = kotlinFn
    assertEquals(scalaFn(21), 42)
  }

  // ── toKotlin / toScala extensions ──────────────────────────

  test("Function1.toKotlin extension") {
    val scalaFn: String => Int = _.length
    val kotlinFn = scalaFn.toKotlin
    assertEquals(kotlinFn.invoke("hello"), 5)
  }

  test("KotlinFunction1.toScala extension") {
    val kotlinFn = new kotlin.jvm.functions.Function1[String, Int] {
      def invoke(s: String): Int = s.length
    }
    val scalaFn = kotlinFn.toScala
    assertEquals(scalaFn("hello"), 5)
  }

  // ── Round-trip ──────────────────────────────────────────────

  test("Function round-trips correctly") {
    val original: Int => String = _.toString
    val roundTripped: Int => String = original.toKotlin.toScala
    assertEquals(roundTripped(42), "42")
  }
