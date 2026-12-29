package kettle.sample

class Key(val bytes: String)

private val LEGACY: () -> String = { "legacy" }

class NonceManager private constructor(
    val key: Key,
    val algorithm: String = "HmacSHA256",
    val timeoutMillis: Long = 6000,
    private val generator: suspend () -> String,
    @Suppress("UNUSED_PARAMETER") dummy: Unit,
) {
    constructor(
        key: Key,
        algorithm: String = "HmacSHA256",
        timeoutMillis: Long = 6000,
        generator: suspend () -> String = { "suspend" },
    ) : this(key, algorithm, timeoutMillis, generator, Unit)

    @Deprecated("hidden", level = DeprecationLevel.HIDDEN)
    constructor(
        key: Key,
        algorithm: String = "HmacSHA256",
        timeoutMillis: Long = 60000,
        generator: () -> String = LEGACY,
    ) : this(key, algorithm, timeoutMillis, { generator() }, Unit)

    fun describe(): String = "${key.bytes}:$algorithm:$timeoutMillis"
}
