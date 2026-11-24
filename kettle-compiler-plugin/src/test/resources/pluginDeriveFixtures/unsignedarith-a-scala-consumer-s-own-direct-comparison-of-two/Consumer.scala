package kettle.consumer.unsignedshape2

object Consumer {
  def rawBig: Int = kettle.sample.bigUInt().toString.toLong.toInt
  def rawSmall: Int = kettle.sample.smallUInt().toString.toLong.toInt

  // UInt keeps its own type at this direct position, so the comparison goes through the real unsigned
  // compareTo and answers false: 2147483648u is not less than 1u.
  def directLess: Boolean = {
    val x = kettle.sample.bigUInt()
    val y = kettle.sample.smallUInt()
    x.compareTo(y) < 0
  }

  def run: String = List(rawBig, rawSmall, directLess).mkString(",")
}
