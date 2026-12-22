package kettle.sample

@JvmInline
value class Id(val raw: Int)

@JvmInline
value class Name(val text: String)

suspend fun next(id: Id): Id = Id(id.raw + 1)

suspend fun shout(name: Name, times: Int): Name = Name(name.text.repeat(times))

suspend fun Id.doubled(): Id = Id(raw * 2)

suspend fun Name.length(extra: Int): Int = text.length + extra

class Counter(val base: Int) {
    suspend fun add(id: Id): Id = Id(base + id.raw)
}

object Registry {
    suspend fun find(name: Name): Name = Name("R:" + name.text)
}

suspend fun tag(id: Id): String = "Id " + id.raw

suspend fun tag(id: Int): String = "Int " + id
