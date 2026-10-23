package kettle.extref

class Box(val value: Int)

extension (b: Box)
  def double(): Int = b.value * 2
  def plus(n: Int): Int = b.value + n
  def triple: Int = b.value * 3
