package halotukozak.kettle.plugin.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class AccessBitsMatchersTest {
    private val publicStatic = 0x0009

    @Test
    fun `shouldHaveAllAccessBits passes when every requested bit is set`() {
        publicStatic shouldHaveAllAccessBits 0x0001
        publicStatic shouldHaveAllAccessBits 0x0009
    }

    @Test
    fun `shouldHaveAllAccessBits fails and names the missing bits`() {
        val failure = shouldThrow<AssertionError> { publicStatic shouldHaveAllAccessBits 0x0401 }
        failure.message shouldEqual "access flags 0x9 should include 0x401 but lack 0x400"
    }

    @Test
    fun `shouldHaveNoAccessBits passes when none of the bits is set`() {
        publicStatic shouldHaveNoAccessBits 0x0010
    }

    @Test
    fun `shouldHaveNoAccessBits fails and names the bits that are set`() {
        val failure = shouldThrow<AssertionError> { publicStatic shouldHaveNoAccessBits 0x0008 }
        failure.message shouldEqual "access flags 0x9 should not include 0x8 but include 0x8"
    }
}
