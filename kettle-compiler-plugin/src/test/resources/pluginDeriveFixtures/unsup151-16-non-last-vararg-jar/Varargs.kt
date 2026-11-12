package kettle.sample

fun joinThen(vararg xs: String, flag: Boolean): String = xs.joinToString("|") + flag

fun String.extJoin(vararg xs: String, flag: Boolean): String = this + xs.joinToString("|") + flag

fun withDefault(vararg xs: String, flag: Boolean = true): String = xs.joinToString("|") + flag

class Box(val tag: String) {
    fun memJoin(vararg xs: String, flag: Boolean): String = tag + xs.joinToString("|") + flag
}
