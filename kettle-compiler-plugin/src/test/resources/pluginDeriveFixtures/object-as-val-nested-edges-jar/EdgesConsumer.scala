package kettle.consumer.objval

import kettle.sample.*

class ScalaListener extends Config.Listener[String]:
  def on(value: String): String = s"heard $value"

object EdgesConsumer:
  private def row(name: String)(value: => Any): Unit =
    try println(s"$name: $value")
    catch
      case e: Exception => println(s"$name: THREW $e")
      case e: LinkageError => println(s"$name: THREW $e")

  private def qualified: String =
    kettle.sample.Config.kind + " " + kettle.sample.Holder.Tools.Inner.ok()

  private def wildcard: String =
    import kettle.sample.Config.*
    val b: Bounded[Integer] = new Bounded[Integer](Integer.valueOf(3))
    s"${b.value} $kind ${mode(On)}"

  def run(): Unit =
    row("sealed child hosting")(shape(Shape.Origin) + " " + new Shape.Origin.Offset(1).dx)
    row("interface object")(codec(Codec.Identity) + " " + new Codec.Identity.Config(2).level)
    row("object extending class")(base(Config) + " " + (Config.self eq Config))
    row("object in class")(tools(Holder.Tools, Holder.Tools.Inner, Holder.Middle.Deep))
    row("nested types")(offsets(new Shape.Origin.Offset(1), new Codec.Identity.Config(2), new Holder.Tools.Hammer(3), new Holder.Middle.Deep.Bottom(4)))
    row("generic")(new Config.Bounded[Integer](Integer.valueOf(5)).value)
    row("generic interface")(Config.notify(new ScalaListener, "x"))
    row("hidden child")(mode(Config.On) + " " + mode(Config.Off) + " " + mode(Config.standby()))
    row("name shared with a function")(new Duo.Item(7).id.toString + " " + Duo.Item().id + " " + Duo.items.size)
    row("qualified")(qualified)
    row("wildcard import")(wildcard)
    row("object in companion")(Holder.`Companion$Cache`.size())
