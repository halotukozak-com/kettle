package kettle.sample

interface Greeter {
    fun greet(): String
}

object Loud : Greeter {
    override fun greet(): String = "LOUD"
}

fun greetWith(g: Loud): String = g.greet()

fun loudAsGreeter(): Greeter = Loud

fun greetViaInterface(g: Greeter): String = g.greet()

class Outer {
    object Inner {
        val tag: String = "inner"
    }
}

fun readInner(i: Outer.Inner): String = i.tag

object Top {
    object Deep {
        val v: Int = 1
    }
}

fun readDeep(d: Top.Deep): Int = d.v

data object Marker

fun markerName(m: Marker): String = m.toString()

interface Source {
    fun pick(r: Loud): String
}

class SourceImpl : Source {
    override fun pick(r: Loud): String = "pick"
}
