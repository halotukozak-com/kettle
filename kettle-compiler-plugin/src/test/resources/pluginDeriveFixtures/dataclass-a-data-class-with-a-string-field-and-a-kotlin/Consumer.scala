package kettle.consumer
object C {
  val named = kettle.sample.Named("hi")
  val tagged: kettle.sample.Tagged = named
  val n: String = named.n
}
