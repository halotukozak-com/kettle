package kettle.sample

inline fun <R> inlineRun(f: () -> R): R = f()

inline fun <reified T> describeIf(x: Any): String =
    if (x is T) "t" else if (x is String) "s" else if (x is Int) "i" else "other"

inline fun <reified T> describeWhen(x: Any): String =
    when (x) {
        is T -> "t"
        is String -> "s"
        is Int -> "i"
        else -> "other"
    }

inline fun <reified T> classify(x: Any?, y: Any?): String =
    if (x is T) {
        when (y) {
            is String -> "string"
            is Int -> "int"
            is Long -> "long"
            else -> "unknown"
        }
    } else {
        "other"
    }

inline fun <reified T> kindOf(x: Any?, y: Any?): String = inlineRun {
    if (x is T) {
        when (y) {
            is String -> "string"
            is Int -> "int"
            is Long -> "long"
            else -> "unknown"
        }
    } else {
        "other"
    }
}

fun kotlinDirect(): String =
    listOf(
        describeIf<Double>(1.0),
        describeIf<Double>("a"),
        describeIf<Double>(2),
        describeIf<Double>(3L),
        describeIf<String>("a"),
        describeWhen<Double>(1.0),
        describeWhen<Double>("a"),
        describeWhen<Double>(2),
        describeWhen<Double>(3L),
        describeWhen<String>("a"),
        classify<Double>(1.0, "a"),
        classify<Double>(1.0, 2),
        classify<Double>(1.0, 3L),
        classify<Double>(1.0, 4.0),
        classify<Double>("x", "a"),
        kindOf<Double>(1.0, "a"),
        kindOf<Double>(1.0, 2),
        kindOf<Double>(1.0, 3L),
        kindOf<Double>(1.0, 4.0),
        kindOf<Double>("x", "a"),
    ).joinToString(",")
