package kettle.kreflect.rich

class Box(val value: Int) {
    val doubled: Int get() = value * 2
    fun triple(): Int = value * 3
}
