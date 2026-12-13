package kettle.consumer.unrelatedchild

import kettle.sample.*

object Consumer:
  def describe(s: Shape): String = s match
    case q: Square => "square:" + q.area()
    case c: Holder.Circle => "circle:" + c.area()
    case Holder.Single => "single:" + Holder.Single.area()

  def run: String =
    List(square(2), circle(2)).map(describe).mkString(";") + "|" + describe(Holder.Single)
