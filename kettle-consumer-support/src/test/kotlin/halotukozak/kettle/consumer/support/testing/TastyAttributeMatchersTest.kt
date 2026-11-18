package halotukozak.kettle.consumer.support.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class TastyAttributeMatchersTest {
    private val withTasty = "xxCAFETASTYyy".toByteArray(Charsets.ISO_8859_1)
    private val withoutTasty = "xxCAFEyy".toByteArray(Charsets.ISO_8859_1)

    @Test
    fun `shouldCarryTastyAttribute accepts bytes holding the marker and returns them`() {
        withTasty.shouldCarryTastyAttribute().toList() shouldEqual withTasty.toList()
    }

    @Test
    fun `shouldCarryTastyAttribute fails with the byte count when the marker is missing`() {
        val error = shouldThrow<AssertionError> { withoutTasty.shouldCarryTastyAttribute() }

        error.message.orEmpty() shouldContain "class bytes (8 bytes) should carry a TASTY attribute but did not"
    }

    @Test
    fun `shouldNotCarryTastyAttribute accepts bytes without the marker`() {
        withoutTasty.shouldNotCarryTastyAttribute().toList() shouldEqual withoutTasty.toList()
    }

    @Test
    fun `shouldNotCarryTastyAttribute fails when the marker is present`() {
        val error = shouldThrow<AssertionError> { withTasty.shouldNotCarryTastyAttribute() }

        error.message.orEmpty() shouldContain "class bytes (13 bytes) should not carry a TASTY attribute but did"
    }

    @Test
    fun `shouldContainTastyUuid accepts a contiguous run`() {
        val uuid = byteArrayOf(1, 2, 3)

        (byteArrayOf(9, 1, 2, 3, 9) shouldContainTastyUuid uuid).toList() shouldEqual
            byteArrayOf(9, 1, 2, 3, 9).toList()
    }

    @Test
    fun `shouldContainTastyUuid fails printing the expected bytes in hex`() {
        val uuid = byteArrayOf(1, 2, -1)

        val error = shouldThrow<AssertionError> { byteArrayOf(1, 2, 9, -1) shouldContainTastyUuid uuid }

        error.message.orEmpty() shouldContain "bytes (4 bytes) should contain the 3 bytes 0102ff verbatim but did not"
    }

    @Test
    fun `shouldContainTastyUuid fails when the haystack is shorter than the run`() {
        val error = shouldThrow<AssertionError> { byteArrayOf(1) shouldContainTastyUuid byteArrayOf(1, 2) }

        error.message.orEmpty() shouldContain "bytes (1 bytes) should contain the 2 bytes 0102 verbatim but did not"
    }
}
