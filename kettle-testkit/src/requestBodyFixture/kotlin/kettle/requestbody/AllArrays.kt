package kettle.requestbody

/**
 * Phase 32 / 32-01 (BYTEARRAY-01) — 32-RESEARCH.md § "Common Pitfalls" Pitfall 3, at rung 3.
 *
 * This is a PLAIN-KOTLINC fixture with NO `dev.kettle` dependency of any kind (source set
 * `requestBodyFixture`, package `kettle.requestbody`).
 *
 * `Scala3TypeMapping.BUILTINS` has NO entry for ANY of Kotlin's eight JVM-primitive-array types
 * (`ByteArray`/`IntArray`/`LongArray`/`ShortArray`/`FloatArray`/`DoubleArray`/`BooleanArray`/
 * `CharArray`) — they are Kotlin-compiler "magic" types with no physical `.class` file, exactly like
 * `kotlin.FunctionN` was before FIDELITY-07. Each falls through to the generic "unknown class" path and
 * pickles as an unresolvable `kotlin.ByteArray`-style TYPEREF. A fix scoped to literally only
 * `ByteArray` (the one type BYTEARRAY-01's naming and the real `RequestBody` trigger focus attention
 * on) would leave SEVEN near-identical latent bugs undiscovered until the next real library trips over
 * one (Pitfall 3).
 *
 * This `object` is the mechanical guard that the WHOLE table is fixed, not one row: one method per each
 * of the eight primitive-array types, each returning something derived from its argument so a real JVM
 * execution proves the round trip rather than a mere `.success` boolean. `RequestBodyFixtureTest`
 * method 4 calls all eight with distinct ascending lengths and asserts the executed value is exactly
 * `1|2|3|4|5|6|7|8`, so a wrong dispatch shows up in the value, not just in a pass/fail.
 */
object AllArrays {
    fun bytes(a: ByteArray): Int = a.size

    fun ints(a: IntArray): Int = a.size

    fun longs(a: LongArray): Int = a.size

    fun shorts(a: ShortArray): Int = a.size

    fun floats(a: FloatArray): Int = a.size

    fun doubles(a: DoubleArray): Int = a.size

    fun booleans(a: BooleanArray): Int = a.size

    fun chars(a: CharArray): Int = a.size
}
