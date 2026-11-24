package kettle.infix1

class V(val x: Int) {
    infix fun plus(o: V): V = V(x + o.x)
}

infix fun Int.pow(e: Int): Int {
    var r = 1
    repeat(e) { r *= this }
    return r
}
