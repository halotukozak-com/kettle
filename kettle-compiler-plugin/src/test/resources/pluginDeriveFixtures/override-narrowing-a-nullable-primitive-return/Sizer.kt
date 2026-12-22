package kettle.sample

interface Sizer {
    fun predict(length: Long): Long? = null
}

object Identity : Sizer {
    override fun predict(length: Long): Long = length
}
