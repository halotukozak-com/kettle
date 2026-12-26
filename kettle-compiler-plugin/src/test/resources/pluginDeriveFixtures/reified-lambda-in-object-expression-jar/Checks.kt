package kettle.sample

interface Check {
    fun test(value: Any?): Boolean
}

fun <R> plainRun(f: () -> R): R = f()

inline fun <reified T> instanceCheck(): Check = object : Check {
    override fun test(value: Any?): Boolean = plainRun { plainRun { value is T } }
}

fun kotlinDirect(): String {
    val check = instanceCheck<String>()
    return check.test("x").toString() + "," + check.test(1) + "," + check.test(null)
}
