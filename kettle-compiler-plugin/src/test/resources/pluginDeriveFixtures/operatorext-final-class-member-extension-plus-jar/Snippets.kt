package kettle.sample

class Snippet(val text: String)

class Builder {
    operator fun Snippet.plus(other: Snippet): Snippet = Snippet(text + "+" + other.text)
}
