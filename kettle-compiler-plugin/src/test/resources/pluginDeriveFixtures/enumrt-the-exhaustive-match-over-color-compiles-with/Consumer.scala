package kettle.consumer.roundtrip
import kettle.sample.*

object ColorConsumer:
  def run: String =
    val c: Color = Color.RED
    val vs = Color.values.length
    val v = Color.valueOf("GREEN")
    val f = Color.fromOrdinal(2)
    val o = c.ordinal
    val m = c match { case Color.RED => "r"; case Color.GREEN => "g"; case Color.BLUE => "b" }
    List("vs=" + vs, "v=" + v, "f=" + f, "o=" + o, "m=" + m).mkString(";")
