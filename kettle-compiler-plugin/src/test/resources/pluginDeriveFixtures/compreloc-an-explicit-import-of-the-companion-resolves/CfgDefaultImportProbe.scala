package kettle.consumer.relocation

import kettle.sample.Cfg.Default

object CfgDefaultImportProbe:
  def run: String =
    val d: AnyRef = Default
    d.getClass.getName + "|" + d.asInstanceOf[kettle.sample.Cfg].tag
