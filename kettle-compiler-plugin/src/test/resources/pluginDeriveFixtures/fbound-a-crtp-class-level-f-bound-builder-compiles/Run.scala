package kettle.consumer

final class Leaf(n: Int) extends kettle.sample.Builder[Leaf](n)

object RunBuilder {
  def run: Int = new kettle.sample.Builder[kettle.sample.Counter](2).total(new kettle.sample.Counter(3))
  def inherited: Int = new kettle.sample.Counter(3).total(new kettle.sample.Counter(4))
  def scalaSide: Int = new Leaf(1).total(new Leaf(10))
  def all: String = run.toString + "|" + inherited.toString + "|" + scalaSide.toString
}
