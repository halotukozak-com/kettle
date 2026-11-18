package halotukozak.kettle.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class DescriptorTest {
    @Test
    fun `primitive, object and array field descriptors are accepted`() {
        listOf("I", "Z", "J", "V", "Ljava/lang/String;", "Lkettle/sample/Outer\$Inner;", "[I", "[[Ljava/lang/Object;")
            .forEach { Descriptor(it).toString() shouldEqual it }
    }

    @Test
    fun `method descriptors are accepted`() {
        listOf("()V", "(I)Ljava/lang/String;", "(Lkettle/sample/Point;[JD)[I").forEach {
            Descriptor(it).toString() shouldEqual it
        }
    }

    @Test
    fun `blank, dotted and malformed descriptors are rejected`() {
        listOf(
            "",
            "   ",
            "java.lang.String",
            "Ljava.lang.String;",
            "kettle/sample/Widget",
            "Ljava/lang/String",
            "(I",
            "X",
        ).forEach { shouldThrow<IllegalArgumentException> { Descriptor(it) } }
    }

    @Test
    fun `toString is the raw value so sidecar text is unchanged`() {
        "root ${Descriptor("Lkettle/sample/Point;")}" shouldEqual "root Lkettle/sample/Point;"
    }

    @Test
    fun `is a CharSequence so string predicates work without toString`() {
        val descriptor = Descriptor("(ILjava/lang/String;)V")
        descriptor.length shouldEqual 22
        descriptor.substringAfterLast(')') shouldEqual "V"
        descriptor.startsWith("(") shouldEqual true
        descriptor[1] shouldEqual 'I'
    }

    @Test
    fun `toNonEmptyString bridges to the shared name type`() {
        Descriptor("I").toNonEmptyString() shouldEqual NES("I")
    }

    @Test
    fun `descriptors compare by their raw value`() {
        (Descriptor("I") < Descriptor("J")) shouldEqual true
    }

    @Test
    fun `toDescriptor validates and toDescriptorOrNull returns null for invalid input`() {
        "(I)V".toDescriptor() shouldEqual Descriptor("(I)V")
        shouldThrow<IllegalArgumentException> { "java.lang.String".toDescriptor() }
        "[I".toDescriptorOrNull() shouldEqual Descriptor("[I")
        "kettle/sample/Widget".toDescriptorOrNull() shouldEqual null
    }

    @Test
    fun `plus appends text and keeps the type`() {
        Descriptor("(I)") + "V" shouldEqual Descriptor("(I)V")
        shouldThrow<IllegalArgumentException> { Descriptor("(I)") + "Q" }
    }
}
