package kettle.consumer.i63ctl

import kettle.sample.Visible

object Consumer {
  def run: String = Visible(5).v.toString
}
