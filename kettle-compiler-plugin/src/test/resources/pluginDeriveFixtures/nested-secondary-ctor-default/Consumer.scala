package kettle.consumer.nestedsecondary

import kettle.sample.Outer

object Consumer {
  def run(): String =
    List(
      new Outer.Entry("a", "xyz", true).toString,
      new Outer.Entry("a", "xyz").toString,
      new Outer.Entry("a", 7, true).toString
    ).mkString("|")
}
