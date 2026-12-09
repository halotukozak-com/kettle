package kettle.consumer.objval

import kettle.sample.*

class ScalaHandler extends Handler:
  def handle(r: Registry.type, s: Registry.Sub.type, d: Registry.Sub.Deeper.type, e: Registry.Entry): String =
    s"scala ${r.name} ${s.hello()} ${d.tag} ${e.id}"
  def pick(): Registry.Sub.Deeper.type = Registry.Sub.Deeper

class ScalaSink extends Registry.Sink:
  def take(e: Registry.Entry): String = s"scala sink ${e.id}"

object NestedConsumer:
  private def row(name: String)(value: => Any): Unit =
    try println(s"$name: $value")
    catch
      case e: Exception => println(s"$name: THREW $e")
      case e: LinkageError => println(s"$name: THREW $e")

  private def stateName(s: Registry.State): String = s match
    case Registry.State.Idle => "idle"
    case Registry.State.Busy(job) => s"busy $job"

  private def signalName(s: Registry.Signal): String = s match
    case Registry.Go => "go"
    case Registry.Stop => "stop"

  private def imported: String =
    import Registry.{Entry, Sub}
    val e: Entry = new Entry(9)
    s"${e.show()} ${Sub.hello()}"

  def run(): Unit =
    row("identity")(identities(Registry, Registry.Sub, Registry.Sub.Deeper, Registry.Marker))
    row("members")(Registry.name + " " + Registry.describe(new Registry.Entry(1)) + " " + Registry.mode() + " " + Registry.sub().hello())
    row("deep")(Registry.Sub.Deeper.tag + " " + new Registry.Sub.Deeper.Leaf(4).n)
    row("nested types")(sums(new Registry.Entry(1), Registry.Row(2), new Registry.Box("b"), Registry.Mode.FAST, new Registry.Sub.Deeper.Leaf(5)))
    row("data row")(Registry.Row(7) match { case Registry.Row(id) => id })
    row("enum")(Registry.Mode.values.map(_.toString).mkString(","))
    row("data object")(Registry.Marker)
    row("sealed class")(state(Registry.State.Idle) + " " + state(Registry.State.Busy(2)) + " " + stateName(Registry.State.Idle))
    row("sealed interface")(signal(Registry.Go) + " " + signal(Registry.Stop) + " " + signalName(Registry.Go))
    row("scala override")(runHandler(new ScalaHandler))
    row("kotlin impl")(runHandler(new KotlinHandler) + " " + new KotlinHandler().handle(Registry, Registry.Sub, Registry.Sub.Deeper, new Registry.Entry(8)))
    row("scala sink")(sink(new ScalaSink))
    row("import")(imported)
    row("reflection")(reflection())
