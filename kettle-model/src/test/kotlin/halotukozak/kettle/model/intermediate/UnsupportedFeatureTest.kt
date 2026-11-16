package halotukozak.kettle.model.intermediate

import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldNotContainAnyOf
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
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
        KSourceLocation(NES("Either.kt"), 488).toString() shouldBe "Either.kt:488"
    }

    @Test
    fun `KSourceLocation UNKNOWN renders as just the placeholder file name`() {
        KSourceLocation.UNKNOWN.toString() shouldBe "<unknown>"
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
    fun `every UnsupportedConstruct entry has a non-blank reason of at most 200 characters`() {
        UnsupportedConstruct.entries.forAll { construct ->
            construct.reason.shouldNotBeBlank()
            construct.reason.length shouldBeLessThanOrEqual 200
        }
    }

    @Test
    fun `no two UnsupportedConstruct entries share a reason`() {
        val reasons = UnsupportedConstruct.entries.map { it.reason }
        reasons.distinct() shouldBe reasons
    }

    @Test
    fun `no reason carries a planning identifier or a phase number`() {
        val planningId = Regex("""\b[A-Z]{2,}(-[A-Z]+)*-\d+\b""")
        val phaseNumber = Regex("""\b(Phase|plan)\s+\d+""", RegexOption.IGNORE_CASE)
        UnsupportedConstruct.entries.forAll { construct ->
            planningId.containsMatchIn(construct.reason) shouldBe false
            phaseNumber.containsMatchIn(construct.reason) shouldBe false
        }
    }

    @Test
    fun `every label and reason appears on the unsupported constructs guide page`() {
        val page = Files.readString(Path.of("..", "docs", "guide", "unsupported-constructs.md"))
        UnsupportedConstruct.entries.forAll { construct ->
            page shouldContain construct.label
            page shouldContain construct.reason
        }
    }

    @Test
    fun `the retired OTHER, NON_IDENTIFIER_NAME and NESTED_CLASS categories are not registered`() {
        UnsupportedConstruct.entries.map { it.name } shouldNotContainAnyOf
            listOf("OTHER", "NON_IDENTIFIER_NAME", "NESTED_CLASS")
    }

    @Test
    fun `the lifted UNNAMED_PACKAGE category is not registered`() {
        UnsupportedConstruct.entries.map { it.name } shouldNotContainAnyOf listOf("UNNAMED_PACKAGE")
    }

    @Test
    fun `the lifted VALUE_CLASS_MEMBER_BRIDGE category is not registered`() {
        UnsupportedConstruct.entries.map { it.name } shouldNotContainAnyOf listOf("VALUE_CLASS_MEMBER_BRIDGE")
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
