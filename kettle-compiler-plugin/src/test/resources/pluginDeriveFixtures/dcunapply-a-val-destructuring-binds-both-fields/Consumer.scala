package kettle.consumer
object C {
  val p = kettle.sample.Point(1, 2)
  val kettle.sample.Point(a, b) = p: @unchecked
  val sum: Int = a + b
}
