package kettle.sample

class Outer {
    class Mid {
        object Deep {
            val n: Int = 1

            fun tag(): String = "deep"
        }
    }
}
