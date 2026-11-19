package halotukozak.kettle.util

public interface IO {
    public fun print(text: String)

    public fun println(text: String): Unit = print("$text\n")

    public object System : IO {
        override fun print(text: String) {
            kotlin.io.print(text)
        }
    }

    public object Discard : IO {
        override fun print(text: String) {}
    }

    public companion object {
        private class Capture(private val op: (String) -> Unit) : IO {
            override fun print(text: String) {
                op(text)
            }
        }

        public fun capture(op: context(IO) () -> Unit): List<String> = buildList {
            context(Capture { text -> this@buildList += text }) {
                op()
            }
        }
    }
}
