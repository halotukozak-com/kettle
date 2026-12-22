package kettle.nestedcomp

class Outer {
    interface In {
        fun id(): Int

        companion object {
            fun make(): In = object : In {
                override fun id(): Int = 6
            }
        }
    }
}
