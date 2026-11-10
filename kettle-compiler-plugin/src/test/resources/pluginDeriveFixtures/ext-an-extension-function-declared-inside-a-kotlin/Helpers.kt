package kettle.sample

class Money(val cents: Int)

object Helpers {
    fun Money.doubled(): Int = cents * 2
}
