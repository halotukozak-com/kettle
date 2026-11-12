package kettle.consumer

import kettle.sample.Holder

object Use {
  def describe(k: Holder.Kind): String = k match {
    case Holder.Kind.A => "first"
    case Holder.Kind.B => "second"
  }

  def run: String =
    Holder.Kind.B.tag + Holder.Kind.A.weight.toString + "|" +
      Holder.Kind.values.map(describe).mkString(",") + "|" + Holder.Kind.valueOf("B").ordinal.toString
}
