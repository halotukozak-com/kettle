package kettle.consumer.gvcvartop

import kettle.sample.{box, current, current_=}

object Consumer {
  def run: String = {
    val before = current.v
    current = box("z")
    s"$before|${current.v}"
  }
}
