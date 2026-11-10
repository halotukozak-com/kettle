package kettle.consumer.arrowext
import arrow.core.right
import arrow.core.flatten

object WrongReceiverConsumer {
  def run: String = 7.right().flatten().toString
}
