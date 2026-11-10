package kettle.consumer.relocation

object CfgFullArityFromDefaultProbe:
  def run: String =
    val c = kettle.sample.Cfg(kettle.sample.Cfg.Default.asInstanceOf[kettle.sample.Cfg], 5, (sb: java.lang.StringBuilder) => { sb.append("?"); kotlin.Unit.INSTANCE })
    c.tag + ":" + c.width
