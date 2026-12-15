package kettle.sample

class Box<T>(val value: T)

fun render(ints: Box<Int> = Box(1), strings: Box<String> = Box("s"), tag: String): String =
    "$tag:${ints.value}:${strings.value}"

class Printer {
    fun print(ints: Box<Int> = Box(1), strings: Box<String> = Box("s"), tag: String): String =
        "$tag:${ints.value}:${strings.value}"
}
