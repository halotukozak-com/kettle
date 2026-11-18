package halotukozak.kettle.gradle.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class ToolLeakMatchersTest {
    @Test
    fun `shouldNotLeakToolEntry accepts an empty hit list`() {
        val hits = emptyList<String>()

        hits.shouldNotLeakToolEntry("asm", "the classpath") shouldEqual hits
    }

    @Test
    fun `shouldNotLeakToolEntry fails naming the artifact, the scope and every hit`() {
        val hits = ["/cp/asm-9.7.jar", "/cp/asm-tree-9.7.jar"]

        val error = shouldThrow<AssertionError> { hits.shouldNotLeakToolEntry("asm", "[compile] the classpath") }

        error.message.orEmpty() shouldContain
            "tool artifact 'asm' should not leak onto [compile] the classpath but matched 2 entries: " +
            "[/cp/asm-9.7.jar, /cp/asm-tree-9.7.jar]"
    }
}
