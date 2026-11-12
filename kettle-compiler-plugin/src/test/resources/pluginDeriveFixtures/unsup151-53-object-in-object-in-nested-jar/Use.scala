package kettle.consumer

import kettle.sample.Outer

object Use {
  def run: String = Outer.Mid.A.a.toString + "|" + Outer.Mid.A.B.b.toString
}
