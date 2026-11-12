package kettle.consumer.relocation

object CfgFullArityProbe:
  def run: String =
    val base = kettle.sample.Cfg(0)
    val c = kettle.sample.Cfg(base, 4, (sb: java.lang.StringBuilder) => { sb.append("!"); () })
    c.tag + ":" + c.width
