package kettle.sample

@JvmInline
value class Cents(val amount: Int)

@JvmInline
value class Wrapped<T>(val value: T)

class Ledger {
    inline fun <reified T : Any> credit(cents: Cents, label: String = "none"): Cents {
        check(label.isNotEmpty())
        return Cents(cents.amount + if ("x" is T) 100 else 1)
    }

    inline fun <reified T : Any> describe(cents: Cents): String = "${T::class.simpleName}:${cents.amount}"

    inline fun <reified T : Any> kindOf(value: Any): Cents = Cents(if (value is T) 1 else 0)

    inline fun <reified T : Any> wrap(item: Wrapped<String>): Wrapped<String> =
        Wrapped("${item.value}:${T::class.simpleName}")

    inline fun <reified T : Any> maybe(cents: Cents?): String = "${T::class.simpleName}:${cents?.amount}"
}
