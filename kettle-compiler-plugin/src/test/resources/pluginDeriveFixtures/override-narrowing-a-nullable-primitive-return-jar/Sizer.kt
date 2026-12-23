package kettle.sample

interface Sizer {
    val size: Long?
        get() = null

    fun predict(length: Long): Long? = null
}

object Identity : Sizer {
    override val size: Long = 7

    override fun predict(length: Long): Long = length
}
