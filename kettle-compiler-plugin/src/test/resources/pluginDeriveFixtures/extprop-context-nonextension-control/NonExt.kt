package kettle.sample

class Logger2 {
    val seen = StringBuilder()
    fun log(message: String) { seen.append(message) }
}

context(l: Logger2)
val summary: String
    get() { l.log("x"); return "summary" }

fun plain(n: Int): String = "plain" + n
