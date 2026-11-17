package halotukozak.kettle.runtime

import kotlin.sequences.Sequence
import scala.collection.{mutable, IterableFactory}
import scala.jdk.CollectionConverters.*

// Explicit conversions between kotlin.sequences.Sequence and the Scala iteration types. There are no implicit
// conversions: call the extension where the conversion is wanted.

extension [A](sequence: Sequence[A]) {
  def toScalaIterator: Iterator[A] = sequence.iterator().asScala

  def toLazyList: LazyList[A] = LazyList.from(toScalaIterator)

  /** Lazy: nothing is pulled from the source until the result is iterated. */
  def map[B](f: A => B): Sequence[B] = () => toScalaIterator.map(f).asJava

  /** Lazy: nothing is pulled from the source until the result is iterated. */
  def flatMap[B](f: A => Sequence[B]): Sequence[B] = () => toScalaIterator.flatMap(a => f(a).toScalaIterator).asJava
}

extension [A](iterator: Iterator[A])
  /** A one-shot sequence: it can be iterated once, because the underlying Iterator is consumed. */
  def toKotlinSequence: Sequence[A] = () => iterator.asJava

extension [A](iterable: Iterable[A])
  /** A re-iterable sequence: every iteration starts from the beginning of the collection. */
  def toKotlinSequence: Sequence[A] = () => iterable.iterator.asJava

/** `xs.to(KotlinSequence)` collects the elements and builds a re-iterable `kotlin.sequences.Sequence`. */
object KotlinSequence extends IterableFactory[Sequence]:
  def from[A](source: IterableOnce[A]): Sequence[A] = Vector.from(source).toKotlinSequence
  def empty[A]: Sequence[A] = Vector.empty[A].toKotlinSequence
  def newBuilder[A]: mutable.Builder[A, Sequence[A]] = Vector.newBuilder[A].mapResult(_.toKotlinSequence)
