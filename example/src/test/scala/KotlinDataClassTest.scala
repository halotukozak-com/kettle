class KotlinDataClassTest extends munit.FunSuite:

  // ── Pair unapply ───────────────────────────────────────────

  test("Kotlin Pair pattern matching via generated unapply") {
    val pair = kotlin.Pair("hello", 42)
    pair match
      case kotlin.Pair_extract(s, n) =>
        assertEquals(s, "hello")
        assertEquals(n, 42)
  }

  test("Kotlin Pair unapply in val binding") {
    val kotlin.Pair_extract(key, value) = kotlin.Pair("name", "Alice"): @unchecked
    assertEquals(key, "name")
    assertEquals(value, "Alice")
  }

  // ── Triple unapply ─────────────────────────────────────────

  test("Kotlin Triple pattern matching") {
    val triple = kotlin.Triple(1, "two", 3.0)
    triple match
      case kotlin.Triple_extract(a, b, c) =>
        assertEquals(a, 1)
        assertEquals(b, "two")
        assertEquals(c, 3.0, 0.001)
  }

  // ── Pattern matching in collections ────────────────────────

  test("Pair unapply works in list pattern matching") {
    import scala.jdk.CollectionConverters.*

    val list = new java.util.ArrayList[kotlin.Pair[String, Int]]()
    list.add(kotlin.Pair("a", 1))
    list.add(kotlin.Pair("b", 2))
    list.add(kotlin.Pair("c", 3))

    val result = list.asScala.collect {
      case kotlin.Pair_extract(name, value) if value > 1 => s"$name=$value"
    }.toList
    assertEquals(result, List("b=2", "c=3"))
  }

  test("zipWithNext results can be pattern matched") {
    import kotlin.collections._ktInterop.*
    import scala.jdk.CollectionConverters.*

    val list = new java.util.ArrayList[Int]()
    list.add(10); list.add(20); list.add(30)

    val diffs = (list: java.lang.Iterable[Int])
      .zipWithNext()
      .asScala
      .map { case kotlin.Pair_extract(a, b) =>
        b - a
      }
      .toList
    assertEquals(diffs, List(10, 10))
  }

  // ── IndexedValue (from kotlin.collections) ─────────────────

  test("IndexedValue unapply") {
    val iv = kotlin.collections.IndexedValue(0, "hello")
    iv match
      case kotlin.collections.IndexedValue_extract(idx, value) =>
        assertEquals(idx, 0)
        assertEquals(value, "hello")
  }
