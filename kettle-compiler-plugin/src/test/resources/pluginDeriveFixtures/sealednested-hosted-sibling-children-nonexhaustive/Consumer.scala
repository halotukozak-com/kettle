package kettle.consumer.hostedsiblingbad

import kettle.sample.Accumulator

object Consumer:
  def describe(v: Accumulator.Value[Int]): String = v match
    case _: Accumulator.Ok[?] => "ok:" + v.value
