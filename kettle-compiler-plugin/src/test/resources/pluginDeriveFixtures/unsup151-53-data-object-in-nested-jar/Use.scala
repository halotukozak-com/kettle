package kettle.consumer

import kettle.sample.Outer

object Use {
  def run: String = Outer.Mid.Tok.tag() + "|" + Outer.Mid.Tok.n.toString
}
