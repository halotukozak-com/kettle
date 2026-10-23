package kettle.consumer.koin.default
import org.koin.core.context.GlobalContext
import kettle.koinglue.{Greeter, KoinGlueKt}
object DefaultProbe:
  def run: String =
    GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
      a.modules(KoinGlueKt.buildGreeterModule())
      ()
    })
    try
      val koin = GlobalContext.get()
      val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
      val g: Greeter = koin.get(kClass, null, null)
      g.getMessage
    finally
      GlobalContext.stopKoin()
