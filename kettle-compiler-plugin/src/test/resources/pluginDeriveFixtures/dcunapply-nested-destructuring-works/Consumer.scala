package kettle.consumer
object C {
  val line = kettle.sample.Line(kettle.sample.Point(1, 2), kettle.sample.Point(3, 4))
  val sum: Int = line match {
    case kettle.sample.Line(kettle.sample.Point(x1, y1), kettle.sample.Point(x2, y2)) =>
      x1 + y1 + x2 + y2
  }
}
