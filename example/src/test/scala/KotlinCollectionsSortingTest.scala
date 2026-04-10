import kotlin.collections._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinCollectionsSortingTest extends munit.FunSuite:

  private def javaList[T](elems: T*): java.util.List[T] =
    val list = new java.util.ArrayList[T]()
    elems.foreach(list.add)
    list

  // ── sorted() with Comparable bound ──

  test("sorted on Iterable[String]") {
    val list = javaList("banana", "apple", "cherry")
    val sorted = (list: java.lang.Iterable[String]).sorted()
    assertEquals(sorted.asScala.toList, List("apple", "banana", "cherry"))
  }

  test("sorted on Iterable[java.lang.Integer]") {
    val list: java.util.List[java.lang.Integer] = java.util.List.of(3, 1, 4, 1, 5, 9, 2, 6)
    val sorted = (list: java.lang.Iterable[java.lang.Integer]).sorted()
    assertEquals(sorted.asScala.map(_.intValue).toList, List(1, 1, 2, 3, 4, 5, 6, 9))
  }

  test("sortedDescending on Iterable[String]") {
    val list = javaList("a", "c", "b")
    val desc = (list: java.lang.Iterable[String]).sortedDescending()
    assertEquals(desc.asScala.toList, List("c", "b", "a"))
  }

  // ── sort() on MutableList — uses Kotlin's sort, requires Comparable ──

  test("sort on MutableList[String]") {
    val list = javaList("z", "a", "m")
    // Kotlin's sort() extension on MutableList<T : Comparable<T>>
    (list: java.util.List[String]).sort()
    assertEquals(list.asScala.toList, List("a", "m", "z"))
  }

  // ── toSortedSet ──

  test("toSortedSet on Iterable[String]") {
    val list = javaList("c", "a", "b", "a")
    val ss = (list: java.lang.Iterable[String]).toSortedSet()
    assertEquals(ss.asScala.toList, List("a", "b", "c"))
  }

  // ── toSortedMap on Map ──

  test("toSortedMap on Map[String, Int]") {
    val map = java.util.Map.of("c", 3, "a", 1, "b", 2)
    val sm = (map: java.util.Map[String, Int]).toSortedMap()
    assertEquals(sm.asScala.keys.toList, List("a", "b", "c"))
  }
