package kettle.consumer.anyparam
import kettle.sample.{Meters, Printer, describe}

object Consumer:
  def run: String =
    val p = Printer()
    List(
      describe("x"),
      describe(7),
      describe(Meters(2.5)),
      p.print("y"),
      p.print(8),
      p.print(Meters(3.5)),
      p.printNullable(null),
      p.printNullable("z")
    ).mkString("|")
