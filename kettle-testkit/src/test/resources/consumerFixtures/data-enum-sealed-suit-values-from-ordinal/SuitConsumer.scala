package kettle.consumer
import kettle.dataenum.Suit
object SuitConsumer {
  def run(): Int = Suit.values.length + Suit.fromOrdinal(2).ordinal
}
