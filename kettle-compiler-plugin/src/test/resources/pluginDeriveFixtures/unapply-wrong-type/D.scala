package kettle.consumer.bad
object D {
  val p = kettle.sample.Point(1, 2)
  val kettle.sample.Point(a, b) = p: @unchecked
  val bad: String = a
}
