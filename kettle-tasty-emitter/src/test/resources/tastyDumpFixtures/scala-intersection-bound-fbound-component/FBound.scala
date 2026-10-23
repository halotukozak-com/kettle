package kettle.ref

object FBound:
  def maxOf[T <: Comparable[T] & java.io.Serializable](x: T, y: T): T =
    if x.compareTo(y) >= 0 then x else y
