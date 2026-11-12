package kettle.sample

object Holder {
    class Row(val n: Int) {
        fun twice(): Int = n * 2
    }

    interface Tag {
        fun id(): String
    }

    class Named(private val name: String) : Tag {
        override fun id(): String = "id-$name"
    }
}
