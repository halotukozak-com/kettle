package spike
@JvmInline value class UId(val id: Long)
fun ids(vararg xs: UId): Int = xs.size
