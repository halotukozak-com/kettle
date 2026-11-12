package kettle.sample

interface Source {
    companion object {
        enum class Kind(val tag: String) {
            A("a"),
            B("b"),
        }
    }
}
