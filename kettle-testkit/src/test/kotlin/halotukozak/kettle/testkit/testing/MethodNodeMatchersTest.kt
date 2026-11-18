package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodNode

class MethodNodeMatchersTest {
    private val abstractMethod =
        method("contentType", "()Lokhttp3/MediaType;", Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT)
    private val finalMethod = method("sha256", "()Ljava/lang/String;", Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL)
    private val openMethod = method("isDuplex", "()Z", Opcodes.ACC_PUBLIC)

    private fun method(
        name: String,
        desc: String,
        access: Int
    ): MethodNode = MethodNode(access, name, desc, null, null)

    @Test
    fun `shouldBeAbstract returns the method when ACC_ABSTRACT is set`() {
        abstractMethod.shouldBeAbstract() shouldEqual abstractMethod
    }

    @Test
    fun `shouldBeAbstract fails naming the method and its access`() {
        val error = shouldThrow<AssertionError> { openMethod.shouldBeAbstract() }

        error.message.orEmpty() shouldContain "isDuplex()Z should carry ACC_ABSTRACT but its access was 0x0001"
    }

    @Test
    fun `shouldNotBeAbstract fails naming the method and its access`() {
        val error = shouldThrow<AssertionError> { abstractMethod.shouldNotBeAbstract() }

        error.message.orEmpty() shouldContain
            "contentType()Lokhttp3/MediaType; should not carry ACC_ABSTRACT but its access was 0x0401"
    }

    @Test
    fun `shouldNotBeAbstract returns the method when ACC_ABSTRACT is clear`() {
        finalMethod.shouldNotBeAbstract() shouldEqual finalMethod
    }

    @Test
    fun `shouldBeFinal returns the method when ACC_FINAL is set`() {
        finalMethod.shouldBeFinal() shouldEqual finalMethod
    }

    @Test
    fun `shouldBeFinal fails naming the method and its access`() {
        val error = shouldThrow<AssertionError> { openMethod.shouldBeFinal() }

        error.message.orEmpty() shouldContain "isDuplex()Z should carry ACC_FINAL but its access was 0x0001"
    }

    @Test
    fun `shouldNotBeFinal fails naming the method and its access`() {
        val error = shouldThrow<AssertionError> { finalMethod.shouldNotBeFinal() }

        error.message.orEmpty() shouldContain
            "sha256()Ljava/lang/String; should not carry ACC_FINAL but its access was 0x0011"
    }

    @Test
    fun `shouldNotBeFinal returns the method when ACC_FINAL is clear`() {
        openMethod.shouldNotBeFinal() shouldEqual openMethod
    }
}
