// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A command with a subcommand parses its arguments, and a bad
// argument is reported as a usage error.
import com.github.ajalt.clikt.core.*

class Greet extends CoreCliktCommand:
  override def run(): Unit = ()

@main def use(): Unit =
  val root = new CoreNoOpCliktCommand()
  val greet = new Greet()
  val tree = root.subcommands(greet)
  assert(tree.registeredSubcommands().size == 1)

  tree.parse(java.util.List.of("greet"))

  val failure =
    try
      tree.parse(java.util.List.of("--unknown"))
      None
    catch case e: UsageError => Some(e)
  assert(failure.isDefined)
  println("clikt: ok")
