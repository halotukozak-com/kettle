package kettle.consumer.sequence

import kotlin.sequences.Sequence
import scala.jdk.CollectionConverters.*

object IteratorProbe:
  def numbers: Sequence[Integer] = () => java.util.List.of[Integer](1, 2, 3, 4).iterator()

  def run: String =
    val doubledEvens = for
      x <- numbers.iterator().asScala
      if x % 2 == 0
    yield x * 2
    doubledEvens.toList.mkString(",")
