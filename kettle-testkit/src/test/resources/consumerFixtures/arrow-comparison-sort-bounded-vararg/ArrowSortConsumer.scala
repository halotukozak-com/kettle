package kettle.consumer.arrow
object ArrowSortConsumer {
  def run(): String = arrow.core.sort("d", "c", "a", "b").toString
}
