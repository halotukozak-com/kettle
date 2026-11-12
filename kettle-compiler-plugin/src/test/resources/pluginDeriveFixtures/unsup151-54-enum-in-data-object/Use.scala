package kettle.consumer

import kettle.sample.Registry

object Use {
  def describe(m: Registry.Mode): String = m match {
    case Registry.Mode.FAST => "f"
    case Registry.Mode.SLOW => "s"
  }

  def run: String =
    Registry.Mode.values.map(m => describe(m) + m.label).mkString(",") + "|" + Registry.Mode.SLOW.ordinal.toString
}
