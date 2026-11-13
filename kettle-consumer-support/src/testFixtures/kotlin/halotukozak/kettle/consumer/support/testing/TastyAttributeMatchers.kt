package halotukozak.kettle.consumer.support.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot

private const val TASTY_MARKER = "TASTY"

private fun ByteArray.containsMarker(): Boolean = TASTY_MARKER in toString(Charsets.ISO_8859_1)

private fun ByteArray.indexOfSubArray(needle: ByteArray): Int {
    for (start in 0..size - needle.size) {
        if (needle.indices.all { this[start + it] == needle[it] }) return start
    }
    return -1
}

private fun ByteArray.describe(): String = "$size bytes " + joinToString("") { "%02x".format(it) }

/** The class-file bytes contain the `TASTY` attribute name. */
fun carryTastyAttribute(): Matcher<ByteArray> = Matcher { classBytes ->
    MatcherResult(
        classBytes.containsMarker(),
        { "class bytes (${classBytes.size} bytes) should carry a $TASTY_MARKER attribute but did not" },
        { "class bytes (${classBytes.size} bytes) should not carry a $TASTY_MARKER attribute but did" },
    )
}

/** Asserts the class-file bytes carry a `TASTY` attribute. */
@IgnorableReturnValue
fun ByteArray.shouldCarryTastyAttribute(): ByteArray = apply { this should carryTastyAttribute() }

/** Asserts the class-file bytes carry no `TASTY` attribute. */
@IgnorableReturnValue
fun ByteArray.shouldNotCarryTastyAttribute(): ByteArray = apply { this shouldNot carryTastyAttribute() }

/** The bytes contain [expected] as a contiguous run. */
fun containByteRun(expected: ByteArray): Matcher<ByteArray> = Matcher { bytes ->
    MatcherResult(
        bytes.indexOfSubArray(expected) >= 0,
        { "bytes (${bytes.size} bytes) should contain the ${expected.describe()} verbatim but did not" },
        { "bytes (${bytes.size} bytes) should not contain the ${expected.describe()} but did" },
    )
}

/** Asserts the class-file bytes contain [uuid] (a `.tasty` file's UUID) verbatim. */
@IgnorableReturnValue
infix fun ByteArray.shouldContainTastyUuid(uuid: ByteArray): ByteArray = apply { this should containByteRun(uuid) }
