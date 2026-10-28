package kettle.consumer.dataobj

import kettle.dataobj.{Dot, Line, Shape2}

object Shape2Consumer {
  private def describe(s: Shape2): String = s match {
    case Dot => "dot"
    case Line(n) => s"line($n)"
  }
  def run(): String = describe(Dot) + "|" + describe(Line(3))
}
