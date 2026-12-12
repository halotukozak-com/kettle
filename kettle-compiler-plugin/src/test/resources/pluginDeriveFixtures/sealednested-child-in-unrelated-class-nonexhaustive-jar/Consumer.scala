package kettle.consumer.unrelatedchildbad

import kettle.sample.*

object Consumer:
  def describe(s: Shape): String = s match
    case q: Square => "square:" + q.area()
    case c: Holder.Circle => "circle:" + c.area()
