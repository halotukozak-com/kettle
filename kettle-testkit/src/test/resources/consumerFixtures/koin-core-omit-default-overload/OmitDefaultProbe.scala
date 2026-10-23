package kettle.consumer.koin.omitdefault
import org.koin.core.context.GlobalContext
import kettle.koinglue.{Greeter, KoinGlueKt}
object OmitDefaultProbe:
  def run: String =
    GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
      a.modules(KoinGlueKt.buildGreeterModule())
      ()
    })
    try
      val koin = GlobalContext.get()
      val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
      val shortest: Greeter = koin.get(kClass)
      val explicit: Greeter = koin.get(kClass, null, null)
      shortest.getMessage + "|" + (shortest == explicit).toString
    finally
      GlobalContext.stopKoin()
