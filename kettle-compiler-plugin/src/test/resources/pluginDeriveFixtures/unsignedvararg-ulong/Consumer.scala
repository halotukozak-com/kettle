package kettle.consumer.ulvararg

object Consumer {
  def run: String = {
    val rest = Seq(10L, 20L)
    List(
      kettle.sample.sumUL().toString,
      kettle.sample.sumUL(1L).toString,
      kettle.sample.sumUL(1L, 2L, 3L).toString,
      kettle.sample.sumUL(rest*).toString
    ).mkString("|")
  }
}
