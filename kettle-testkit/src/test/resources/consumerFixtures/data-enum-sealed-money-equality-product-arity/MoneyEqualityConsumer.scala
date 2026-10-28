package kettle.consumer
import kettle.dataenum.Money
object MoneyEqualityConsumer {
  def run(): Int =
    if Money(3, "EUR") == Money(3, "EUR") then Money(3, "EUR").productArity else -1
}
