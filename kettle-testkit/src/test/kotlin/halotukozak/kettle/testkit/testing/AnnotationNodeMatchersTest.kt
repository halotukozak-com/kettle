package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode

class AnnotationNodeMatchersTest {
    private val metadata = AnnotationNode("Lkotlin/Metadata;").apply {
        values = mutableListOf<Any?>("k", 1, "mv", listOf(2, 1, 0), "xi", 48)
    }

    private fun classWith(vararg annotations: AnnotationNode) = ClassNode().apply {
        name = "kettle/skew/Pair2"
        visibleAnnotations = annotations.toMutableList()
    }

    @Test
    fun `shouldHaveValue returns the value stored under the key`() {
        metadata shouldHaveValue "mv" shouldEqual listOf(2, 1, 0)
        metadata shouldHaveValue "xi" shouldEqual 48
    }

    @Test
    fun `shouldHaveValue fails naming the key the descriptor and the existing keys`() {
        val error = shouldThrow<AssertionError> { metadata shouldHaveValue "d1" }

        error.message.orEmpty() shouldContain "'d1'"
        error.message.orEmpty() shouldContain "Lkotlin/Metadata;"
        error.message.orEmpty() shouldContain "[k, mv, xi]"
    }

    @Test
    fun `shouldHaveValue fails when the annotation has no values`() {
        val error = shouldThrow<AssertionError> { AnnotationNode("Lfoo/Bar;") shouldHaveValue "mv" }

        error.message.orEmpty() shouldContain "Lfoo/Bar;"
        error.message.orEmpty() shouldContain "keys were: []"
    }

    @Test
    fun `haveAnnotationValue negated fails when the key exists`() {
        metadata shouldNot haveAnnotationValue("d1")
        val error = shouldThrow<AssertionError> { metadata shouldNot haveAnnotationValue("mv") }

        error.message.orEmpty() shouldContain "should not have a value for key 'mv'"
    }

    @Test
    fun `shouldHaveVisibleAnnotation returns the annotation node`() {
        val node = classWith(AnnotationNode("Lother/Marker;"), metadata)

        (node shouldHaveVisibleAnnotation "Lkotlin/Metadata;") shouldEqual metadata
    }

    @Test
    fun `shouldHaveVisibleAnnotation fails naming the descriptor and the annotations found`() {
        val error = shouldThrow<AssertionError> {
            classWith(AnnotationNode("Lother/Marker;")) shouldHaveVisibleAnnotation "Lkotlin/Metadata;"
        }

        error.message.orEmpty() shouldContain "kettle/skew/Pair2"
        error.message.orEmpty() shouldContain "Lkotlin/Metadata;"
        error.message.orEmpty() shouldContain "Lother/Marker;"
    }

    @Test
    fun `shouldHaveVisibleAnnotation fails on a class without annotations`() {
        val bare = ClassNode().apply { name = "a/B" }

        val error = shouldThrow<AssertionError> { bare shouldHaveVisibleAnnotation "Lkotlin/Metadata;" }

        error.message.orEmpty() shouldContain "carried: []"
        bare shouldNot haveVisibleAnnotation("Lkotlin/Metadata;")
        classWith(metadata) should haveVisibleAnnotation("Lkotlin/Metadata;")
    }

    @Test
    fun `metadataVersion reads the mv array and fails when Metadata or mv is missing`() {
        classWith(metadata).metadataVersion() shouldEqual listOf(2, 1, 0)

        val noMv = AnnotationNode("Lkotlin/Metadata;").apply { values = mutableListOf<Any?>("k", 1) }
        shouldThrow<AssertionError> { classWith(noMv).metadataVersion() }.message.orEmpty() shouldContain "'mv'"
        shouldThrow<AssertionError> { classWith().metadataVersion() }.message.orEmpty() shouldContain
            "Lkotlin/Metadata;"
    }
}
