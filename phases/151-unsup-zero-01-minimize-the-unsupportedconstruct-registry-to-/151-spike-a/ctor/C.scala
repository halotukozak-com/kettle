package q
// (a) Scala-declared class mirroring Kotlin's two JVM-visible arities, delegating to Kotlin directly
class LabeledS(val a: Int, val b: Int):
  def this(a: Int) = this(a, -1)
  def this(a: Int, b: Int, c: Int) = this(a, b + c)
  override def toString = s"LabeledS($a,$b)"
// (b) companion apply overloads reaching the Kotlin classes
object Reach:
  def one(a: Int): p.Labeled = new p.Labeled(a)
  def two(a: Int, b: Int): p.Labeled = new p.Labeled(a, b)
  def l2a(a: Int): p.Labeled2 = new p.Labeled2(a, null, 2, null)
  def l2b(a: Int, c: String): p.Labeled2 = new p.Labeled2(a, c)
  def l2c(a: Int, b: Int): p.Labeled2 = new p.Labeled2(a, b, null, 4, null)
  def l2d(a: Int, b: Int, c: String): p.Labeled2 = new p.Labeled2(a, b, c)
  // a Scala class with a defaulted auxiliary constructor (single overload carrying defaults)
class DefAux(val a: Int):
  var b: Int = -1
  def this(a: Int, b: Int = 0) =
    this(a)
    this.b = b
  override def toString = s"DefAux($a,$b)"
object Main:
  def main(args: Array[String]): Unit =
    println(Reach.one(1)); println(Reach.two(1, 2))
    println(Reach.l2a(1)); println(Reach.l2b(1, "q")); println(Reach.l2c(1, 2)); println(Reach.l2d(1, 2, "w"))
    println(new DefAux(1)); println(new DefAux(1, 2))
    println(new LabeledS(1)); println(new LabeledS(1, 2)); println(new LabeledS(1, 2, 3))
