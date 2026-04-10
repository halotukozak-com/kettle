import kotlin.sequences._ktInterop.*
import kotlin.collections._ktInterop.*
import scala.jdk.CollectionConverters.*

class KotlinSequenceTest extends munit.FunSuite:

  // Use the generated asSequence extension on Iterator
  private def seqOf[T](items: T*): kotlin.sequences.Sequence[T] =
    val jList = java.util.ArrayList[T]()
    items.foreach(jList.add)
    jList.iterator().asSequence()

  test("Iterator.asSequence") {
    val it = java.util.List.of(1, 2, 3).iterator()
    val seq = it.asSequence()
    val result = seq.toList()
    assertEquals(result.asScala.toList, List(1, 2, 3))
  }

  test("Sequence.toList") {
    assertEquals(seqOf(1, 2, 3).toList().asScala.toList, List(1, 2, 3))
  }

  test("Sequence.toSet") {
    val set = seqOf(1, 2, 2, 3, 3).toSet()
    assertEquals(set.size(), 3)
  }

  test("Sequence.first") {
    assertEquals(seqOf("a", "b", "c").first(), "a")
  }

  test("Sequence.last") {
    assertEquals(seqOf("a", "b", "c").last(), "c")
  }

  test("Sequence.firstOrNull on empty") {
    assert(seqOf[String]().firstOrNull() == null)
  }

  test("Sequence.count") {
    assertEquals(seqOf(1, 2, 3, 4, 5).count(), 5)
  }

  test("Sequence.any") {
    assert(seqOf(1, 2, 3).any())
    assert(!seqOf[Int]().any())
  }

  test("Sequence.none") {
    assert(seqOf[Int]().none())
    assert(!seqOf(1).none())
  }

  test("Sequence.contains") {
    assert(seqOf("hello", "world").contains("hello"))
    assert(!seqOf("hello").contains("missing"))
  }

  test("Sequence.distinct") {
    assertEquals(seqOf(1, 2, 2, 3, 1).distinct().toList().asScala.toList, List(1, 2, 3))
  }

  test("Sequence.take and drop") {
    val seq = seqOf(1, 2, 3, 4, 5)
    assertEquals(seq.take(3).toList().asScala.toList, List(1, 2, 3))
    assertEquals(seqOf(1, 2, 3, 4, 5).drop(3).toList().asScala.toList, List(4, 5))
  }

  test("Sequence.indexOf") {
    assertEquals(seqOf("a", "b", "c", "b").indexOf("b"), 1)
  }

  test("Sequence.lastIndexOf") {
    assertEquals(seqOf("a", "b", "c", "b").lastIndexOf("b"), 3)
  }

  test("Sequence.single on singleton") {
    assertEquals(seqOf(42).single(), 42)
  }

  test("Sequence.singleOrNull returns null for multi") {
    assert(seqOf(1, 2).singleOrNull() == null)
  }

  test("Sequence.elementAt") {
    assertEquals(seqOf(10, 20, 30).elementAt(1), 20)
  }

  test("Sequence.elementAtOrNull") {
    assert(seqOf(1).elementAtOrNull(5) == null)
    assertEquals(seqOf(10, 20).elementAtOrNull(0), 10)
  }

  test("Sequence.zip") {
    val a = seqOf(1, 2, 3)
    val b = seqOf("a", "b", "c")
    val zipped = a.zip(b).toList()
    assertEquals(zipped.size(), 3)
    assertEquals(zipped.get(0).getFirst, 1)
    assertEquals(zipped.get(0).getSecond, "a")
  }

  test("Sequence.zipWithNext") {
    val result = seqOf(1, 2, 3, 4).zipWithNext().toList()
    assertEquals(result.size(), 3)
    assertEquals(result.get(0).getFirst, 1)
    assertEquals(result.get(0).getSecond, 2)
  }

  test("Sequence.chunked") {
    val result = seqOf(1, 2, 3, 4, 5).chunked(2).toList()
    assertEquals(result.size(), 3)
    assertEquals(result.get(0).asScala.toList, List(1, 2))
    assertEquals(result.get(2).asScala.toList, List(5))
  }

  test("Sequence.windowed") {
    val result = seqOf(1, 2, 3, 4, 5).windowed(3, 1, false).toList()
    assertEquals(result.size(), 3)
    assertEquals(result.get(0).asScala.toList, List(1, 2, 3))
  }

  test("Sequence.withIndex") {
    val result = seqOf("a", "b", "c").withIndex().toList()
    assertEquals(result.get(0).getIndex, 0)
    assertEquals(result.get(0).getValue, "a")
    assertEquals(result.get(2).getIndex, 2)
  }

  test("Sequence.flatten") {
    val nested = seqOf(seqOf(1, 2), seqOf(3, 4))
    assertEquals(nested.flatten().toList().asScala.toList, List(1, 2, 3, 4))
  }

  test("Sequence.plus adds element") {
    assertEquals(seqOf(1, 2).plus(3).toList().asScala.toList, List(1, 2, 3))
  }

  test("Sequence.minus removes element") {
    assertEquals(seqOf(1, 2, 3).minus(2).toList().asScala.toList, List(1, 3))
  }

  test("Sequence.constrainOnce prevents reuse") {
    val seq = seqOf(1, 2, 3).constrainOnce()
    seq.toList() // first use OK
    intercept[IllegalStateException] {
      seq.toList() // second use throws
    }
  }

  test("Sequence.asIterable") {
    val iterable = seqOf(1, 2, 3).asIterable()
    assertEquals(iterable.iterator().next(), 1)
  }

  test("Sequence.unzip") {
    val pairs = seqOf(kotlin.Pair(1, "a"), kotlin.Pair(2, "b"))
    val result = pairs.unzip()
    assertEquals(result.getFirst.asScala.toList, List(1, 2))
    assertEquals(result.getSecond.asScala.toList, List("a", "b"))
  }
