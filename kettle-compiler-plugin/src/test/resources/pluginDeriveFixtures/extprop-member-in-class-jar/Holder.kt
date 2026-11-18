package kettle.sample

class Holder(val base: Int) {
    val Int.plusBase: Int
        get() = this + base
}
