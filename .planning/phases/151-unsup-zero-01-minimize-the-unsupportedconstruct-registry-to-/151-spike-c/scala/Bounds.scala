package spike

class Paired[A, B <: Comparable[A]](val a: A, val b: B):
  def both(): String = a.toString + b.toString

class Ranked[T <: Comparable[T] & java.io.Serializable](val t: T):
  def one(): T = t
  def cmp(o: T): Int = t.compareTo(o)

object Fns:
  def pick[T <: Comparable[T] & java.io.Serializable](x: T, y: T): T = if x.compareTo(y) >= 0 then x else y
  def pickRev[T <: java.io.Serializable & Comparable[T]](x: T, y: T): T = if x.compareTo(y) >= 0 then x else y
