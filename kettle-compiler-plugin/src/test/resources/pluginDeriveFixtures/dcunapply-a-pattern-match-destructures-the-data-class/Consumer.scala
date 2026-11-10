package kettle.consumer
object C {
  val p = kettle.sample.Point(1, 2)
  val sum: Int = p match {
    case kettle.sample.Point(a, b) => a + b
  }
}
