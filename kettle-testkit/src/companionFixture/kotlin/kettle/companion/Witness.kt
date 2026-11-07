package kettle.companion

class Witness(val id: Int) {
    companion object {
        fun tag(): String = "witness-tag"
    }
}

class WitnessUser {
    fun take(c: Witness.Companion): String = "took:" + (c === Witness.Companion)

    fun take(s: String): String = "took-string:$s"
}
