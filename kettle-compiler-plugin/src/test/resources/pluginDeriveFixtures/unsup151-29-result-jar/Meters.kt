package kettle.sample

@JvmInline
value class Meters(val v: Double) {
    fun res(r: Result<Int>): Result<Int> = Result.success(r.getOrThrow() + v.toInt())
    fun resLeft(a: Int): Result<Int> = Result.success(a + v.toInt())
}
