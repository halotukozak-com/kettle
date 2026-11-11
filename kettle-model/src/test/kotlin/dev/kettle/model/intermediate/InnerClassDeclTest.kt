package dev.kettle.model.intermediate

import dev.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * [KClassDecl.isInner] / [KClassDecl.isOuterGeneric] and the [UnsupportedConstruct.INNER_CLASS] registry
 * row — model-level only. Extraction-level assertions live in `dev.kettle.plugin.InnerClassExtractionTest`;
 * mapper-level refusal assertions live in `dev.kettle.mapper.InnerClassMappingTest`.
 */
class InnerClassDeclTest {
    @Test
    fun `isInner round-trips and defaults to false so no pre-existing call site shifts`() {
        val plain = KClassDecl(NES("kettle.sample"), NES("Plain"), KPlainClass())
        plain.isInner.shouldBeFalse()

        val inner = KClassDecl(NES("kettle.sample"), NES("Inner"), KPlainClass(isInner = true))
        inner.isInner.shouldBeTrue()
    }

    // isInner and isValueClass now live on KPlainClass itself rather than on KClassDecl's flat
    // constructor, so there is no longer a positional call site for this test to pin.

    @Test
    fun `isOuterGeneric without isInner throws from init`() {
        shouldThrow<IllegalArgumentException> {
            KPlainClass(isInner = false, isOuterGeneric = true)
        }
    }

    @Test
    fun `UnsupportedFeature render contains the INNER_CLASS category and its INNER-01 tracker`() {
        val feature = UnsupportedFeature(
            UnsupportedConstruct.INNER_CLASS,
            NES("inner class"),
            NES("kettle.sample.Outer.Inner"),
            NES(
                "an inner class of a generic outer captures the outer's type parameters, which Kettle does not represent",
            ),
        )
        withClue(feature.render()) { feature.render() shouldContain "[inner class; tracked as INNER-01]" }
        UnsupportedConstruct.INNER_CLASS.label shouldBe "inner class"
    }
}
