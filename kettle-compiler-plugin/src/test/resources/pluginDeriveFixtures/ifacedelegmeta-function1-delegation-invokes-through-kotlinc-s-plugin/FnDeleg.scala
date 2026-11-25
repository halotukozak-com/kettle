package kettle.consumer.deleg

import kettle.deleg.*

object FnDeleg {
  def run: String = "" + new Doubler((i: Int) => i * 2).invoke(21)
}
