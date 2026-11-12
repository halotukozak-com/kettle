package kettle.sample

class Outer {
    class `Weird name`(val n: Int)
}

fun describe(w: Outer.`Weird name`): String = "weird"

fun fine(): String = "fine"
