package kettle.consumer.koin.single

import org.koin.core.context.GlobalContext
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.core.parameter.ParametersHolder

final class Greeting(val message: String)

object SingleProbe:
  def run: String =
    val module = new Module()
    module.single[Greeting](definition = (_: Scope, _: ParametersHolder) => new Greeting("hello from scala"))
    GlobalContext.startKoin { (a: org.koin.core.KoinApplication) =>
      a.modules(module)
      ()
    }
    try
      val koin = GlobalContext.get()
      val first: Greeting = koin.get[Greeting]()
      val second: Greeting = koin.get[Greeting]()
      s"${first.message}|${first eq second}"
    finally GlobalContext.stopKoin()
