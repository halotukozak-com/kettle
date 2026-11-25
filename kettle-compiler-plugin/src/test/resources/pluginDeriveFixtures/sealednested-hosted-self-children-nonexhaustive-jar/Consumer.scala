package kettle.consumer.hostedselfbad

import kettle.sample.Breaker

object Consumer:
  def describe(s: Breaker.State): String = s match
    case c: Breaker.State.Closed => "closed"
    case o: Breaker.State.Open   => "open"
