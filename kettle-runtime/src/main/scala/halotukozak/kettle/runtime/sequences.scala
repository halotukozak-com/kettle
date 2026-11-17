package halotukozak.kettle.runtime

import kotlin.sequences.Sequence
import scala.jdk.CollectionConverters.*

// Explicit conversions between kotlin.sequences.Sequence and the Scala iteration types. There are no implicit
// conversions: call the extension where the conversion is wanted.

extension [A](sequence: Sequence[A]) {
  /** A view over the sequence's own iterator; a Kotlin sequence that can only be iterated once stays one-shot. */
  def toScalaIterator: Iterator[A] = sequence.iterator().asScala

  /** Lazy and memoized, so elements are pulled from the sequence only as the list is traversed. */
  def toLazyList: LazyList[A] = LazyList.from(toScalaIterator)
}

extension [A](iterator: Iterator[A])
  /** A one-shot sequence: it can be iterated once, because the underlying Iterator is consumed. */
  def toKotlinSequence: Sequence[A] = () => iterator.asJava

extension [A](iterable: Iterable[A])
  /** A re-iterable sequence: every iteration starts from the beginning of the collection. */
  def toKotlinSequence: Sequence[A] = () => iterable.iterator.asJava
