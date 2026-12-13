package kettle.consumer.koin.single

import org.koin.core.context.GlobalContext
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.core.parameter.ParametersHolder

final class Greeting(val message: String)
final class Banner(val text: String)

object SingleProbe:
  def run: String =
    val module = new Module()
    module.single[Greeting](definition = (_: Scope, _: ParametersHolder) => new Greeting("hello from scala"))
    module.factory[Banner](definition = (scope: Scope, _: ParametersHolder) => new Banner(scope.get[Greeting]().message))
    GlobalContext.startKoin { (a: org.koin.core.KoinApplication) =>
      a.modules(module)
      ()
    }
    try
      val koin = GlobalContext.get()
      val first: Greeting = koin.get[Greeting]()
      val second: Greeting = koin.get[Greeting]()
      val scope = koin.scopeRegistry.rootScope
      val banner: Banner = scope.get[Banner]()
      val fresh = banner ne scope.getOrNull[Banner]()
      val injected: Greeting = scope.inject[Greeting]().getValue
      s"${first.message}|${first eq second}|${banner.text}|$fresh|${injected eq first}"
    finally GlobalContext.stopKoin()
