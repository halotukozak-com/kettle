package kettle.consumer.defaultclashfamilies

import kettle.sample.build

object Consumer {
  def run: String = List(build("r"), build("recv", "r")).mkString("|")
}
