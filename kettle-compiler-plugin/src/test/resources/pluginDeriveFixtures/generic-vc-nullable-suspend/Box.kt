package kettle.sample

@JvmInline
value class Box<T>(val v: T)

suspend fun loadMaybe(b: Box<String>?): String = if (b == null) "none" else "some:" + b.v

suspend fun produceMaybe(s: String): Box<String>? = if (s.isEmpty()) null else Box(s)

class Loader {
    suspend fun load(b: Box<String>?): String = if (b == null) "none" else "member:" + b.v

    suspend fun produce(s: String): Box<String>? = if (s.isEmpty()) null else Box(s)
}
