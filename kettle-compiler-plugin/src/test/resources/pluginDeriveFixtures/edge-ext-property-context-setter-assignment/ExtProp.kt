package kettle.sample

class Logger2

class Box(var stored: Int)

context(l: Logger2)
var Box.counter: Int
    get() = stored
    set(v) { stored = v }
