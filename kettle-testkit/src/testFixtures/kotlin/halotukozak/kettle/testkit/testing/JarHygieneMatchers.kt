package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private val SIGNATURE_ENTRY = Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""")
private const val VERSIONED_PREFIX = "META-INF/versions/"
private val KETTLE_MARKERS = listOf("TASTY", "halotukozak/kettle")

/** The jar entry names contain no `.SF`, `.RSA`, `.DSA` or `.EC` signature file under `META-INF/`. */
fun beUnsignedJar(): Matcher<Collection<String>> = Matcher { names ->
    val signatures = names.filter { SIGNATURE_ENTRY.matches(it) }
    MatcherResult(
        signatures.isEmpty(),
        { "jar should be unsigned but carries signature entries $signatures" },
        { "jar should carry signature entries but none of ${names.size} entries is one" },
    )
}

/** The jar entry names contain no `META-INF/versions/` entry, so the jar is single-release. */
fun beSingleReleaseJar(): Matcher<Collection<String>> = Matcher { names ->
    val versioned = names.filter { it.startsWith(VERSIONED_PREFIX) }
    MatcherResult(
        versioned.isEmpty(),
        { "jar should be single-release but carries versioned entries $versioned" },
        { "jar should be multi-release but none of ${names.size} entries is under $VERSIONED_PREFIX" },
    )
}

/** Asserts the jar entry names hold no signature file. */
@IgnorableReturnValue
fun Collection<String>.shouldBeUnsignedJar(): Collection<String> = apply { this should beUnsignedJar() }

/** Asserts the jar entry names hold no `META-INF/versions/` entry. */
@IgnorableReturnValue
fun Collection<String>.shouldBeSingleReleaseJar(): Collection<String> = apply { this should beSingleReleaseJar() }

/** The class bytes, decoded as ISO-8859-1 text, contain neither a `TASTY` section nor a `halotukozak/kettle` reference. */
fun beFreeOfKettleMarkers(entryName: String): Matcher<String> = Matcher { text ->
    val found = KETTLE_MARKERS.filter { it in text }
    MatcherResult(
        found.isEmpty(),
        { "$entryName should not have been produced by Kettle but its bytes contain $found" },
        { "$entryName should have been produced by Kettle but its bytes contain none of $KETTLE_MARKERS" },
    )
}

/** Asserts the decoded class bytes of [entryName] carry no `TASTY` and no `halotukozak/kettle` marker. */
@IgnorableReturnValue
infix fun String.shouldBeFreeOfKettleMarkers(entryName: String): String =
    apply { this should beFreeOfKettleMarkers(entryName) }
