package kettle.consumer.collision

object SafeConsumer {
  def run: Int = kettle.sample.safe(3)
}
