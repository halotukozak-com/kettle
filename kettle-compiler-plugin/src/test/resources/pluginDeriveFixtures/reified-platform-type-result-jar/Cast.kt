package kettle.sample.platform

inline fun <reified T : Any> castTo(value: Any?): T = T::class.java.cast(value)

fun expectedText(): String = castTo<String>("kettle")

fun expectedFailure(): String =
    try {
        castTo<String>(7)
        "no failure"
    } catch (e: ClassCastException) {
        "ClassCastException"
    }
