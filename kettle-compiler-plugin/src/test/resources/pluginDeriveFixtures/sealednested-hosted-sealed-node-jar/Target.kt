package kettle.sample

sealed class Target {
    data class Copy(val n: Int) : Target()

    sealed class WithFoci : Target() {
        abstract val foci: List<String>
    }

    data class Iso(override val foci: List<String>) : WithFoci()

    data class Lens(override val foci: List<String>, val tag: Long) : WithFoci()

    data class Prism(override val foci: List<String>, val total: Boolean) : WithFoci()

    companion object {
        fun ofCopy(n: Int): Target = Copy(n)

        fun ofLens(foci: List<String>): WithFoci = Lens(foci, 7L)

        fun ofIso(foci: List<String>): Target = Iso(foci)

        fun ofPrism(foci: List<String>): Target = Prism(foci, true)
    }
}
