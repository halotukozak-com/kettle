package kettle.consumer

final class Num(val n: Int) extends java.lang.Comparable[Num] {
  def compareTo(o: Num): Int = n - o.n
}

object RunSorter {
  def run: Int = new kettle.sample.Sorter[Num](new Num(9)).pick(new Num(4))
}
