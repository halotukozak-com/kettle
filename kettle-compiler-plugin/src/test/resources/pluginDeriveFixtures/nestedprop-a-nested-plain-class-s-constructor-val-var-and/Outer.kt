package kettle.sample

class Outer(val tag: String) {
    class Inner(val count: Int, var label: String) {
        val doubled: Int get() = count * 2
    }
}
