package kettle.consumer.nullableduration

import kettle.sample.*

object Consumer:
  def run: String =
    val pinger = new Pinger
    val before = pinger.interval == null
    pinger.interval = null
    s"$before:${pinger.interval == null}:${pinger.millis}"
