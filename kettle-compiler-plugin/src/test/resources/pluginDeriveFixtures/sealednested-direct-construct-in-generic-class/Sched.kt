package kettle.sample

class Sched<Input, Output> {
    sealed interface Decision<Input, Output> {
        val output: Output

        data class Continue<Input, Output>(override val output: Output, val delay: Long) : Decision<Input, Output>

        data class Done<Input, Output>(override val output: Output) : Decision<Input, Output>
    }

    fun next(output: Output, remaining: Long): Decision<Input, Output> =
        if (remaining > 0L) Decision.Continue(output, remaining) else Decision.Done(output)
}
