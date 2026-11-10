package kettle.consumer.deleg

import kettle.deleg.*

object UserIface {
  def run: String = {
    val g = new LoudGreeter(new PoliteGreeter())
    g.uses = 4
    g.greet("K") + "|" + g.salutation + "|" + g.uses
  }
}
