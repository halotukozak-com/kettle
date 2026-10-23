package kettle.consumer
import kettle.dataenum.Money
object MoneyYcheckConsumer {
  def run(): Int = {
    val m = Money(3, "EUR")
    val n = m.copy(amount = 5)
    n match { case Money(a, c) => a + c.length }
  }
}
