package kettle.sample

fun Config.WebSockets(block: () -> String) {
    seen = block()
}
