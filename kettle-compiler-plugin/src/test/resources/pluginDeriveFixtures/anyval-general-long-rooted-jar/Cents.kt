package kettle.sample

@JvmInline value class Cents(val raw: Long)

class Ledger(val total: Long)

fun price(): Cents = Cents(250L)

fun twice(c: Cents): Cents = Cents(c.raw * 2)

fun amount(c: Cents): Long = c.raw

fun describe(c: Cents): String = "cents:" + c.raw

fun describe(raw: Long): String = "long:" + raw

fun Cents.negated(): Cents = Cents(-raw)

operator fun Ledger.plus(c: Cents): Ledger = Ledger(total + c.raw)

operator fun Ledger.plus(raw: Long): Ledger = Ledger(total + raw * 100)
