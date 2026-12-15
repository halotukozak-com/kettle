package kettle.consumer.defaultsameerasure

import kettle.sample.{Box, Printer, render}

object Consumer {
  def run: String =
    List(
      render(new Box[Int](7), new Box[String]("x"), "all"),
      render(new Box[Int](7), "ints"),
      render(new Box[String]("y"), "strings"),
      new Printer().print(new Box[Int](8), "ints"),
      new Printer().print(new Box[String]("z"), "strings")
    ).mkString("|")
}
