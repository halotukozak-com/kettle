import kotlin._ktInterop.*
import kotlin.interop.*
import kotlin.collections._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinCollectionExtensionsTest extends munit.FunSuite:

  // Helper to create Java lists from Scala
  private def javaList[T](elems: T*): java.util.List[T] =
    val list = new java.util.ArrayList[T]()
    elems.foreach(list.add)
    list

  private def javaSet[T](elems: T*): java.util.Set[T] =
    val set = new java.util.HashSet[T]()
    elems.foreach(set.add)
    set

  // ── Iterable extensions (generic) ──────────────────────────

  test("chunked splits iterable into chunks") {
    val list = javaList(1, 2, 3, 4, 5)
    val result = (list: java.lang.Iterable[Int]).chunked(2)
    assertEquals(result.size(), 3)
    assertEquals(result.get(0).asScala.toList, List(1, 2))
    assertEquals(result.get(1).asScala.toList, List(3, 4))
    assertEquals(result.get(2).asScala.toList, List(5))
  }

  test("windowed creates sliding windows") {
    val list = javaList(1, 2, 3, 4, 5)
    val result = (list: java.lang.Iterable[Int]).windowed(3, 1, false)
    assertEquals(result.size(), 3)
    assertEquals(result.get(0).asScala.toList, List(1, 2, 3))
    assertEquals(result.get(1).asScala.toList, List(2, 3, 4))
    assertEquals(result.get(2).asScala.toList, List(3, 4, 5))
  }

  test("distinct removes duplicates") {
    val list = javaList(1, 2, 2, 3, 3, 3)
    val result = (list: java.lang.Iterable[Int]).distinct()
    assertEquals(result.asScala.toList, List(1, 2, 3))
  }

  test("take returns first n elements") {
    val list = javaList("a", "b", "c", "d")
    val result = (list: java.lang.Iterable[String]).take(2)
    assertEquals(result.asScala.toList, List("a", "b"))
  }

  test("drop skips first n elements") {
    val list = javaList("a", "b", "c", "d")
    val result = (list: java.lang.Iterable[String]).drop(2)
    assertEquals(result.asScala.toList, List("c", "d"))
  }

  test("reversed returns reversed list") {
    val list = javaList(1, 2, 3)
    val result = (list: java.lang.Iterable[Int]).reversed()
    assertEquals(result.asScala.toList, List(3, 2, 1))
  }

  test("zip pairs elements from two iterables") {
    val a = javaList(1, 2, 3)
    val b = javaList("a", "b", "c")
    val result = (a: java.lang.Iterable[Int]).zip(b: java.lang.Iterable[String])
    assertEquals(result.size(), 3)
  }

  test("zipWithNext pairs consecutive elements") {
    val list = javaList(1, 2, 3, 4)
    val result = (list: java.lang.Iterable[Int]).zipWithNext()
    assertEquals(result.size(), 3)
  }

  test("flatten flattens nested iterables") {
    val inner1 = javaList(1, 2)
    val inner2 = javaList(3, 4)
    val outer: java.lang.Iterable[java.lang.Iterable[Int]] = javaList(inner1, inner2)
    val result = outer.flatten()
    assertEquals(result.asScala.toList, List(1, 2, 3, 4))
  }

  test("count returns size") {
    val list = javaList(1, 2, 3)
    assertEquals((list: java.lang.Iterable[Int]).count(), 3)
  }

  // ── List extensions (generic) ──────────────────────────────

  test("List.asReversed returns reversed view") {
    val list = javaList(1, 2, 3)
    val result = list.asReversed()
    assertEquals(result.asScala.toList, List(3, 2, 1))
  }

  test("List.takeLast returns last n") {
    val list = javaList(1, 2, 3, 4, 5)
    val result = list.takeLast(2)
    assertEquals(result.asScala.toList, List(4, 5))
  }

  test("List.dropLast drops last n") {
    val list = javaList(1, 2, 3, 4, 5)
    val result = list.dropLast(2)
    assertEquals(result.asScala.toList, List(1, 2, 3))
  }

  // ── MutableList extensions ─────────────────────────────────

  test("MutableList.reverse reverses in-place") {
    val list = javaList(1, 2, 3)
    list.reverse()
    assertEquals(list.asScala.toList, List(3, 2, 1))
  }

  test("MutableList.shuffle randomizes order") {
    val list = javaList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
    val original = list.asScala.toList
    list.shuffle(kotlin.random.Random.Default)
    assertEquals(list.asScala.toList.sorted, original.sorted)
  }

  // ── Combined generics + scope functions ────────────────────

  test("collection extensions work with scope functions") {
    import kotlin.interop.*
    val result = javaList(1, 2, 3, 4, 5)
      .let { list =>
        (list: java.lang.Iterable[Int]).chunked(2)
      }
      .let(_.size())
    assertEquals(result, 3)
  }

  // ── Edge cases ─────────────────────────────────────────────

  test("empty collection operations") {
    val empty = javaList[Int]()
    assertEquals((empty: java.lang.Iterable[Int]).count(), 0)
    assertEquals((empty: java.lang.Iterable[Int]).distinct().size(), 0)
    assertEquals((empty: java.lang.Iterable[Int]).take(5).size(), 0)
  }

  test("single element collection") {
    val single = javaList(42)
    assertEquals((single: java.lang.Iterable[Int]).chunked(3).size(), 1)
    assertEquals((single: java.lang.Iterable[Int]).distinct().asScala.toList, List(42))
  }
