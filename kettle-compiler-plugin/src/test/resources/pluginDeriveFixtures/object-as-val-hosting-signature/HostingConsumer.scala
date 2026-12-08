package kettle.consumer.objval

import kettle.sample.*

object HostingConsumer:
  private def row(name: String)(value: => Any): Unit =
    try println(s"$name: $value")
    catch
      case e: Exception => println(s"$name: THREW $e")
      case e: LinkageError => println(s"$name: THREW $e")

  def run(): Unit =
    row("entry")(new Registry.Entry(1).id)
    row("identity")(isRegistry(Registry))
    row("parameter")(registrySize(Registry))
