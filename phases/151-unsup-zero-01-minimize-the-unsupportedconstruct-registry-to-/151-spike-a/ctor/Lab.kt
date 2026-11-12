package p
class Labeled(val a: Int) {
    var b: Int = -1
    constructor(a: Int, b: Int = 0) : this(a) { this.b = b }
    override fun toString() = "Labeled($a,$b)"
}
class Labeled2(val a: Int, val c: String = "c") {
    var b: Int = -1
    constructor(a: Int, b: Int, c: String = "z") : this(a, c) { this.b = b }
    override fun toString() = "Labeled2($a,$c,$b)"
}
object KMain { @JvmStatic fun main(x: Array<String>) {
  println(Labeled(1)); println(Labeled(1, 2))
  println(Labeled2(1)); println(Labeled2(1,"q")); println(Labeled2(1,2)); println(Labeled2(1,2,"w"))
} }
