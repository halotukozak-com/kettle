package kettle.sample

class Snippet(val text: String)

interface Scope {
    suspend operator fun Snippet.invoke(times: Int): String = text.repeat(times)
}

class DefaultScope : Scope
