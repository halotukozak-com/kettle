package kettle.sample

class Outcome(val label: String, val result: Result<Int>) {
    fun describe(): String = "$label:" + (result.exceptionOrNull()?.message ?: result.getOrThrow().toString())
}

class Sealed internal constructor(val label: String, val result: Result<Int>)

fun sealedOutcome(): Sealed = Sealed("internal", Result.success(7))
