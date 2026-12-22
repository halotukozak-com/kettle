package kettle.nestedcomp

class Host {
    companion object {
        class Deep(val d: Int) {
            companion object {
                fun mk(): Int = 5
            }
        }

        object Reg {
            val x: Int = 4
        }
    }
}
