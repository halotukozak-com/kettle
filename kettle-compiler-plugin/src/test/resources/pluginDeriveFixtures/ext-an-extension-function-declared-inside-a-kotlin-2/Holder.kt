package kettle.sample

class Bar(val z: Int)

class Holder(val prefix: Int) {
    fun Bar.combined(): Int = prefix + z
}
