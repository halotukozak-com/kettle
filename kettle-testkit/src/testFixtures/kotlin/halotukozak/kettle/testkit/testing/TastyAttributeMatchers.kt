package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private const val TASTY_SECTION = "TASTY"

/** The class bytes, decoded as ISO-8859-1 text, contain a `TASTY` attribute marker. */
fun carryTastyAttribute(entryName: String): Matcher<ByteArray> = Matcher { bytes ->
    MatcherResult(
        TASTY_SECTION in bytes.toString(Charsets.ISO_8859_1),
        { "$entryName (${bytes.size} bytes) should carry a $TASTY_SECTION attribute but does not" },
        { "$entryName (${bytes.size} bytes) should not carry a $TASTY_SECTION attribute but does" },
    )
}

/** The class bytes contain the given TASTY UUID bytes verbatim. */
fun carryTastyUuid(uuid: List<Byte>, entryName: String): Matcher<ByteArray> = Matcher { bytes ->
    MatcherResult(
        containsSubsequence(bytes, uuid),
        { "$entryName (${bytes.size} bytes) should carry the TASTY UUID bytes $uuid verbatim but does not" },
        { "$entryName (${bytes.size} bytes) should not carry the TASTY UUID bytes $uuid but does" },
    )
}

private fun containsSubsequence(haystack: ByteArray, needle: List<Byte>): Boolean {
    for (start in 0..haystack.size - needle.size) {
        if (needle.indices.all { haystack[start + it] == needle[it] }) {
            return true
        }
    }
    return false
}

/** Asserts the bytes of the class entry [entryName] carry a `TASTY` attribute. */
@IgnorableReturnValue
infix fun ByteArray.shouldCarryTastyAttribute(entryName: String): ByteArray =
    apply { this should carryTastyAttribute(entryName) }

/** Asserts the bytes of the class entry [entryName] hold [uuid] verbatim. */
@IgnorableReturnValue
fun ByteArray.shouldCarryTastyUuid(uuid: List<Byte>, entryName: String): ByteArray =
    apply { this should carryTastyUuid(uuid, entryName) }
