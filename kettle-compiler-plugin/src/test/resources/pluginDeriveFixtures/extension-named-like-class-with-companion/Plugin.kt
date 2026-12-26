package kettle.sample

class Config {
    var seen: String = ""
}

class WebSockets private constructor() {
    companion object Plugin {
        val key: String = "ws"

        fun make(): WebSockets = WebSockets()
    }
}
