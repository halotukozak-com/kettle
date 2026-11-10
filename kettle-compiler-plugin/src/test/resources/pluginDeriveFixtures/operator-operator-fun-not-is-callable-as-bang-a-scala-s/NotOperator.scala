package kettle.consumer.ops
import kettle.sample.Flag

object NotOperator {
  def run: Boolean = !(new Flag(true))
}
