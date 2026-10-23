package kettle.consumer
import kettle.extctx.{Logger, weight}
object WeightGivenConsumer {
  given Logger with {
    def tag(): Int = 10
  }
  def run(): Int = weight(5)
}
