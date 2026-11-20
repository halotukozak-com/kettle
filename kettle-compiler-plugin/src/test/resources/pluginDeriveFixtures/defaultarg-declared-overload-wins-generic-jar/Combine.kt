package kettle.sample

fun <A, B, C> combine(n: Int, a: A, b: B, c: C, label: String): String = "declared:$n:$a:$b:$c:$label"

fun <A, B, C> combine(
    scale: Long = 10L,
    n: Int,
    a: A,
    b: B,
    c: C,
    label: String,
): String = "full:$scale:$n:$a:$b:$c:$label"
