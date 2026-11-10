package kettle.consumer
object C {
  val c: kettle.sample.Color = kettle.sample.Color.RED
  val vs: Array[kettle.sample.Color] = kettle.sample.Color.values
  val v: kettle.sample.Color = kettle.sample.Color.valueOf("RED")
  val f: kettle.sample.Color = kettle.sample.Color.fromOrdinal(0)
  val o: Int = kettle.sample.Color.ordinal(c)
}
