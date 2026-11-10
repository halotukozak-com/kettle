package kettle.consumer.deleg

import kettle.deleg.*

object IntCellDeleg {
  def run: String = { val c = new IntCell(new IntCellImpl()); c.value = 7; "" + c.value }
}
