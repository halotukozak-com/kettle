package kettle.sample

interface Aborter {
    fun abort(reason: String): Nothing
}

class Failer : Aborter {
    fun fail(message: String): Nothing = error(message)

    override fun abort(reason: String): Nothing = error("abort $reason")
}
