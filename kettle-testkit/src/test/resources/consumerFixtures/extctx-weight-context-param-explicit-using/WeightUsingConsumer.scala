package kettle.consumer
import kettle.extctx.{weight, Logger}
object WeightUsingConsumer {
  val myLogger: Logger = new Logger {
    def tag(): Int = 10
  }
  def run(): Int = weight(using myLogger)(5)
}
