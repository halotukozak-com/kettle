package kettle.sample

sealed class Outcome<out A, out B> {
    data class Failure<out A>(val error: A) : Outcome<A, Nothing>()
    data class Success<out B>(val value: B) : Outcome<Nothing, B>()
    data class Partial<out A, out B>(val error: A, val value: B) : Outcome<A, B>()
}
