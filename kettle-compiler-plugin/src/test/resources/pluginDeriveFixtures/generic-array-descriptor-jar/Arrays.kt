package kettle.sample

fun <T> firstOf(values: Array<T>): T = values[0]

fun <T> castArray(value: Any?): Array<T>? = value as? Array<T>

fun <T> swapped(values: Array<T>): Array<T> = values.reversedArray()

fun <T> Array<T>.secondOf(): T = this[1]

fun <T> countOut(values: Array<out T>): Int = values.size

fun <T> countNullable(values: Array<T?>): Int = values.count { it == null }

fun <T : CharSequence> totalLength(values: Array<T>): Int = values.sumOf { it.length }

fun <T> nested(values: Array<Array<T>>): Int = values.sumOf { it.size }

fun <T> countAll(vararg values: T): Int = values.size

class Holder<T>(val items: Array<T>) {
    fun firstItem(): T = items[0]

    fun <R> echo(values: Array<R>): Array<R> = values

    fun <R> countMembers(vararg values: R): Int = values.size
}

fun kotlinDirect(): String {
    val strings = arrayOf("a", "b")
    return listOf(
        firstOf(strings),
        castArray<String>(strings)?.size,
        castArray<String>("x")?.size,
        swapped(strings).joinToString(""),
        strings.secondOf(),
        countOut(strings),
        countNullable(arrayOf("a", null, null)),
        totalLength(strings),
        nested(arrayOf(strings, strings)),
        countAll(1, 2, 3),
        Holder(strings).firstItem(),
        Holder(strings).echo(arrayOf("e")).size,
        Holder(strings).items.size,
        Holder(strings).countMembers("x", "y", "z"),
    ).joinToString(",")
}
