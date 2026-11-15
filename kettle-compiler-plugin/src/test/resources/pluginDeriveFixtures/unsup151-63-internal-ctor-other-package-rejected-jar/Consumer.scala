package kettle.other

import kettle.sample.UserId

object Consumer {
  def run: String = UserId("x").v
}
