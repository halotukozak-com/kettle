package kettle.consumer.unsignedshape2b

object Consumer {
  def rawBigToString: String = kettle.sample.bigUIntN().toString

  def dispatchedCompare: Int = {
    val x = kettle.sample.bigUIntN()
    val y = kettle.sample.smallUIntN()
    x.compareTo(y)
  }

  def run: String = List(rawBigToString, dispatchedCompare).mkString(",")
}
