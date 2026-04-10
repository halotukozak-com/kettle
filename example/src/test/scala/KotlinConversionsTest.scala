import kotlin.interop.conversions.given
import kotlin.interop.conversions.*
import scala.jdk.CollectionConverters.*

class KotlinConversionsTest extends munit.FunSuite:

  // ── Pair ↔ Tuple2 ──────────────────────────────────────────

  test("Kotlin Pair converts to Scala tuple") {
    val kPair = kotlin.Pair("hello", 42)
    val sTuple: (String, Int) = kPair
    assertEquals(sTuple, ("hello", 42))
  }

  test("Scala tuple converts to Kotlin Pair") {
    val kPair: kotlin.Pair[String, Int] = ("hello", 42)
    assertEquals(kPair.getFirst, "hello")
  }

  test("Pair.toScala / toKotlin") {
    val pair = kotlin.Pair("a", 1)
    assertEquals(pair.toScala, ("a", 1))
    assertEquals(("a", 1).toKotlin.getFirst, "a")
  }

  // ── Triple ↔ Tuple3 ────────────────────────────────────────

  test("Kotlin Triple converts to Scala tuple3") {
    val sTuple: (String, Int, Boolean) = kotlin.Triple("a", 2, true)
    assertEquals(sTuple, ("a", 2, true))
  }

  test("Scala tuple3 converts to Kotlin Triple") {
    val kTriple: kotlin.Triple[String, Int, Boolean] = ("a", 2, true)
    assertEquals(kTriple.getFirst, "a")
  }

  test("Triple.toScala / toKotlin") {
    assertEquals(kotlin.Triple(1, 2, 3).toScala, (1, 2, 3))
    assertEquals((1, 2, 3).toKotlin.getFirst, 1)
  }

  // ── kotlin.Unit ─────────────────────────────────────────────

  test("kotlin.Unit converts to scala.Unit") {
    val sUnit: Unit = kotlin.Unit.INSTANCE
    assertEquals(sUnit, ())
  }

  // ── Function conversions ────────────────────────────────────

  test("Scala Function1 → Kotlin Function1") {
    val kotlinFn: kotlin.jvm.functions.Function1[Int, String] = (n: Int) => s"num: $n"
    assertEquals(kotlinFn.invoke(42), "num: 42")
  }

  test("Kotlin Function1 → Scala Function1") {
    val kotlinFn = new kotlin.jvm.functions.Function1[Int, Int] { def invoke(x: Int): Int = x * 2 }
    val scalaFn: Int => Int = kotlinFn
    assertEquals(scalaFn(21), 42)
  }

  test("Function1.toKotlin / toScala round-trip") {
    val original: Int => String = _.toString
    assertEquals(original.toKotlin.toScala.apply(42), "42")
  }

  test("Scala Function0 → Kotlin Function0") {
    val kotlinFn: kotlin.jvm.functions.Function0[String] = () => "hello"
    assertEquals(kotlinFn.invoke(), "hello")
  }

  test("Scala Function2 → Kotlin Function2") {
    val kotlinFn: kotlin.jvm.functions.Function2[Int, Int, Int] = (a: Int, b: Int) => a + b
    assertEquals(kotlinFn.invoke(3, 4), 7)
  }

  // ── Sequence ↔ Iterator ────────────────────────────────────

  test("Kotlin Sequence → Scala Iterator") {
    import kotlin.collections._ktInterop.*
    val list = new java.util.ArrayList[Int]()
    list.add(1); list.add(2); list.add(3)
    val seq = (list: java.lang.Iterable[Int]).asSequence()
    val scalaIter: Iterator[Int] = seq
    assertEquals(scalaIter.toList, List(1, 2, 3))
  }

  test("Sequence.toScalaList extension") {
    import kotlin.collections._ktInterop.*
    val list = new java.util.ArrayList[String]()
    list.add("a"); list.add("b")
    val seq = (list: java.lang.Iterable[String]).asSequence()
    assertEquals(seq.toScalaList, List("a", "b"))
  }

  // ── IntRange ↔ Range ───────────────────────────────────────

  test("Kotlin IntRange → Scala Range") {
    val kRange = kotlin.ranges.IntRange(1, 10)
    val sRange: Range = kRange
    assertEquals(sRange.toList, (1 to 10).toList)
  }

  test("Scala Range → Kotlin IntRange") {
    val kRange: kotlin.ranges.IntRange = 1 to 10
    assertEquals(kRange.getStart.intValue, 1)
    assertEquals(kRange.getEndInclusive.intValue, 10)
  }

  test("IntRange.toScala / Range.toKotlinRange") {
    val kRange = kotlin.ranges.IntRange(5, 15)
    assertEquals(kRange.toScala, 5 to 15)
    assertEquals((5 to 15).toKotlinRange.getStart.intValue, 5)
  }

  test("IntRange round-trip") {
    val original = 3 to 7
    val roundTripped: Range = original.toKotlinRange
    assertEquals(roundTripped.toList, original.toList)
  }

  // ── Map.Entry → Tuple2 ────────────────────────────────────

  test("Map.Entry converts to tuple") {
    val map = java.util.Map.of("key", 42)
    val entry = map.entrySet().iterator().next()
    val tuple: (String, Int) = entry
    assertEquals(tuple, ("key", 42))
  }

  test("Map.Entry.toScala extension") {
    val map = java.util.Map.of("a", 1)
    val entry = map.entrySet().iterator().next()
    assertEquals(entry.toScala, ("a", 1))
  }

  // ── Lazy extension ─────────────────────────────────────────

  test("Kotlin Lazy.value extension") {
    // Create a Kotlin Lazy using the thread-safe factory
    val kLazy: kotlin.Lazy[String] = new kotlin.Lazy[String] {
      def getValue: String = "computed"
      def isInitialized: Boolean = true
    }
    assertEquals(kLazy.value, "computed")
  }

  // ── Combined: Pair from collection zip ─────────────────────

  test("Pair conversion with zipWithNext") {
    import kotlin.collections._ktInterop.*
    val list = new java.util.ArrayList[Int]()
    list.add(1); list.add(2); list.add(3)
    val pairs = (list: java.lang.Iterable[Int]).zipWithNext()
    val scalaTuples = pairs.asScala.map(_.toScala).toList
    assertEquals(scalaTuples, List((1, 2), (2, 3)))
  }
