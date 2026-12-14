package kettle.sample

object Variadic {
    fun pick(tag: String, vararg xs: Int): String = "$tag:${xs.sum()}"

    fun pick(tag: String, vararg xs: Boolean): String = "$tag:${xs.count { it }}"

    fun cut(tag: String = "t", vararg xs: Int): String = "$tag:${xs.sum()}"

    fun cut(tag: String = "t", vararg xs: Boolean): String = "$tag:${xs.count { it }}"
}

fun join(tag: String = "j", vararg xs: Int): String = "$tag:${xs.sum()}"

fun join(tag: String = "j", vararg xs: Boolean): String = "$tag:${xs.count { it }}"
