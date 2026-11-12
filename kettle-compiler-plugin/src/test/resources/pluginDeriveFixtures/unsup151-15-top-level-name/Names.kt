package kettle.sample

fun `parses empty input`(): Int = 42

fun `plus-one`(x: Int): Int = x + 1

fun größe(): Int = 7

fun `mixed name with spaces`(label: String, count: Int): String = label + ":" + count

fun String.`shout it`(): String = uppercase()
