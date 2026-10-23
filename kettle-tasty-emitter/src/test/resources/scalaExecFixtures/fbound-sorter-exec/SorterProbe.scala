package kettle.ref

class Sorter[T <: Comparable[T]](val value: T):
  def pick(other: T): Int = value.compareTo(other)

final class Num(val n: Int) extends Comparable[Num]:
  def compareTo(o: Num): Int = n - o.n

object SorterProbe:
  def run: Int = new Sorter[Num](new Num(9)).pick(new Num(4))
