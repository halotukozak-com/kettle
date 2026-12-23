// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Koin core is started on its own; the Ktor plugin needs an application engine,
// which is no part of this module, so only what does not need one is called.
import org.koin.core.KoinApplication
import org.koin.ktor.plugin.*

@main def use(): Unit =
  assert(KOIN_KEY == "KOIN")
  val application = KoinApplication.init()
  val koin = application.koin
  assert(koin.getAll[Object]().isEmpty)
  application.close()
  println("koin-ktor: ok")
