package kettle.consumer.koin.staticonly
import org.koin.java.KoinJavaComponent
import org.koin.core.context.GlobalContext
import kettle.koinglue.{Greeter, KoinGlueKt}
object KoinJavaComponentProbe:
  def run: String =
    GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
      a.modules(KoinGlueKt.buildGreeterModule())
      ()
    })
    try
      val clazz = classOf[Greeter]
      val got: Greeter = KoinJavaComponent.get(clazz)
      val gotOrNull: Greeter = KoinJavaComponent.getOrNull(clazz)
      val injected: Greeter = KoinJavaComponent.inject(clazz).getValue().asInstanceOf[Greeter]
      val injectedOrNull: Greeter = KoinJavaComponent.injectOrNull(clazz).getValue().asInstanceOf[Greeter]
      val koin = KoinJavaComponent.getKoin()
      got.getMessage + "|" + gotOrNull.getMessage + "|" + injected.getMessage + "|" +
        injectedOrNull.getMessage + "|" + (koin != null).toString
    finally
      GlobalContext.stopKoin()
