package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

class ClassNodeMatchersTest {
    private val abstractShape = node("kettle/Shape", Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "Shape.kt")
    private val concreteCircle = node("kettle/Circle", Opcodes.ACC_PUBLIC, "Shape.kt")

    private fun node(
        name: String,
        access: Int,
        sourceFile: String?
    ): ClassNode = ClassNode().apply {
        this.name = name
        this.access = access
        this.sourceFile = sourceFile
    }

    @Test
    fun `shouldBeAbstract returns the node when ACC_ABSTRACT is set`() {
        abstractShape.shouldBeAbstract() shouldBe abstractShape
    }

    @Test
    fun `shouldBeAbstract fails naming the class and its access`() {
        val error = shouldThrow<AssertionError> { concreteCircle.shouldBeAbstract() }

        error.message.orEmpty() shouldContain "kettle/Circle should carry ACC_ABSTRACT but its access was 0x0001"
    }

    @Test
    fun `shouldNotBeAbstract returns the node when ACC_ABSTRACT is clear`() {
        concreteCircle.shouldNotBeAbstract() shouldBe concreteCircle
    }

    @Test
    fun `shouldNotBeAbstract fails naming the class and its access`() {
        val error = shouldThrow<AssertionError> { abstractShape.shouldNotBeAbstract() }

        error.message.orEmpty() shouldContain "kettle/Shape should not carry ACC_ABSTRACT but its access was 0x0401"
    }

    @Test
    fun `shouldHaveSourceFile returns the node when the attribute matches`() {
        concreteCircle shouldHaveSourceFile "Shape.kt" shouldBe concreteCircle
    }

    @Test
    fun `shouldHaveSourceFile fails naming the class, the expected and the reported file`() {
        val error = shouldThrow<AssertionError> { concreteCircle shouldHaveSourceFile "ShapeExtras.kt" }

        error.message.orEmpty() shouldContain
            "kettle/Circle should report SourceFile=ShapeExtras.kt but reported Shape.kt"
    }
}
