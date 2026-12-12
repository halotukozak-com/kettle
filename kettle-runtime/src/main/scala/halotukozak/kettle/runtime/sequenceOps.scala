package halotukozak.kettle.runtime

import kotlin.sequences.Sequence
import scala.jdk.CollectionConverters.*

// Scala-collection-style operations on kotlin.sequences.Sequence, as explicit extensions. The lazy ones return a
// Sequence and pull nothing until it is iterated; the terminal ones pull only as far as they need.

private def through[A, B](sequence: Sequence[A])(f: Iterator[A] => Iterator[B]): Sequence[B] =
  () => f(sequence.toScalaIterator).asJava

extension [A](sequence: Sequence[A]) {
  def filter(p: A => Boolean): Sequence[A] = through(sequence)(_.filter(p))
  def filterNot(p: A => Boolean): Sequence[A] = through(sequence)(_.filterNot(p))
  def withFilter(p: A => Boolean): Sequence[A] = filter(p)
  def collect[B](pf: PartialFunction[A, B]): Sequence[B] = through(sequence)(_.collect(pf))
  def take(n: Int): Sequence[A] = through(sequence)(_.take(n))
  def drop(n: Int): Sequence[A] = through(sequence)(_.drop(n))
  def takeWhile(p: A => Boolean): Sequence[A] = through(sequence)(_.takeWhile(p))
  def dropWhile(p: A => Boolean): Sequence[A] = through(sequence)(_.dropWhile(p))
  def slice(from: Int, until: Int): Sequence[A] = through(sequence)(_.slice(from, until))
  def zip[B](that: Sequence[B]): Sequence[(A, B)] = through(sequence)(_.zip(that.toScalaIterator))
  def zipWithIndex: Sequence[(A, Int)] = through(sequence)(_.zipWithIndex)
  def concat(that: Sequence[A]): Sequence[A] = through(sequence)(_ ++ that.toScalaIterator)
  def ++(that: Sequence[A]): Sequence[A] = concat(that)
  def appended(elem: A): Sequence[A] = through(sequence)(_ ++ Iterator.single(elem))
  def prepended(elem: A): Sequence[A] = through(sequence)(Iterator.single(elem) ++ _)
  def distinct: Sequence[A] = through(sequence)(_.distinct)
  def scanLeft[B](z: B)(op: (B, A) => B): Sequence[B] = through(sequence)(_.scanLeft(z)(op))
  def tapEach(f: A => Unit): Sequence[A] = through(sequence)(_.map { a => f(a); a })
  def flatten[B](using ev: A <:< Sequence[B]): Sequence[B] = through(sequence)(_.flatMap(a => ev(a).toScalaIterator))
  def grouped(n: Int): Sequence[Seq[A]] = through(sequence)(_.grouped(n))

  def foreach(f: A => Unit): Unit = sequence.toScalaIterator.foreach(f)
  def foldLeft[B](z: B)(op: (B, A) => B): B = sequence.toScalaIterator.foldLeft(z)(op)
  def reduce(op: (A, A) => A): A = sequence.toScalaIterator.reduce(op)
  def reduceOption(op: (A, A) => A): Option[A] = sequence.toScalaIterator.reduceOption(op)
  def exists(p: A => Boolean): Boolean = sequence.toScalaIterator.exists(p)
  def forall(p: A => Boolean): Boolean = sequence.toScalaIterator.forall(p)
  def find(p: A => Boolean): Option[A] = sequence.toScalaIterator.find(p)
  def count(p: A => Boolean): Int = sequence.toScalaIterator.count(p)
  def headOption: Option[A] = sequence.toScalaIterator.nextOption()
  def lastOption: Option[A] = sequence.toScalaIterator.foldLeft(Option.empty[A])((_, a) => Some(a))
  def isEmpty: Boolean = !sequence.iterator().hasNext
  def nonEmpty: Boolean = !isEmpty
  def min(using ord: Ordering[A]): A = sequence.toScalaIterator.min
  def max(using ord: Ordering[A]): A = sequence.toScalaIterator.max
  def sum(using num: Numeric[A]): A = sequence.toScalaIterator.sum
  def mkString: String = sequence.toScalaIterator.mkString
  def mkString(sep: String): String = sequence.toScalaIterator.mkString(sep)
  def mkString(start: String, sep: String, end: String): String = sequence.toScalaIterator.mkString(start, sep, end)
  def toList: List[A] = sequence.toScalaIterator.toList
  def toVector: Vector[A] = sequence.toScalaIterator.toVector
  def toSet: Set[A] = sequence.toScalaIterator.toSet
  def toMap[K, V](using ev: A <:< (K, V)): Map[K, V] = sequence.toScalaIterator.toMap
}
