// A plain Kotlin library: no Kettle plugin, no Kettle dependency. `stamp()` takes no arguments and
// `level` has an all-defaulted overload, so both erase like a property getter; `tag` and `counter` do not.
package kettle.namesplit

fun tag(x: String): Boolean = x.isNotEmpty()

fun counter(step: Int): Int = counter + step

fun stamp(): String = "fn"

fun level(boost: Int = 3): Int = boost * 10
