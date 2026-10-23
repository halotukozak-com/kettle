package kettle.consumer.koin.qualifier
import org.koin.core.context.GlobalContext
import org.koin.core.qualifier.QualifierKt
import kettle.koinglue.{Greeter, KoinGlueKt}
object QualifierProbe:
  def run: String =
    GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
      a.modules(KoinGlueKt.buildGreeterModule())
      ()
    })
    try
      val koin = GlobalContext.get()
      val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
      val g: Greeter = koin.get(kClass, QualifierKt.named("alt"), null)
      g.getMessage
    finally
      GlobalContext.stopKoin()
