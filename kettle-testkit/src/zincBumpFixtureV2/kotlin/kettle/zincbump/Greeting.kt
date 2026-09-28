package kettle.zincbump

data class Greeting(val text: String, val volume: Int) {
    fun render(): String = text + "?".repeat(volume)

    fun shout(): String = text.uppercase()
}
