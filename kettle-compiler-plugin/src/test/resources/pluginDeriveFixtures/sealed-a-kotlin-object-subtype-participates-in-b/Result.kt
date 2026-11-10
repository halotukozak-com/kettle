package kettle.sample

sealed interface Result
object Loading : Result
data class Loaded(val value: Int) : Result
