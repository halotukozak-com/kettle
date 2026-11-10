package kettle.consumer
object C {
  val p = kettle.sample.Point(1, 2)
  val q: kettle.sample.Point = kettle.sample.Point.unapply(p)
}
