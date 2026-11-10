package kettle.consumer.suspend
import kettle.sample.plusOne

object ValueClassReceiver {
  def run: Double = plusOne(5.0)()
}
