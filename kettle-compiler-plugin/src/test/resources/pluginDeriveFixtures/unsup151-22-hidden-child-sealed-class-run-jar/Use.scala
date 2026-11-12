package kettle.consumer

import kettle.sample.{Expr, Exprs, Num}

object Use {
  def label(e: Expr): String = e match {
    case n: Num => "num" + n.value
    case _ => "other"
  }

  def run: String = label(Exprs.num()) + "," + label(Exprs.cached())
}
