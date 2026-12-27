package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forAll
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves the reusable, NOT-Arrow-specific unsupported-feature registry: [KSourceLocation]'s rendering and
 * validation, every [UnsupportedConstruct] entry carrying a non-blank label, and
 * [UnsupportedFeature.render]'s backward-compatible prefix — the guarantee that existing diagnostic string
 * assertions keep passing unchanged.
 */
class UnsupportedFeatureTest {
    @Test
    fun `KSourceLocation toString includes the line number`() {
        KSourceLocation(NES("Either.kt"), 488).toString() shouldEqual "Either.kt:488"
    }

    @Test
    fun `KSourceLocation UNKNOWN renders as just the placeholder file name`() {
        KSourceLocation.UNKNOWN.toString() shouldEqual "<unknown>"
    }

    @Test
    fun `KSourceLocation rejects a negative line`() {
        shouldThrow<IllegalArgumentException> { KSourceLocation(NES("x"), -1) }
    }

    @Test
    fun `KSourceLocation rejects a blank file name`() {
        shouldThrow<IllegalArgumentException> { KSourceLocation(NES(""), 1) }
    }

    @Test
    fun `every UnsupportedConstruct entry has a non-blank label`() {
        UnsupportedConstruct.entries.forAll { construct ->
            construct.label.shouldNotBeBlank()
        }
    }

    @Test
    fun `every category the guide explains heads a section of the unsupported constructs page`() {
        val page = Files.readString(Path.of("..", "docs", "guide", "unsupported-constructs.md"))
        // Left out: INNER_CLASS covers only shapes kotlinc rejects, and the sealed-hierarchy diagnostic says by itself
        // what happens.
        val unexplained = setOf(UnsupportedConstruct.INNER_CLASS, UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE)
        (UnsupportedConstruct.entries - unexplained).forAll { construct ->
            page shouldContain "\n## ${construct.label.replaceFirstChar { it.uppercase() }}\n"
        }
    }

    @Test
    fun `the guide describes both reified variants`() {
        val page = Files.readString(Path.of("..", "docs", "guide", "unsupported-constructs.md"))
        val section = page.substringAfter("## Reified type parameter").substringBefore("## Nested-class type reference")
        section shouldContain "using ClassTag"
        section shouldContain "inline"
        section shouldContain "KTypeOf"
    }

    @Test
    fun `render starts with the pre-08-04 backward-compatible prefix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.MEMBER_NAME_COLLISION,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
        )
        feature.render() shouldStartWith "function kettle.sample.foo: some reason"
    }

    @Test
    fun `render with a real location includes the at-location suffix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.MEMBER_NAME_COLLISION,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
            location = KSourceLocation(NES("Either.kt"), 488),
        )
        feature.render() shouldContain "[at Either.kt:488]"
    }

    @Test
    fun `render ends with the bracketed category label and no internal tracker`() {
        UnsupportedConstruct.entries.forAll { construct ->
            val feature = UnsupportedFeature(
                construct = construct,
                declarationKind = NES("function"),
                declarationName = NES("kettle.sample.foo"),
                reason = NES("some reason"),
            )
            feature.render() shouldEndWith "[${construct.label}]"
            feature.render() shouldNotContain "tracked as"
        }
    }

    @Test
    fun `render with UNKNOWN location omits the at-location suffix`() {
        val feature = UnsupportedFeature(
            construct = UnsupportedConstruct.MEMBER_NAME_COLLISION,
            declarationKind = NES("function"),
            declarationName = NES("kettle.sample.foo"),
            reason = NES("some reason"),
        )
        feature.render() shouldNotContain "[at "
    }

    @Test
    fun `constructing with a blank declarationKind throws`() {
        shouldThrow<IllegalArgumentException> {
            UnsupportedFeature(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                NES(""),
                NES("kettle.sample.foo"),
                NES("reason"),
            )
        }
    }

    @Test
    fun `constructing with a blank declarationName throws`() {
        shouldThrow<IllegalArgumentException> {
            UnsupportedFeature(UnsupportedConstruct.MEMBER_NAME_COLLISION, NES("function"), NES(""), NES("reason"))
        }
    }

    @Test
    fun `constructing with a blank reason throws`() {
        shouldThrow<IllegalArgumentException> {
            UnsupportedFeature(
                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                NES("function"),
                NES("kettle.sample.foo"),
                NES(""),
            )
        }
    }
}
