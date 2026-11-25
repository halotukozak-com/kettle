package kettle.smoke.throwing

fun failFast(n: Int): Int {
    check(n < 0) { "boom" }
    return n
}
