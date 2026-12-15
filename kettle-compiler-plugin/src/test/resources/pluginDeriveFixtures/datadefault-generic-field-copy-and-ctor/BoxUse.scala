package kettle.consumer.datadefault

object BoxUse {
  def run: Int = {
    val b = new kettle.sample.Box[Int](3)
    val c = b.copy(item = 4)
    c.item + c.label.length
  }
}
