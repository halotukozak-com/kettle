package kettle.sample

class Logger {
    val seen = StringBuilder()

    fun log(message: String) {
        seen.append(message)
    }
}

context(`my logger`: Logger)
fun `greet with log`(name: String): String {
    `my logger`.log("greeting " + name)
    return "hello " + name
}
