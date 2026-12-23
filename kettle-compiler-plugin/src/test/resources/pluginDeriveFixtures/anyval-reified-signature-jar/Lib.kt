package kettle.anyvalreified

@JvmInline
value class Id(val raw: Int)

inline fun <reified R : Any> both(x: Id): Id = Id(x.raw + R::class.simpleName!!.length)

inline fun <reified R : Any> returnOnly(n: Int): Id = Id(n + R::class.simpleName!!.length)

inline fun <reified R : Any> paramOnly(x: Id): String = "${x.raw}:${R::class.simpleName}"

inline fun <reified R : Any> withDefault(x: Id, d: Int = 10): Id = Id(x.raw + d + R::class.simpleName!!.length)

inline fun <reified R : Any> nullablePass(x: Id?): Id? = x?.let { Id(it.raw + R::class.simpleName!!.length) }

object Holder {
    inline fun <reified R : Any> both(x: Id): Id = Id(x.raw * R::class.simpleName!!.length)
}
