import kotlin.sequences._ktInterop.*
import kotlin.interop.*
import scala.jdk.CollectionConverters.*

class KotlinSequenceForTest extends munit.FunSuite:

  private def seqOf[T](items: T*): kotlin.sequences.Sequence[T] =
    val jList = java.util.ArrayList[T]()
    items.foreach(jList.add)
    jList.iterator().asSequence()

  test("for-yield with map on Sequence") {
    val seq = seqOf(1, 2, 3)
    val doubled = for x <- seq yield x * 2
    assertEquals(doubled.toList().asScala.toList, List(2, 4, 6))
  }

  test("for-yield with filter on Sequence") {
    val seq = seqOf(1, 2, 3, 4, 5)
    val evens = for x <- seq if x % 2 == 0 yield x
    assertEquals(evens.toList().asScala.toList, List(2, 4))
  }

  test("for-yield with flatMap on Sequence") {
    val seq = seqOf(1, 2, 3)
    val expanded = for x <- seq; y <- seqOf(x, x * 10) yield y
    assertEquals(expanded.toList().asScala.toList, List(1, 10, 2, 20, 3, 30))
  }

  test("for-yield with map + filter combined") {
    val seq = seqOf(1, 2, 3, 4, 5, 6)
    val result = for x <- seq if x > 2 yield x.toString
    assertEquals(result.toList().asScala.toList, List("3", "4", "5", "6"))
  }

  test("foreach on Sequence") {
    val seq = seqOf(1, 2, 3)
    var sum = 0
    for x <- seq do sum += x
    assertEquals(sum, 6)
  }

  test("Sequence.map preserves laziness") {
    var count = 0
    val seq = seqOf(1, 2, 3, 4, 5).map { x => count += 1; x * 2 }
    // map alone shouldn't consume — lazy
    assertEquals(count, 0)
    // consuming first 2 should only evaluate 2
    val it = seq.iterator()
    it.next()
    it.next()
    assertEquals(count, 2)
  }

  test("Sequence.filter preserves laziness") {
    var count = 0
    val seq = seqOf(1, 2, 3, 4, 5).filter { x => count += 1; x > 3 }
    assertEquals(count, 0)
    val first = seq.iterator().next()
    assertEquals(first, 4)
    // filter evaluated up to first matching element (1,2,3,4)
    assertEquals(count, 4)
  }

  test("Sequence for-comprehension chains lazily") {
    val seq = seqOf(1, 2, 3, 4, 5)
    val result = for
      x <- seq
      if x % 2 == 1
      y = x * x
    yield y
    assertEquals(result.toList().asScala.toList, List(1, 9, 25))
  }
