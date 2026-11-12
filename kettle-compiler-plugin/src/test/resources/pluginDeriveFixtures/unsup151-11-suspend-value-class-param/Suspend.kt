package kettle.sample

@JvmInline
value class UserId(val raw: String)

suspend fun describe(id: UserId, n: Int): String = id.raw + "#" + n

suspend fun lengthOf(id: UserId): Int = id.raw.length

class Directory(val tag: String) {
    suspend fun lookup(id: UserId): String = tag + "/" + id.raw
}

object Registry {
    suspend fun find(id: UserId): String = "R:" + id.raw
}
