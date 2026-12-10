package kettle.sample

context(tag: String)
val Int.tagged: String
    get() = tag + this

fun anchor(): Int = 1
