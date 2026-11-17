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
