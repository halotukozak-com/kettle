package kettle.consumer.uvarargtop

object Consumer {
  def run: String = {
    val rest = Seq(10, 20)
    List(
      kettle.sample.sumU().toString,
      kettle.sample.sumU(1).toString,
      kettle.sample.sumU(1, 2, 3).toString,
      kettle.sample.sumU(rest*).toString,
      kettle.sample.countU("n=", 4, 5, 6)
    ).mkString("|")
  }
}
