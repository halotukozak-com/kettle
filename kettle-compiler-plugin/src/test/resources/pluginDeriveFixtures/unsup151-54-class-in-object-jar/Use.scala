package kettle.consumer

import kettle.sample.Holder

object Use {
  def tagOf(t: Holder.Tag): String = t.id()

  def run: String = new Holder.Row(21).twice().toString + "|" + tagOf(new Holder.Named("x"))
}
