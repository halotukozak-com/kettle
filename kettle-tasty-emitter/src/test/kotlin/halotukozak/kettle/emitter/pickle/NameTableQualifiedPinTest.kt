package halotukozak.kettle.emitter.pickle

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.sha256
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

/**
 * Pins the exact name-table bytes and returned indices of a fixed call sequence, so restructuring how dotted
 * names are interned cannot change an index or an entry. The literals were captured from the implementation
 * that interned each prefix by its full dotted string.
 */
class NameTableQualifiedPinTest {
    private companion object {
        const val FAILED = "IllegalArgumentException: Failed requirement."
    }

    private fun outcome(call: () -> Int): String = try {
        call().toString()
    } catch (e: IllegalArgumentException) {
        "${e::class.simpleName}: ${e.message}"
    }

    @Test
    fun `a fixed call sequence yields pinned indices, entry count and name-table bytes`() {
        val writer = NameTableWriter()
        val returned = listOf(
            outcome { writer.qualified(null) },
            outcome { writer.qualified(NES("Solo")) },
            outcome { writer.qualified(NES("a.b.c")) },
            outcome { writer.qualified(NES("a.b")) },
            outcome { writer.qualified(NES("a.b.c")) },
            outcome { writer.qualified(NES("a.x.y")) },
            outcome { writer.qualified(NES("z.a")) },
            outcome { writer.qualified(NES("a..b")) },
            outcome { writer.qualified(NES(".a")) },
            outcome { writer.qualified(NES("a.")) },
            outcome { writer.qualified(NES("..a")) },
            outcome { writer.signed("<init>", NES("java.lang.Object")) },
            outcome { writer.signed("foo", NES("a.b.c"), listOf(NES("a.b"), NES("x.y.z"))) },
            outcome {
                writer.signedRef(
                    writer.utf8("m"),
                    writer.qualified(NES("a.b")),
                    listOf(writer.qualified(NES("a.b.c"))),
                )
            },
            outcome { writer.objectClass(writer.utf8("Solo")) },
        )
        returned shouldEqual
            listOf(
                "1",
                "2",
                "7",
                "5",
                "7",
                "11",
                "13",
                "16",
                FAILED,
                "15",
                FAILED,
                "23",
                "27",
                "29",
                "30",
            )
        writer.size shouldEqual 31
        sha256(writer.toByteArray()) shouldEqual "7e351d7e28a9d02b5d58a7b86c29c4dc11a050b0241bd307151916077de99f39"
    }
}
