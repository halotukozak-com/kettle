package kettle.consumer.bad
object D {
  val p = kettle.sample.Point(1, 2)
  val a: Int = p match {
    case kettle.sample.Point(x) => x
  }
}
