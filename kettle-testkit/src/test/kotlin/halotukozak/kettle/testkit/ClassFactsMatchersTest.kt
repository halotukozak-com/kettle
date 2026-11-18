package halotukozak.kettle.testkit

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class ClassFactsMatchersTest {
    private val facts = ClassFacts(
        internalName = JvmInternalName("kettle/gt/Point"),
        superName = JvmInternalName("java/lang/Object"),
        interfaces = [],
        access = 0,
        methods = [
            DeclaredMember(
                NES("x"),
                Descriptor("()I"),
                0,
            ), DeclaredMember(NES("copy"), Descriptor("(II)Lkettle/gt/Point;"), 0),
        ],
        fields = [DeclaredMember(NES("x"), Descriptor("I"), 0)],
    )

    @Test
    fun `a declared method satisfies haveMethod`() {
        facts should haveMethod("x", "()I")
    }

    @Test
    fun `a missing method fails with the class, the signature and the declared methods`() {
        val error = shouldThrow<AssertionError> { facts should haveMethod("y", "()I") }

        error.message.orEmpty() shouldContain "kettle/gt/Point should declare method y()I"
        error.message.orEmpty() shouldContain "declared methods were: [copy(II)Lkettle/gt/Point;, x()I]"
    }

    @Test
    fun `a declared method fails shouldNot haveMethod`() {
        shouldThrow<AssertionError> { facts shouldNot haveMethod("x", "()I") }
            .message
            .orEmpty() shouldContain "should not declare method x()I"
    }

    @Test
    fun `a declared field satisfies haveField`() {
        facts should haveField("x", "I")
    }

    @Test
    fun `a missing field fails with the class, the field and the declared fields`() {
        val error = shouldThrow<AssertionError> { facts should haveField("y", "I") }

        error.message.orEmpty() shouldContain "kettle/gt/Point should declare field y:I"
        error.message.orEmpty() shouldContain "declared fields were: [x:I]"
    }

    @Test
    fun `the shouldHave wrappers return the receiver and the negations reject present members`() {
        (facts shouldHaveMethod ("x" to "()I")) shouldEqual facts
        facts.shouldHaveMethod("copy", "(II)Lkettle/gt/Point;") shouldEqual facts
        (facts shouldHaveField ("x" to "I")) shouldEqual facts
        facts.shouldHaveField("x", "I") shouldEqual facts
        (facts shouldNotHaveMethod ("y" to "()I")) shouldEqual facts
        facts.shouldNotHaveMethod("y", "()I") shouldEqual facts
        (facts shouldNotHaveField ("y" to "I")) shouldEqual facts
        facts.shouldNotHaveField("y", "I") shouldEqual facts
        shouldThrow<AssertionError> { facts shouldNotHaveMethod ("x" to "()I") }
        shouldThrow<AssertionError> { facts.shouldNotHaveField("x", "I") }
        shouldThrow<AssertionError> { facts.shouldHaveMethod("y", "()I") }
    }

    @Test
    fun `shouldHaveInternalName passes for the class name, returns the receiver and reports a mismatch`() {
        (facts shouldHaveInternalName JvmInternalName("kettle/gt/Point")) shouldEqual facts

        shouldThrow<AssertionError> { facts shouldHaveInternalName JvmInternalName("kettle/gt/Other") }
            .message
            .orEmpty() shouldContain "class should be named kettle/gt/Other but was kettle/gt/Point"
    }

    @Test
    fun `shouldHaveSuperName passes for the super class, accepts null and reports a mismatch`() {
        (facts shouldHaveSuperName JvmInternalName("java/lang/Object")) shouldEqual facts
        (rootFacts shouldHaveSuperName null) shouldEqual rootFacts

        shouldThrow<AssertionError> { facts shouldHaveSuperName JvmInternalName("kettle/gt/Base") }
            .message
            .orEmpty() shouldContain
            "kettle/gt/Point should extend kettle/gt/Base but extended java/lang/Object"
        shouldThrow<AssertionError> { facts shouldHaveSuperName null }
            .message
            .orEmpty() shouldContain "kettle/gt/Point should extend null but extended java/lang/Object"
        shouldThrow<AssertionError> { rootFacts shouldHaveSuperName JvmInternalName("java/lang/Object") }
            .message
            .orEmpty() shouldContain "java/lang/Object should extend java/lang/Object but extended null"
    }

    @Test
    fun `shouldHaveAccessFlag and shouldNotHaveAccessFlag check one flag and report the raw access`() {
        val publicFinal = DeclaredMember(NES("x"), Descriptor("()I"), PUBLIC or FINAL)

        (publicFinal shouldHaveAccessFlag PUBLIC) shouldEqual publicFinal
        (publicFinal shouldNotHaveAccessFlag STATIC) shouldEqual publicFinal

        shouldThrow<AssertionError> { publicFinal shouldHaveAccessFlag STATIC }
            .message
            .orEmpty() shouldContain "x()I should have access flag 0x8 but access was 0x11"
        shouldThrow<AssertionError> { publicFinal shouldNotHaveAccessFlag FINAL }
            .message
            .orEmpty() shouldContain "x()I should not have access flag 0x10 but access was 0x11"
    }

    private val rootFacts = ClassFacts(
        internalName = JvmInternalName("java/lang/Object"),
        superName = null,
        interfaces = [],
        access = 0,
        methods = [],
        fields = [],
    )

    private companion object {
        const val PUBLIC = 0x0001
        const val STATIC = 0x0008
        const val FINAL = 0x0010
    }
}
