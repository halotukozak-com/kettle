package kettle.sample

@JvmInline
value class Meters(val value: Double)

fun <T : Meters> keep(t: T): T = t

fun meters(v: Double): Meters = Meters(v)

fun plain(m: Meters): Double = m.value

class Tools {
    fun <T : Meters> pick(a: T, b: T): T = if (a.value > b.value) a else b
}

interface Picker {
    fun <T : Meters> first(a: T, b: T): T = a
}

class KPicker : Picker


class Holder<T : Meters>(val item: T)
