package kettle.ref

class Builder[T <: Builder[T]](val count: Int):
  def total(other: T): Int = count + other.count

final class Counter(n: Int) extends Builder[Counter](n)

object BuilderProbe:
  def run: Int = new Builder[Counter](2).total(new Counter(3))
