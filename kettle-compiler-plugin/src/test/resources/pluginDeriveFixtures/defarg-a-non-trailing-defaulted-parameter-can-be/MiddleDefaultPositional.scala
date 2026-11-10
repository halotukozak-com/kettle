package kettle.consumer.defaults
import kettle.sample.middleDefault

object MiddleDefaultPositional {
  def run: Int = middleDefault(1, 3)
}
