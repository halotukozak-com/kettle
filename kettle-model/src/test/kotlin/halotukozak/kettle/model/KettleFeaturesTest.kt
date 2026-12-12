package halotukozak.kettle.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class KettleFeaturesTest {
    @Test
    fun `every feature is on by default and the default renders to nothing`() {
        KettleFeatures().curriedInline shouldEqual true
        KettleFeatures().render() shouldEqual ""
        KettleFeatures.parse("") shouldEqual KettleFeatures()
    }

    @Test
    fun `a switched-off feature survives a render and parse round trip`() {
        val off = KettleFeatures(curriedInline = false)
        off.render() shouldEqual "curriedInline=false"
        KettleFeatures.parse(off.render()) shouldEqual off
    }

    @Test
    fun `a feature switched on explicitly parses as the default`() {
        KettleFeatures.parse("curriedInline=true") shouldEqual KettleFeatures()
    }

    @Test
    fun `an unknown feature name fails and names the known ones`() {
        shouldThrow<IllegalArgumentException> { KettleFeatures.parse("curriedInlne=false") }
            .message
            .orEmpty() shouldContain "known features: curriedInline"
    }

    @Test
    fun `a value that is not a boolean fails`() {
        shouldThrow<IllegalArgumentException> { KettleFeatures.parse("curriedInline=off") }
            .message
            .orEmpty() shouldContain "must be true or false"
    }

    @Test
    fun `an entry without a value fails`() {
        shouldThrow<IllegalArgumentException> { KettleFeatures.parse("curriedInline") }
            .message
            .orEmpty() shouldContain "name=value"
    }
}
