package spike

@JvmInline value class Meters(val v: Double)
@JvmInline value class UserId(val id: Long)
@JvmInline value class Box<T>(val v: T)
@JvmInline value class StrBox(val s: String)

// shape 2: default param with value-class return and param
fun scaled(m: Meters, by: Double = 2.0): Meters = Meters(m.v * by)

// shape 3: vararg of value class

// shape 5: bare type-parameter return taking a value class
@Suppress("UNCHECKED_CAST")
fun <T> bareT(m: Meters): T = m.v.toString() as T

@Suppress("UNCHECKED_CAST")
fun <T> bareTMeters(m: Meters): T = m as T

fun <T : Meters> boundT(m: T): T = m

fun callStr(): String = bareT<String>(Meters(1.0))
fun callInt(): Int = bareTInt(Meters(2.0))
@Suppress("UNCHECKED_CAST")
fun <T> bareTInt(m: Meters): T = m.v.toInt() as T
fun callMeters(): Meters = bareTMeters<Meters>(Meters(3.0))
fun callBound(): Meters = boundT(Meters(4.0))

// shape 4: non-public constructors
@JvmInline value class Internal internal constructor(val v: Int)
@JvmInline value class Priv private constructor(val v: Int) { companion object { fun of(v: Int) = Priv(v) } }
@JvmInline value class Pub(val v: Int)

// shape 6: member bridges
@JvmInline value class M(val v: Int) {
    fun Int.ext(x: Int): Int = v + this + x
    fun withDef(a: Int = 1): Int = v + a
    fun withVar(vararg xs: Int): Int = v + xs.size
    suspend fun susp(a: Int): Int = v + a
    fun res(r: Result<Int>): Result<Int> = r
    fun resLeft(a: Int): Result<Int> = Result.success(v + a)
    context(c: String)
    fun ctx(a: Int): Int = v + a + c.length
}
