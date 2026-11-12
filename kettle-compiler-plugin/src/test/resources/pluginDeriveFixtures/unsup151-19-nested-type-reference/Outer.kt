package kettle.sample

class Outer {
    enum class Mode { A, B }

    fun flip(m: Mode): Mode = if (m == Mode.A) Mode.B else Mode.A
}
