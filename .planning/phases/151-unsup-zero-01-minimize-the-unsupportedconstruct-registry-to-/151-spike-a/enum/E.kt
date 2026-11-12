package p
enum class Empty
enum class Mode {
    A { override fun f() = "a"; fun onlyA() = "onlyA" },
    B { override fun f() = "b" },
    C;
    open fun f() = "base"
}
enum class Abs { X { override fun g() = 1 }; abstract fun g(): Int }
