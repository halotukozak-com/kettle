package kettle.sample

sealed interface Result<out A> {
    data class Success<out A>(val value: A) : Result<A>
    data class Failure(val message: String) : Result<Nothing>
}
