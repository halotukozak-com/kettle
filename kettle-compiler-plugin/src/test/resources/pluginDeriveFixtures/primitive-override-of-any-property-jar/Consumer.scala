package kettle.consumer.primoverride

import kettle.sample.*

object Consumer {
  def run: String = {
    val b: Boolean = BooleanNode(true).value
    val l: Long = LongNode(7L).value
    val d: Double = DoubleNode(1.5).value
    val viaBase: PrimitiveNode = LongNode(9L)
    List(b, l, d, StringNode("s").value, viaBase.value).mkString("|")
  }
}
