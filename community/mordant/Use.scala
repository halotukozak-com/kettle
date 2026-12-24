// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A widget is rendered to a string by a terminal that prints no colors.
import com.github.ajalt.mordant.rendering.AnsiLevel
import com.github.ajalt.mordant.terminal.Terminal
import com.github.ajalt.mordant.widgets.Text

@main def use(): Unit =
  val terminal = new Terminal(AnsiLevel.NONE)
  assert(terminal.render(new Text("hello mordant")) == "hello mordant")
  println("mordant: ok")
