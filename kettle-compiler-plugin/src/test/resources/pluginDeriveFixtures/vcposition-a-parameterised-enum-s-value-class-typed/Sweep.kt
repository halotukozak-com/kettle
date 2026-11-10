package kettle.sample

@JvmInline value class Meters(val value: Double)

interface HasM { val m: Meters }
class ImplM(override val m: Meters) : HasM
class NullableHolder(val om: Meters?)
enum class Lane(val w: Meters) { A(Meters(1.0)) }
val topM: Meters = Meters(2.0)
object Holder { val om: Meters = Meters(3.0) }

fun makeImpl(v: Double): HasM = ImplM(Meters(v))
fun makeNullable(v: Double): NullableHolder = NullableHolder(Meters(v))
