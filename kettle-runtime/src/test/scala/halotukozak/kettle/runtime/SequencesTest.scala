package halotukozak.kettle.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.jdk.CollectionConverters.*

class SequencesTest:

  private def kotlinSequence(values: Int*): kotlin.sequences.Sequence[Int] =
    () => values.iterator.asJava

  @Test
  def `a kotlin Sequence converts to a Scala Iterator`(): Unit =
    val it: Iterator[Int] = kotlinSequence(1, 2, 3).toScalaIterator
    assertEquals(List(1, 2, 3), it.toList)

  @Test
  def `a kotlin Sequence converts to a LazyList that is not forced up front`(): Unit =
    var pulled = 0
    val seq: kotlin.sequences.Sequence[Int] = () => Iterator.continually { pulled += 1; pulled }.asJava
    val lazyList: LazyList[Int] = seq.toLazyList
    assertEquals(List(1, 2, 3), lazyList.take(3).toList)
    assertEquals(3, pulled)

  @Test
  def `an Iterator converts to a kotlin Sequence`(): Unit =
    val seq: kotlin.sequences.Sequence[Int] = Iterator(1, 2, 3).toKotlinSequence
    assertEquals(List(1, 2, 3), seq.iterator().asScala.toList)

  @Test
  def `an Iterable and a Seq convert to a re-iterable kotlin Sequence`(): Unit =
    val fromSeq: kotlin.sequences.Sequence[String] = Seq("a", "b").toKotlinSequence
    assertEquals(List("a", "b"), fromSeq.iterator().asScala.toList)
    assertEquals(List("a", "b"), fromSeq.iterator().asScala.toList)
    val fromSet: kotlin.sequences.Sequence[Int] = (Set(7): Iterable[Int]).toKotlinSequence
    assertEquals(List(7), fromSet.iterator().asScala.toList)

  @Test
  def `map is lazy and transforms each element`(): Unit =
    var pulled = 0
    val seq: kotlin.sequences.Sequence[Int] = () => Iterator.continually { pulled += 1; pulled }.asJava
    val mapped: kotlin.sequences.Sequence[String] = seq.map(_.toString)
    assertEquals(0, pulled)
    assertEquals(List("1", "2"), mapped.toScalaIterator.take(2).toList)
    assertEquals(2, pulled)

  @Test
  def `flatMap is lazy and flattens the inner sequences`(): Unit =
    var pulled = 0
    val seq: kotlin.sequences.Sequence[Int] = () => Iterator.continually { pulled += 1; pulled }.asJava
    val flat: kotlin.sequences.Sequence[Int] = seq.flatMap(n => Seq(n, n * 10).toKotlinSequence)
    assertEquals(0, pulled)
    assertEquals(List(1, 10, 2, 20), flat.toScalaIterator.take(4).toList)
    assertEquals(2, pulled)

  @Test
  def `to with the KotlinSequence factory builds a re-iterable kotlin Sequence`(): Unit =
    val seq: kotlin.sequences.Sequence[Int] = List(1, 2, 3).to(KotlinSequence)
    assertEquals(List(1, 2, 3), seq.toScalaIterator.toList)
    assertEquals(List(1, 2, 3), seq.toScalaIterator.toList)
    assertEquals(List(2, 4), Iterator(1, 2).map(_ * 2).to(KotlinSequence).toScalaIterator.toList)
