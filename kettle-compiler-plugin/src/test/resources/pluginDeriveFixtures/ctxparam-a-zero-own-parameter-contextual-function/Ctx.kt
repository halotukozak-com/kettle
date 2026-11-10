package kettle.sample

class Logger {
    val seen = StringBuilder()
    fun log(message: String) { seen.append(message) }
}

context(logger: Logger)
fun greet(name: String): String { logger.log("greeting " + name); return "hello " + name }

context(logger: Logger, extra: String)
fun greetTwo(name: String): String { logger.log(extra); return "hi " + name }

context(logger: Logger)
fun noOwnParams(): String { logger.log("bare"); return "bare" }
