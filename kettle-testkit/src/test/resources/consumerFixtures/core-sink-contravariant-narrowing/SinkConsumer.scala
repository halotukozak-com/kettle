package kettle.consumer
import kettle.core.Sink
object SinkConsumer {
  def run(): Int = {
    val s: Sink[Any] = new Sink[Any]()
    val narrowed: Sink[Int] = s
    narrowed.accept(7)
  }
}
