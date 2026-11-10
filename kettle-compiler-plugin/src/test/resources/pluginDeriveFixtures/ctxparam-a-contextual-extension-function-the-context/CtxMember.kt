package kettle.sample

class Logger2 {
    val seen = StringBuilder()
    fun log(message: String) { seen.append(message) }
}

class Service(val prefix: String) {
    context(logger: Logger2)
    fun handle(n: Int): String { logger.log("h" + n); return prefix + n }
}

class Box(val value: Int)

context(logger: Logger2)
fun Box.described(): String { logger.log("d"); return "box:" + value }
