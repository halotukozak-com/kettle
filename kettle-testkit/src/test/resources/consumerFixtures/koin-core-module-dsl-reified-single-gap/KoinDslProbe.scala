package kettle.consumer.koin

import org.koin.core.module.Module
import org.koin.dsl.{koinApplication, module}

final class Kettle(val water: String)

object KoinDslProbe:
  def run: String =
    val teaModule = module((m: Module) =>
      m.single[Kettle]() { (_, _) => Kettle("boiling") }
      ())
    val app = koinApplication(a =>
      a.modules(teaModule)
      ())
    try app.koin.get[Kettle]().water
    finally app.close()
