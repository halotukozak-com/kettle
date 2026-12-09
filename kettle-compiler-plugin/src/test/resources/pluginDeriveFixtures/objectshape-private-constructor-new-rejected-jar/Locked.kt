package kettle.shapethree

class OnlyFactory private constructor(val v: Int) {
    companion object {
        fun of(v: Int): OnlyFactory = OnlyFactory(v)
    }
}
