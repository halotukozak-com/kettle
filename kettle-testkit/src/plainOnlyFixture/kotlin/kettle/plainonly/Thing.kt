package kettle.plainonly

/**
 * A genuinely plain Kotlin class: a public zero-arg constructor, one ordinary (non-default,
 * non-operator) method, zero constructor properties, zero companion, zero enum entries. Shaped like
 * moshi-kotlin's own two real classes (`KotlinJsonAdapterFactory`), so RuntimeBackingSpec.allFor
 * legitimately returns zero specs for it -- the exact fixture this phase's whole-jar guard fix needs.
 */
class Thing {
    fun greet(name: String): String = "hi, $name"
}
