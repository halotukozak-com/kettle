package kettle.sample

class Money(val cents: Int)

object MoneyExt {
    fun Money.describe(): Int = cents
}
