package lib
object Lib:
  def size(a: Array[?]): Int = a.length
  def sizeStar(a: Array[? <: AnyRef]): Int = a.length
  def sizeBoth(a: Array[? >: Null <: AnyRef]): Int = a.length
  def first[T](a: Array[T]): T = a(0)
  type Pair[A] = (A, A)
  type Box[A] = List[A]
  type Fn[A, B] = A => B
  def useAlias(p: Pair[Int]): Int = p._1 + p._2
  def useBox(b: Box[String]): Int = b.size
  def useFn(f: Fn[Int, String]): String = f(1)
  @scala.annotation.targetName("parses empty input")
  def parsesEmptyInput(): Int = 42
  @scala.annotation.targetName("plus-LRDsOJo")
  def plus(a: Int): Int = a + 1
  @scala.annotation.targetName("a.b")
  def dotted(): Int = 7
