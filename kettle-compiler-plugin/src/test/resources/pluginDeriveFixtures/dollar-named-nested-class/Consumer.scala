package kettle.consumer.dollar
import kettle.dollar.*

object Consumer:
  def run: String =
    val inner = Holder.`$inner`("x")
    inner.describe()
