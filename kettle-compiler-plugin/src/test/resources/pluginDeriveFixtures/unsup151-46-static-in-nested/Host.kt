package kettle.sample

class Outer {
    class Mid {
        class Leaf(val z: Int) {
            fun twice(): Int = z * 2
        }
    }
}
