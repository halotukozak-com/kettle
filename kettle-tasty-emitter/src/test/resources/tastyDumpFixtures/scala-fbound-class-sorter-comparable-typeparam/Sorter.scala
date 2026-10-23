package kettle.ref

class Sorter[T <: Comparable[T]](val value: T):
  def pick(other: T): Int = value.compareTo(other)
