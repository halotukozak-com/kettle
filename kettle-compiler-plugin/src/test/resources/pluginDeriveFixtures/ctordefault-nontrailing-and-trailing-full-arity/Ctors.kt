package kettle.sample

class Multi(val a: Int, val b: Boolean = true, val c: String, val d: Double = 2.5, val e: Long) {
    fun render(): String = a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()
}

class Tail(val a: Int, val b: Boolean = true, val c: String, val d: Double = 2.5) {
    fun render(): String = a.toString() + "," + b.toString() + "," + c + "," + d.toString()
}
