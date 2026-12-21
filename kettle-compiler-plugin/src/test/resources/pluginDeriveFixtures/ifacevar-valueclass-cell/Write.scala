package kettle.consumer.ifacevarvc

import kettle.sample.{Id, IdCell}

object Write {
  def run: String = {
    val c = new IdCell()
    c.value = Id("b")
    c.value.raw
  }
}
