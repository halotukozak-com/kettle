package kettle.consumer
import kettle.trailingblock.*
object TrailingBlockConsumer:
  def run: String =
    val all = build { (b: Builder) => b.add("x") }
    val withPrefix = build("p", (b: Builder) => b.add("y"))
    val section = new Builder().section { (b: Builder) => b.add("inner") }
    s"$all|$withPrefix|${section.render()}|${describeRun("r")}"
