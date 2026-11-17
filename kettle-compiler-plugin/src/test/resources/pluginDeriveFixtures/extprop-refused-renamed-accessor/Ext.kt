package kettle.sample

@get:JvmName("renamedAccessor")
val Int.renamed: Int
    get() = this + 1

fun anchor(): Int = 1
