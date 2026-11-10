package kettle.consumer.relocation

object CfgDefaultReferenceProbe:
  def run: String =
    val d: AnyRef = kettle.sample.Cfg.Default
    d.getClass.getName + "|" + (d eq classOf[kettle.sample.Cfg].getField("Default").get(null)) + "|" + d.asInstanceOf[kettle.sample.Cfg].tag
