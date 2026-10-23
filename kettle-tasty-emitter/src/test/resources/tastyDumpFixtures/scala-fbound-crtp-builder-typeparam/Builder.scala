package kettle.ref

class Builder[T <: Builder[T]](val count: Int):
  def total(other: T): Int = count + other.count
