package kettle.uconst

abstract class Flags {
    fun both(): UInt = SHIFT or CTRL

    companion object {
        const val SHIFT = 16u
        const val CTRL = 8u
    }
}
