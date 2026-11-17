package kettle.consumer.aliases

import kettle.sample.{Name, Slot, Wrapped, describe, stillWorks}

object Consumer {
  def run: String = {
    val name: Name = Wrapped("n")
    val slot: Slot[Int] = Wrapped(7)
    List(stillWorks(), describe(name), slot.value + 1).mkString("|")
  }
}
