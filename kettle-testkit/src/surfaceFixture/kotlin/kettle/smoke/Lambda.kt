package kettle.smoke.lambda

fun applyAll(
    f: (Int) -> String,
    xs: List<Int>,
    s: Set<Int>,
    m: Map<String, Int>
): String = f(xs.size + s.size + m.size)
