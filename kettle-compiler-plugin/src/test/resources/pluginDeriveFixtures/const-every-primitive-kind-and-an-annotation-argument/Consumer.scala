package kettle.consumer.const4

import kettle.const4.*

object Consumer {
  def run: String =
    val b: Byte = Consts.BYTE
    val s: Short = Consts.SHORT
    val i: Int = Consts.INT
    val l: Long = Consts.LONG
    val f: Float = Consts.FLOAT
    val d: Double = Consts.DOUBLE
    val z: Boolean = Consts.BOOL
    val c: Char = Consts.CHAR
    val t: String = Consts.TEXT
    s"$b|$s|$i|$l|$f|$d|$z|$c|$t|${Annotated().limit()}"
}
