package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import org.junit.jupiter.api.Test

/** The hashes are the ones kotlinc wrote into the real `kotlin.text.unicode.CodePoint` and `kotlin.time.Duration`. */
class ValueClassManglingTest {
    private val codePoint = "kotlin/text/unicode/CodePoint"

    private fun bridge(
        descriptor: String,
        paramBridgedIndices: Set<Int> = emptySet(),
        returnBridged: Boolean = false,
    ) = RuntimeBackingSpec.ValueClassMemberBridge(
        name = NES("minus"),
        descriptor = Descriptor(descriptor),
        hostInternalName = JvmInternalName(codePoint),
        hostName = NES("minus"),
        underlyingFieldName = NES("value"),
        returnBridged = returnBridged,
        paramBridgedIndices = paramBridgedIndices,
    )

    @Test
    fun `a value class parameter hashes to the suffix kotlinc gives minus of a CodePoint`() {
        val minusCodePoint = bridge("(L$codePoint;)I", paramBridgedIndices = setOf(0))

        ValueClassMangling.suffixesOf(minusCodePoint) shouldContain "9H9ifzQ"
    }

    @Test
    fun `a value class return alone hashes to the suffix kotlinc gives minus of an Int`() {
        val minusInt = bridge("(I)L$codePoint;", returnBridged = true)

        val suffixes = ValueClassMangling.suffixesOf(minusInt)

        suffixes shouldContain "0ZsbHTE"
        suffixes shouldNotContain "9H9ifzQ"
    }

    @Test
    fun `a signature that names no value class has no suffix`() {
        ValueClassMangling.suffixesOf(bridge("(I)I")).shouldBeEmpty()
    }

    @Test
    fun `a parameter that is not a value class hashes as an underscore`() {
        val adjustSpan = bridge("(ILkettle/sample/Span;)J", paramBridgedIndices = setOf(1))

        ValueClassMangling.suffixesOf(adjustSpan) shouldContain "-ntV574"
    }
}
