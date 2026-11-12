import spike.{Listener, VaKt}

// (1) non-last vararg as Array on the original position
object NonLast:
  def f(xs: Array[String], flag: Boolean): Unit = ()
  def joined(xs: Array[String], flag: Boolean): String = xs.mkString("|") + flag
  def lead(xs: Array[Int], z: Int): Int = xs.length + z

// (2) primitive trailing vararg: Array encoding vs Seq encoding plus forwarder
object PrimArray:
  def of(b: Array[Byte]): Int = b.length
object PrimSeq:
  def of(b: Byte*): Int =
    val arr = new Array[Byte](b.length)
    b.copyToArray(arr)
    VaKt.of(arr*)

// (3) interface implementation
class ImplArray extends Listener:
  val seen = collection.mutable.ArrayBuffer.empty[String]
  def listen(t: Array[? <: String]): Unit = seen ++= t
  def leadListen(t: Array[String], l: Int): Unit = seen ++= t.map(_ + l)

object Main:
  def main(args: Array[String]): Unit =
    NonLast.f(Array("a"), true)
    println(NonLast.joined(Array("a", "b"), true))
    println(VaKt.joined(Array("a", "b"), true))
    println(NonLast.lead(Array(1, 2), 3))
    println(PrimArray.of(Array[Byte](1, 2, 3)))
    println(PrimSeq.of(1.toByte, 2.toByte))
    val i = new ImplArray
    VaKt.drive(i)
    println(i.seen.mkString(","))

// derived-interface analogues: what a derived Scala trait would erase to
trait DerivedArray:
  def listen(t: Array[String]): Unit
trait DerivedSeq:
  def listen(t: String*): Unit
