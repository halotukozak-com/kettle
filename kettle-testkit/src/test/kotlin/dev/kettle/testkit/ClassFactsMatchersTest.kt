package dev.kettle.testkit

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.should
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNot
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class ClassFactsMatchersTest {
    private val facts = ClassFacts(
        internalName = "kettle/gt/Point",
        superName = "java/lang/Object",
        interfaces = [],
        access = 0,
        methods = [DeclaredMember("x", "()I", 0), DeclaredMember("copy", "(II)Lkettle/gt/Point;", 0)],
        fields = [DeclaredMember("x", "I", 0)],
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
            .message.orEmpty() shouldContain "should not declare method x()I"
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
        (facts shouldHaveMethod ("x" to "()I")) shouldBe facts
        facts.shouldHaveMethod("copy", "(II)Lkettle/gt/Point;") shouldBe facts
        (facts shouldHaveField ("x" to "I")) shouldBe facts
        facts.shouldHaveField("x", "I") shouldBe facts
        (facts shouldNotHaveMethod ("y" to "()I")) shouldBe facts
        facts.shouldNotHaveMethod("y", "()I") shouldBe facts
        (facts shouldNotHaveField ("y" to "I")) shouldBe facts
        facts.shouldNotHaveField("y", "I") shouldBe facts
        shouldThrow<AssertionError> { facts shouldNotHaveMethod ("x" to "()I") }
        shouldThrow<AssertionError> { facts.shouldNotHaveField("x", "I") }
        shouldThrow<AssertionError> { facts.shouldHaveMethod("y", "()I") }
    }
}
