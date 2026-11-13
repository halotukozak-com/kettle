package halotukozak.kettle.util

interface IO {
    fun print(text: String)

    fun println(text: String) = print("$text\n")

    object System : IO {
        override fun print(text: String) {
            kotlin.io.print(text)
        }
    }

    object Discard : IO {
        override fun print(text: String) {}
    }

    companion object {
        @PublishedApi
        internal class Capture(private val op: (String) -> Unit) : IO {
            override fun print(text: String) {
                op(text)
            }
        }

        inline fun capture(op: context(IO) () -> Unit) = buildList {
            context(Capture { text -> this@buildList += text }) {
                op()
            }
        }
    }
}
