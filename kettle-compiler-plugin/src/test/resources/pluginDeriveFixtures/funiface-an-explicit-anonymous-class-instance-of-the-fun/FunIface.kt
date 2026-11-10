package kettle.sample

fun interface IntTransformer {
    fun transform(x: Int): Int
}

fun applyTransformer(x: Int, t: IntTransformer): Int = t.transform(x)

class Applier {
    fun apply(x: Int, t: IntTransformer): Int = t.transform(x)
}
