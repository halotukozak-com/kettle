package kettle.consumer.hostedclass

import kettle.hostedclass.*

object Consumer {
  def run: String = Widget.make().d.toString
}
