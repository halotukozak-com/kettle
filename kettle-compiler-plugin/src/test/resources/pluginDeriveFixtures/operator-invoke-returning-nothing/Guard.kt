package kettle.sample

class Guard(private val message: String) {
    operator fun invoke(code: Int): Nothing = throw IllegalStateException("$message $code")
}

fun guard(): Guard = Guard("denied")
