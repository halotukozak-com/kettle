package kettle.consumer.anyvalvarlabel

import kettle.anyvalvarlabel.*

object Consumer:
  def run(): String =
    val m = Meters(2.5)
    m.label = Label("x")
    s"${m.label.text}"
