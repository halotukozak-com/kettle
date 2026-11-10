package kettle.sample

fun labelled(label: String = "L", f: (Int) -> Int): String = label + ":" + f(2)

fun scaled(f: (Int) -> Int = { it * 10 }, x: Int): Int = f(x)

fun describe(count: Int, sep: String = "/", render: (Int) -> String): String = render(count) + sep + count

class Tagger(val base: String) {
    fun tagWith(prefix: String = "p", n: Int): String = prefix + base + n
}
