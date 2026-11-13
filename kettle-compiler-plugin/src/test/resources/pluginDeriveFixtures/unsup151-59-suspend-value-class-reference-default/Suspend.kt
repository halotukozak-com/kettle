package kettle.sample

@JvmInline
value class UserId(val raw: String)

suspend fun userWithSuffix(raw: String, suffix: String = "!"): UserId = UserId(raw + suffix)

class Registry(val prefix: String) {
    suspend fun userOf(raw: String, suffix: String = "!"): UserId = UserId(prefix + raw + suffix)
}
