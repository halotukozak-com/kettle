package kettle.sample

@JvmInline
value class Percent(val value: Int) {
    init {
        require(value in 0..100) { "percent out of range: $value" }
    }
}

@JvmInline
value class UserName(val text: String) {
    init {
        require(text.isNotBlank()) { "blank user name" }
    }
}

@JvmInline
value class Labelled<T : CharSequence>(val label: T) {
    init {
        require(label.isNotEmpty()) { "empty label" }
    }
}

fun describe(
    percent: Percent,
    name: UserName,
): String = "${name.text}=${percent.value}"
