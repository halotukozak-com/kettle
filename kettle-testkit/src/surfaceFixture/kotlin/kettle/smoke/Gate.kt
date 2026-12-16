package kettle.smoke

/** A sealed interface whose only implementor is private, so the derived TASTy hosts a private stand-in for it. */
sealed interface Gate {
    fun open(): Boolean
}

private class LatchedGate : Gate {
    override fun open(): Boolean = true
}

fun latchedGate(): Gate = LatchedGate()
