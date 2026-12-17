package kettle.sample

interface Face {
    fun read(): Int = 1
}

open class Base : Face {
    final override fun read(): Int = 2
}
