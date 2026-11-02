package dev.kettle.util

/** A non-blank identifier. Replaces scattered `require(x.isNotBlank())` guards with a type that cannot hold one. */
@JvmInline
value class Name(val value: String) {
    init {
        require(value.isNotBlank())
    }

    override fun toString(): String = value

    operator fun component1(): String = value
}
