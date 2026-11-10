package kettle.consumer.unsignedshape2

object Consumer {
  def rawBig: Int = kettle.sample.bigUInt()
  def rawSmall: Int = kettle.sample.smallUInt()

  // UInt erases to a bare Int at this direct position, so Scala's own signed `<` runs here and
  // answers true; the real unsigned answer would be false.
  def directLess: Boolean = {
    val x = kettle.sample.bigUInt()
    val y = kettle.sample.smallUInt()
    x < y
  }

  def run: String = List(rawBig, rawSmall, directLess).mkString(",")
}
