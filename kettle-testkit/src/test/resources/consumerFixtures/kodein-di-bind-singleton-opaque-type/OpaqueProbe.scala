package kettle.consumer.kodein

import org.kodein.di.*

object Ids:
  opaque type Id = Int

object OpaqueProbe:
  def run: String =
    val di = DI(false, b => bindSingleton[Ids.Id](b)(null, null, false, _ => null.asInstanceOf[Ids.Id]))
    di.toString
