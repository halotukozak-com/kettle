package kettle.consumer.uvarargmember

object Consumer {
  def run: String = {
    val a = kettle.sample.Adder(100)
    List(
      a.sum(Array.empty[Int]).toString,
      a.sum(Array(1)).toString,
      a.sum(Array(1, 2, 3)).toString
    ).mkString("|")
  }
}
