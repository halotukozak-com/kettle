package kettle.sample

class A {
    class B {
        class C(val c: Int) {
            fun cc(): Int = c + 1

            object D {
                val d: Int = 4
            }

            enum class E { X, Y }
        }
    }
}
