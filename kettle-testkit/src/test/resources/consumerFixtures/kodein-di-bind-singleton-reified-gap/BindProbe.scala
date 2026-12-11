package kettle.consumer.kodein

import org.kodein.di.*

object BindProbe:
  def run: String =
    val di = DI(false, b => bindSingleton[String](b)(null, null, false, _ => "hello"))
    di.container.tree.bindings.size.toString
