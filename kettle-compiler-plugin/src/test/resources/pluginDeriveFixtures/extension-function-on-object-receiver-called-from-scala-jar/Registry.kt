package kettle.sample

object Registry {
    val label: String = "registry"
}

fun <T> Registry.listOf(first: T, second: T): List<T> = listOf(first, second)

fun Registry.describe(suffix: String): String = label + suffix

fun answer(): Int = 42
