package kettle.consumer.kodein

import org.kodein.di.*

object UnboundProbe:
  def bindGeneric[T](b: DI.Builder, value: T): Unit =
    bindSingleton[T](b)(null, null, false, _ => value)

  def run: String = "unused"
