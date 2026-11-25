package kettle.sample

inline fun <reified T> isNullable(value: Any?): Boolean = value is T?

inline fun <reified T> isNotNullable(value: Any?): Boolean = value !is T?

inline fun <reified T> describe(value: Any?): String =
    when (value) {
        is T? -> "in"
        else -> "out"
    }

inline fun <reified T> nullablePredicate(): java.util.function.Predicate<Any?> =
    object : java.util.function.Predicate<Any?> {
        override fun test(t: Any?): Boolean = t is T?
    }

fun kotlinDirect(): String =
    listOf(
        isNullable<String>(null),
        isNullable<String>("s"),
        isNullable<String>(7),
        isNullable<Int>(null),
        isNullable<Int>(7),
        isNullable<Int>("7"),
        isNullable<String?>(null),
        isNullable<String?>("s"),
        isNullable<String?>(7),
        isNotNullable<String>(null),
        isNotNullable<String>("s"),
        isNotNullable<String>(7),
        describe<String>(null),
        describe<String>("s"),
        describe<String>(7),
        nullablePredicate<String>().test(null),
        nullablePredicate<String>().test("s"),
        nullablePredicate<String>().test(7),
    ).joinToString(",")
