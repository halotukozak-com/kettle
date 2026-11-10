package kettle.consumer.relocation

object PlainControlProbe:
  def run: String =
    val p = kettle.sample.Plain("abc")
    p.n.toString + "|" + new kettle.sample.Plain(7).n
