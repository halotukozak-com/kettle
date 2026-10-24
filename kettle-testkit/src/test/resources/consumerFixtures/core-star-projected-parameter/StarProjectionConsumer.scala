package kettle.consumer
import kettle.core.{Crate, Sink, StarProbe}
object StarProjectionConsumer {
  def run(): String = {
    val probe = new StarProbe()
    probe.crate(new Crate[String]("x")).toString + "|" + probe.sink(new Sink[String]()).toString
  }
}
