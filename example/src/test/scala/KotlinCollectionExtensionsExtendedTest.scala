import kotlin.collections._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinCollectionExtensionsExtendedTest extends munit.FunSuite:

  private def jList[T](items: T*): java.util.List[T] = java.util.ArrayList(java.util.List.of(items*))
  private def jSet[T](items: T*): java.util.Set[T] = java.util.HashSet(java.util.Set.of(items*))
  private def jMap[K, V](entries: (K, V)*): java.util.Map[K, V] =
    val m = java.util.LinkedHashMap[K, V]()
    entries.foreach((k, v) => m.put(k, v))
    m

  // ── Iterable predicates ────────────────────────────────────

  test("Iterable.any on non-empty") {
    assert(jList(1, 2, 3).any())
  }

  test("Iterable.any on empty") {
    assert(!jList[Int]().any())
  }

  test("Iterable.none on empty") {
    assert(jList[Int]().none())
  }

  test("Iterable.none on non-empty") {
    assert(!jList(1).none())
  }

  test("Iterable.contains") {
    assert(jList("a", "b", "c").contains("b"))
    assert(!jList("a", "b").contains("z"))
  }

  // ── Iterable element access ────────────────────────────────

  test("Iterable.first and last") {
    val list = jList(10, 20, 30)
    assertEquals(list.first(), 10)
    assertEquals(list.last(), 30)
  }

  test("Iterable.firstOrNull on empty") {
    assert(jList[String]().firstOrNull() == null)
  }

  test("Iterable.lastOrNull on empty") {
    assert(jList[String]().lastOrNull() == null)
  }

  test("Iterable.single on singleton") {
    assertEquals(jList(42).single(), 42)
  }

  test("Iterable.singleOrNull on multi-element") {
    assert(jList(1, 2).singleOrNull() == null)
  }

  test("Iterable.elementAt") {
    assertEquals(jList(10, 20, 30).elementAt(1), 20)
  }

  test("Iterable.elementAtOrNull out of bounds") {
    assert(jList(1).elementAtOrNull(5) == null)
  }

  test("Iterable.indexOf and lastIndexOf") {
    val list = jList("a", "b", "c", "b")
    assertEquals(list.indexOf("b"), 1)
    assertEquals(list.lastIndexOf("b"), 3)
  }

  // ── Iterable set operations ────────────────────────────────

  test("Iterable.intersect") {
    val a = jList(1, 2, 3, 4)
    val b = jList(3, 4, 5, 6)
    val result = a.intersect(b).asScala.toSet
    assertEquals(result, Set(3, 4))
  }

  test("Iterable.subtract") {
    val a = jList(1, 2, 3, 4)
    val b = jList(3, 4, 5)
    val result = a.subtract(b).asScala.toSet
    assertEquals(result, Set(1, 2))
  }

  test("Iterable.union") {
    val a = jList(1, 2, 3)
    val b = jList(3, 4, 5)
    val result = a.union(b).asScala.toSet
    assertEquals(result, Set(1, 2, 3, 4, 5))
  }

  // ── Iterable conversions ───────────────────────────────────

  test("Iterable.toHashSet") {
    val set = jList(1, 2, 2, 3).toHashSet()
    assertEquals(set.size(), 3)
  }

  test("Iterable.toMutableList") {
    val mutable = jList(1, 2, 3).toMutableList()
    mutable.add(4)
    assertEquals(mutable.size(), 4)
  }

  test("Iterable.toMutableSet") {
    val set = jList(1, 1, 2).toMutableSet()
    assertEquals(set.size(), 2)
    set.add(3)
    assertEquals(set.size(), 3)
  }

  test("Iterable.toSet removes duplicates") {
    val set = jList(1, 2, 2, 3, 3).toSet()
    assertEquals(set.size(), 3)
  }

  test("Iterable.toList") {
    val result = jList(3, 1, 2).toList()
    assertEquals(result.asScala.toList, List(3, 1, 2))
  }

  test("Iterable.asSequence") {
    val seq = jList(1, 2, 3).asSequence()
    // verify it's a valid sequence by consuming first element
    assertEquals(seq.iterator().next(), 1)
  }

  // ── Iterable operators ─────────────────────────────────────

  test("Iterable.plus element") {
    // Upcast to java.lang.Iterable to disambiguate from Collection overload
    val iterable: java.lang.Iterable[Integer] = jList(1, 2)
    val result = iterable.plus(3: Integer)
    assertEquals(result.asScala.toList, List[Integer](1, 2, 3))
  }

  test("Iterable.minus element") {
    val iterable: java.lang.Iterable[Integer] = jList(1, 2, 3)
    val result = iterable.minus(2: Integer)
    assertEquals(result.asScala.toList, List[Integer](1, 3))
  }

  test("Iterable.shuffled returns all elements") {
    val original = jList(1, 2, 3, 4, 5)
    val shuffled = original.shuffled()
    assertEquals(shuffled.size(), 5)
    assertEquals(shuffled.asScala.toSet, Set(1, 2, 3, 4, 5))
  }

  test("Iterable.withIndex") {
    val list = jList("a", "b", "c")
    val indexed = list.withIndex().iterator()
    val first = indexed.next()
    assertEquals(first.getIndex, 0)
    assertEquals(first.getValue, "a")
  }

  // ── List-specific ──────────────────────────────────────────

  test("List.getOrNull") {
    assertEquals(jList(10, 20, 30).getOrNull(1), 20)
    assert(jList(1).getOrNull(5) == null)
  }

  test("List.single and singleOrNull") {
    assertEquals(jList(42).single(), 42)
    assert(jList(1, 2).singleOrNull() == null)
  }

  test("MutableList.removeFirst and removeLast") {
    val list = jList(1, 2, 3, 4)
    assertEquals(list.removeFirst(), 1)
    assertEquals(list.removeLast(), 4)
    assertEquals(list.asScala.toList, List(2, 3))
  }

  test("MutableList.removeFirstOrNull on empty") {
    val list = jList[Int]()
    assert(list.removeFirstOrNull() == null)
  }

  // ── Map extensions ─────────────────────────────────────────

  test("Map.any and none") {
    assert(jMap("a" -> 1).any())
    assert(!jMap("a" -> 1).none())
    assert(jMap[String, Int]().none())
  }

  test("Map.getValue throws on missing") {
    val map = jMap("a" -> 1)
    assertEquals(map.getValue("a"), 1)
    intercept[java.util.NoSuchElementException] {
      map.getValue("missing")
    }
  }

  test("Map.toList returns pairs") {
    val list = jMap("x" -> 1, "y" -> 2).toList()
    assertEquals(list.size(), 2)
  }

  test("Map.toMutableMap") {
    val mutable = jMap("a" -> 1).toMutableMap()
    mutable.put("b", 2)
    assertEquals(mutable.size(), 2)
  }

  test("Map.plus pair") {
    val original = jMap("a" -> 1)
    val added = original.plus(kotlin.Pair("b", 2))
    assertEquals(added.size(), 2)
    assertEquals(added.get("b"), 2)
  }

  test("Map.minus key") {
    val original = jMap("a" -> 1, "b" -> 2)
    val removed = original.minus("a")
    assertEquals(removed.size(), 1)
    assert(!removed.containsKey("a"))
  }

  // ── Set extensions ─────────────────────────────────────────

  test("Iterable.toMap from pairs") {
    val pairs = java.util.ArrayList[kotlin.Pair[String, Integer]]()
    pairs.add(kotlin.Pair("a", 1))
    pairs.add(kotlin.Pair("b", 2))
    val map = pairs.toMap()
    assertEquals(map.get("a").intValue, 1)
    assertEquals(map.get("b").intValue, 2)
  }
