package halotukozak.kettle.util

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.should
import java.nio.file.Path

private const val LISTED_ENTRIES = 10

private fun Path.entryNames(): Set<String> = ZipFile(toFile()).use { it.names }

/** The jar holds an entry called [name]. */
fun containEntry(name: String): Matcher<Path> = Matcher { jar ->
    val names = jar.entryNames()
    MatcherResult(
        name in names,
        { "$jar should contain $name but had ${names.take(LISTED_ENTRIES)}" },
        { "$jar should not contain $name but does" },
    )
}

/** Asserts the jar holds an entry called [name] and returns that entry's bytes. */
infix fun Path.shouldContainEntry(name: String): ByteArray {
    this should containEntry(name)
    return ZipFile(toFile()).use { it.getBytes(name).shouldNotBeNull() }
}
