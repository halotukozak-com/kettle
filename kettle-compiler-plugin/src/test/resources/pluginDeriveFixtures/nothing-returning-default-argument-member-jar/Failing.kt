package kettle.sample

class Failer {
    fun fail(message: String = "default"): Nothing = error(message)
}

fun abort(reason: String = "top"): Nothing = error(reason)
