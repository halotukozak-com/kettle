package kettle.consumer

import kettle.sample.*

object Run {
  def run: String =
    List(inlined("a"), plain("b"), new Holder().inlined("c"), new Holder().plain("d"), Picker.inlined("e")).mkString("|")
}
