package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.intermediate.UnsupportedFeature
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class UnsupportedFeatureMatchersTest {
    private val location = KSourceLocation(NES("Sample.kt"), 7)

    private fun refusal(
        construct: UnsupportedConstruct,
        name: String,
        at: KSourceLocation = KSourceLocation.UNKNOWN,
    ) = UnsupportedFeature(construct, NES("function"), NES(name), NES("not representable"), at)

    private val nested = refusal(UnsupportedConstruct.NESTED_CLASS, "Outer.Inner")
    private val collision = refusal(UnsupportedConstruct.MEMBER_NAME_COLLISION, "Host.apply", location)
    private val secondCollision = refusal(UnsupportedConstruct.MEMBER_NAME_COLLISION, "Host.copy")
    private val all = listOf(nested, collision, secondCollision)

    @Test
    fun `shouldHaveSingleRefusal returns the one matching feature`() {
        (all shouldHaveSingleRefusal UnsupportedConstruct.NESTED_CLASS) shouldBe nested
    }

    @Test
    fun `shouldHaveSingleRefusal fails with the count and every rendered refusal when two match`() {
        val error = shouldThrow<AssertionError> {
            all shouldHaveSingleRefusal UnsupportedConstruct.MEMBER_NAME_COLLISION
        }

        error.message.orEmpty() shouldContain
            "expected exactly one refusal with construct MEMBER_NAME_COLLISION but found 2"
        error.message.orEmpty() shouldContain "refusals were: ["
        error.message.orEmpty() shouldContain collision.render()
        error.message.orEmpty() shouldContain nested.render()
    }

    @Test
    fun `shouldHaveSingleRefusal fails with found 0 and the full list when none match`() {
        val error = shouldThrow<AssertionError> {
            listOf(nested) shouldHaveSingleRefusal UnsupportedConstruct.REIFIED_TYPE_PARAMETER
        }

        error.message.orEmpty() shouldContain
            "expected exactly one refusal with construct REIFIED_TYPE_PARAMETER but found 0"
        error.message.orEmpty() shouldContain "refusals were: [${nested.render()}]"
    }

    @Test
    fun `shouldHaveRefusals passes when the count of that construct matches`() {
        all.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 2)
        all.shouldHaveRefusals(UnsupportedConstruct.REIFIED_TYPE_PARAMETER, 0)
    }

    @Test
    fun `shouldHaveRefusals fails with the expected and the found count`() {
        val error = shouldThrow<AssertionError> {
            all.shouldHaveRefusals(UnsupportedConstruct.MEMBER_NAME_COLLISION, 1)
        }

        error.message.orEmpty() shouldContain "expected 1 refusal(s) with construct MEMBER_NAME_COLLISION but found 2"
        error.message.orEmpty() shouldContain "refusals were: ["
        error.message.orEmpty() shouldContain secondCollision.render()
    }

    @Test
    fun `shouldHaveNoRefusals passes on an empty list`() {
        emptyList<UnsupportedFeature>().shouldHaveNoRefusals()
    }

    @Test
    fun `shouldHaveNoRefusals fails with the count and the rendered list`() {
        val error = shouldThrow<AssertionError> { listOf(nested, collision).shouldHaveNoRefusals() }

        error.message.orEmpty() shouldContain "expected no refusals but found 2:"
        error.message.orEmpty() shouldContain nested.render()
        error.message.orEmpty() shouldContain collision.render()
    }

    @Test
    fun `shouldHaveConstruct returns the receiver when the construct matches`() {
        (collision shouldHaveConstruct UnsupportedConstruct.MEMBER_NAME_COLLISION) shouldBe collision
    }

    @Test
    fun `shouldHaveConstruct fails with both constructs and the rendered feature`() {
        val error = shouldThrow<AssertionError> { collision shouldHaveConstruct UnsupportedConstruct.NESTED_CLASS }

        error.message.orEmpty() shouldContain "expected construct NESTED_CLASS but was MEMBER_NAME_COLLISION:"
        error.message.orEmpty() shouldContain collision.render()
    }

    @Test
    fun `shouldBeLocatedAt returns the receiver when the location matches`() {
        (collision shouldBeLocatedAt location) shouldBe collision
    }

    @Test
    fun `shouldBeLocatedAt fails with both locations and the rendered feature`() {
        val other = KSourceLocation(NES("Other.kt"), 9)

        val error = shouldThrow<AssertionError> { collision shouldBeLocatedAt other }

        error.message.orEmpty() shouldContain "expected location Other.kt:9 but was Sample.kt:7:"
        error.message.orEmpty() shouldContain collision.render()
    }
}
