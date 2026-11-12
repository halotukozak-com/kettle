package spike

fun f(vararg xs: String, flag: Boolean) {}
fun of(vararg b: Byte): Int = b.size
fun lead(vararg xs: Int, z: Int): Int = xs.size + z
fun joined(vararg xs: String, flag: Boolean): String = xs.joinToString("|") + flag

interface Listener {
    fun listen(vararg t: String)
    fun leadListen(vararg t: String, l: Int)
}

fun drive(l: Listener) {
    l.listen("a", "b")
    l.leadListen("x", "y", l = 7)
}
