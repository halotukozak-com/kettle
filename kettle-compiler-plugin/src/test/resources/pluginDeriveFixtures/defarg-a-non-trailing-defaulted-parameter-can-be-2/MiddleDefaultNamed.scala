package kettle.consumer.defaults
import kettle.sample.middleDefault

object MiddleDefaultNamed {
  def run: Int = middleDefault(a = 1, c = 3)
}
