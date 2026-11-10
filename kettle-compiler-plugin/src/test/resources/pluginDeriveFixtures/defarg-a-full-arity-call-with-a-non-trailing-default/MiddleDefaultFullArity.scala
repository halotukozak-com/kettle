package kettle.consumer.defaults
import kettle.sample.middleDefault

object MiddleDefaultFullArity {
  def run: Int = middleDefault(1, 2, 3)
}
