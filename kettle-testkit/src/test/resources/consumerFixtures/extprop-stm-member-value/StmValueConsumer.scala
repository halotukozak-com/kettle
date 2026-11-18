package kettle.consumer.extprop

import arrow.fx.stm.*
import arrow.fx.stm.internal.STMFrame

object StmValueConsumer {
  def run(): String = {
    val stm: STM = new STMFrame(null)
    val variable = new TVar[Int](5)
    import stm.*
    variable.value.toString
  }
}
