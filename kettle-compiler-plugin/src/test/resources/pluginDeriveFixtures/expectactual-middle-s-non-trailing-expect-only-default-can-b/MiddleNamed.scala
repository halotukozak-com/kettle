package kettle.consumer.kmpdefault
import kettle.kmpdefault.middle

object MiddleNamed:
  def run: Int = middle(a = 1, c = 3)
