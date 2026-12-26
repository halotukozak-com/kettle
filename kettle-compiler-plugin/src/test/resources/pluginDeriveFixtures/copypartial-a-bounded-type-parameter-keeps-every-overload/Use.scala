package kettle.consumer

import kettle.sample.{EventAndArgument, Tick}

object Use {
  def run: String =
    val base = EventAndArgument(Tick("a"), "x")
    val moved = base.copy(Tick("b"))
    val rearg = base.copy(argument = "y")
    List(moved.event.name + moved.argument, rearg.event.name + rearg.argument).mkString("|")
}
