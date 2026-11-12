package kettle.sample

class G<T>(val t: T) {
    class Mid {
        class Leaf(val z: Int) {
            fun f(): Int = z + 1
        }

        object Deep {
            val n: Int = 5
        }
    }
}
