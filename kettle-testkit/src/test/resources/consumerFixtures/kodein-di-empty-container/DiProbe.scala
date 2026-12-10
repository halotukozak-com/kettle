package kettle.consumer.kodein

import org.kodein.di.DI

object DiProbe:
  def run: String =
    val di = DI(false, b => ())
    di.container.tree.bindings.size.toString
