package kettle.consumer.positionaldefaults

object Consumer:
  def run: String =
    val block: kotlin.jvm.functions.Function0[String] = () => "x"
    List(
      tag(9, block),
      triple(9, block),
      triple(9, 8, block),
      new Range(5, "r").render(),
      new Range(0, 1, "s").shift(7, block),
    ).mkString("|")
