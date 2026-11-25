package kettle.sample

object Registry {
    val label: String = "registry"
}

fun <T> Registry.listOf(first: T, second: T): List<T> = kotlin.collections.listOf(first, second)

fun Registry.describe(suffix: String): String = label + suffix

fun use(r: Registry): String = "use:" + r.label

fun registry(): Registry = Registry

fun answer(): Int = 42

class Holder {
    fun take(r: Registry): String = "take:" + r.label

    fun give(): Registry = Registry
}

class Plain(val n: Int)

enum class Color { RED, GREEN }

fun describePlain(p: Plain): Int = p.n

fun colorName(c: Color): String = c.name

fun labelOf(): String = Registry.label
