package kettle.consumer.relocation

object CfgReducedArityProbe:
  def run: String =
    val c = kettle.sample.Cfg(3)
    c.tag + ":" + c.width
