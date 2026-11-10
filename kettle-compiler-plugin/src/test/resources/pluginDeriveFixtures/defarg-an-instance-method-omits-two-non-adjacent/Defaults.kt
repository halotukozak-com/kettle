package kettle.sample

fun multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long): String =
    a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()

fun multiTail(a: Int, b: Boolean = true, c: String, d: Double = 2.5): String =
    a.toString() + "," + b.toString() + "," + c + "," + d.toString()

fun triple(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long, f: Char = 'z', g: Short): String =
    a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString() + "," + f.toString() + "," + g.toString()

class Formatter(val base: String) {
    fun fmt(x: Int, sep: Char = '/', y: String, pad: Long = 7L, z: Double): String =
        base + x.toString() + sep.toString() + y + pad.toString() + z.toString()
}
