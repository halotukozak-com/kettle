package halotukozak.kettle.runtime

import kotlin.sequences.Sequence
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.jdk.CollectionConverters.*

class SequenceOpsTest:

  private class Source:
    var pulled = 0
    val sequence: Sequence[Int] = () => Iterator.continually { pulled += 1; pulled }.asJava

  private def of(values: Int*): Sequence[Int] = values.toKotlinSequence

  private def lazily[B](op: Sequence[Int] => Sequence[B], expected: List[B]): Unit =
    val source = Source()
    val result = op(source.sequence)
    assertEquals(0, source.pulled)
    assertEquals(expected, result.toScalaIterator.take(expected.size).toList)

  @Test
  def `lazy operations pull nothing until iterated`(): Unit =
    lazily(_.filter(_ % 2 == 0), List(2, 4))
    lazily(_.filterNot(_ % 2 == 0), List(1, 3))
    lazily(_.withFilter(_ > 2), List(3, 4))
    lazily(_.collect { case n if n % 3 == 0 => n * 10 }, List(30, 60))
    lazily(_.take(2), List(1, 2))
    lazily(_.drop(2), List(3, 4))
    lazily(_.takeWhile(_ < 3), List(1, 2))
    lazily(_.dropWhile(_ < 3), List(3, 4))
    lazily(_.slice(1, 3), List(2, 3))
    lazily(_.zip(of(7, 8, 9)), List((1, 7), (2, 8), (3, 9)))
    lazily(_.zipWithIndex, List((1, 0), (2, 1)))
    lazily(_.concat(of(0)), List(1, 2))
    lazily(_ ++ of(0), List(1, 2))
    lazily(_.appended(0), List(1, 2))
    lazily(_.prepended(0), List(0, 1))
    lazily(_.map(_ % 2).distinct.take(2), List(1, 0))
    lazily(_.scanLeft(0)(_ + _), List(0, 1, 3, 6))
    lazily(_.tapEach(_ => ()), List(1, 2))
    lazily(_.map(n => of(n, n)).flatten, List(1, 1, 2))
    lazily(_.grouped(2).map(_.toList), List(List(1, 2), List(3, 4)))

  @Test
  def `lazy operations compute the expected elements`(): Unit =
    assertEquals(List(1, 2, 3), of(1, 1, 2, 2, 3).distinct.toList)
    assertEquals(List(List(1, 2), List(3)), of(1, 2, 3).grouped(2).toList.map(_.toList))
    assertEquals(List(1, 2), of(1, 2).concat(of()).toList)
    val seen = List.newBuilder[Int]
    of(1, 2).tapEach(seen += _).toList
    assertEquals(List(1, 2), seen.result())

  @Test
  def `short-circuiting terminals stop pulling`(): Unit =
    val a = Source()
    assertTrue(a.sequence.exists(_ == 3))
    assertEquals(3, a.pulled)
    val b = Source()
    assertFalse(b.sequence.forall(_ < 3))
    assertEquals(3, b.pulled)
    val c = Source()
    assertEquals(Some(4), c.sequence.find(_ == 4))
    assertEquals(4, c.pulled)
    val d = Source()
    assertEquals(Some(1), d.sequence.headOption)
    assertEquals(1, d.pulled)
    val e = Source()
    assertTrue(e.sequence.nonEmpty)
    assertFalse(e.sequence.isEmpty)
    assertEquals(0, e.pulled)

  @Test
  def `terminals compute values`(): Unit =
    val s = of(3, 1, 2)
    val seen = List.newBuilder[Int]
    s.foreach(seen += _)
    assertEquals(List(3, 1, 2), seen.result())
    assertEquals(6, s.foldLeft(0)(_ + _))
    assertEquals(6, s.reduce(_ + _))
    assertEquals(Some(6), s.reduceOption(_ + _))
    assertEquals(None, of().reduceOption(_ + _))
    assertEquals(2, s.count(_ > 1))
    assertEquals(Some(2), s.lastOption)
    assertEquals(None, of().lastOption)
    assertTrue(of().isEmpty)
    assertEquals(1, s.min)
    assertEquals(3, s.max)
    assertEquals(6, s.sum)
    assertEquals("3,1,2", s.mkString(","))
    assertEquals("[3|1|2]", s.mkString("[", "|", "]"))
    assertEquals("312", s.mkString)
    assertEquals(List(3, 1, 2), s.toList)
    assertEquals(Vector(3, 1, 2), s.toVector)
    assertEquals(Set(1, 2, 3), s.toSet)
    assertEquals(Map(1 -> "a", 2 -> "b"), of(1, 2).map(n => n -> ('a' + n - 1).toChar.toString).toMap)

  @Test
  def `a for-comprehension with a guard and two generators works over kotlin sequences`(): Unit =
    val result = for
      x <- of(1, 2, 3, 4)
      if x % 2 == 0
      y <- of(10, 20)
    yield x + y
    assertEquals(List(12, 22, 14, 24), result.toList)
