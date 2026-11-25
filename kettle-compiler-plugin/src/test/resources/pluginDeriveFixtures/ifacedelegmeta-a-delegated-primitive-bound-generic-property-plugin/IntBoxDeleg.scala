package kettle.consumer.deleg

import kettle.deleg.*

object IntBoxDeleg {
  def run: String = { val b = new IntBox(new IntBoxImpl()); "" + b.peek() + "|" + b.v }
}
