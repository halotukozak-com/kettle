package coll1

fun Int.addTo(receiver: Int): Int = this + receiver
fun String.joinWith(self: String, `$this`: String): String = this + self + `$this`
context(ctx: String)
fun withCtx(ctx2: Int): String = ctx + ctx2
