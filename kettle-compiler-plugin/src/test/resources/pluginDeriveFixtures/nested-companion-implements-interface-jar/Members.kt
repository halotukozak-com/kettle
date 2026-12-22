package kettle.nestedcomp

interface Maker<T> {
    fun make(): T
}

class Outer {
    class In(val n: Int) {
        companion object : Maker<In> {
            override fun make(): In = In(11)
        }
    }
}
