package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class TastyAttributeMatchersTest {
    private val uuid = listOf<Byte>(1, 2, 3)
    private val withTasty = "xxTASTYxx".toByteArray(Charsets.ISO_8859_1)
    private val withUuid = byteArrayOf(9, 1, 2, 3, 9)
    private val plain = "plain".toByteArray(Charsets.ISO_8859_1)

    @Test
    fun `shouldCarryTastyAttribute returns the bytes when TASTY is present`() {
        (withTasty shouldCarryTastyAttribute "Point.class").toList() shouldEqual withTasty.toList()
    }

    @Test
    fun `shouldCarryTastyAttribute fails naming the entry and its size`() {
        val error = shouldThrow<AssertionError> { plain shouldCarryTastyAttribute "Point.class" }

        error.message.orEmpty() shouldContain "Point.class (5 bytes) should carry a TASTY attribute but does not"
    }

    @Test
    fun `shouldCarryTastyUuid returns the bytes when the uuid occurs verbatim`() {
        withUuid.shouldCarryTastyUuid(uuid, "Point.class").toList() shouldEqual withUuid.toList()
    }

    @Test
    fun `shouldCarryTastyUuid fails naming the entry and the uuid`() {
        val error = shouldThrow<AssertionError> { plain.shouldCarryTastyUuid(uuid, "Point.class") }

        error.message.orEmpty() shouldContain
            "Point.class (5 bytes) should carry the TASTY UUID bytes [1, 2, 3] verbatim but does not"
    }

    @Test
    fun `shouldCarryTastyUuid fails on a haystack shorter than the uuid`() {
        val error = shouldThrow<AssertionError> { byteArrayOf(1).shouldCarryTastyUuid(uuid, "Tiny.class") }

        error.message.orEmpty() shouldContain "Tiny.class (1 bytes) should carry the TASTY UUID bytes"
    }
}
