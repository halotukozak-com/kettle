package kettle.sample

class Logger2 {
    val seen = StringBuilder()
    fun log(message: String) { seen.append(message) }
}

class Box(var stored: Int)

class Host {
    context(l: Logger2)
    val Box.described: String
        get() { l.log("g"); return "box:" + stored }

    context(l: Logger2)
    var Box.counter: Int
        get() { l.log("c"); return stored }
        set(v) { l.log("s"); stored = v }
}
