package halotukozak.kettle.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class KettleFeaturesTest {
    @Test
    fun `every feature is off by default and the default renders to nothing`() {
        KettleFeatures().curriedInline shouldEqual false
        KettleFeatures().render() shouldEqual ""
        KettleFeatures.parse("") shouldEqual KettleFeatures()
    }

    @Test
    fun `a switched-on feature survives a render and parse round trip`() {
        val on = KettleFeatures(curriedInline = true)
        on.render() shouldEqual "curriedInline=true"
        KettleFeatures.parse(on.render()) shouldEqual on
    }

    @Test
    fun `a feature switched off explicitly parses as the default`() {
        KettleFeatures.parse("curriedInline=false") shouldEqual KettleFeatures()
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

    @Test
    fun `suspendLambdaOverloads is off by default and round trips`() {
        KettleFeatures().suspendLambdaOverloads shouldEqual false
        val on = KettleFeatures(suspendLambdaOverloads = true)
        on.render() shouldEqual "suspendLambdaOverloads=true"
        KettleFeatures.parse(on.render()) shouldEqual on
    }

    @Test
    fun `valueClassAnyVal is off by default and round trips`() {
        KettleFeatures().valueClassAnyVal shouldEqual false
        val on = KettleFeatures(valueClassAnyVal = true)
        on.render() shouldEqual "valueClassAnyVal=true"
        KettleFeatures.parse(on.render()) shouldEqual on
        KettleFeatureOverrides.parse("valueClassAnyVal=true") shouldEqual
            KettleFeatureOverrides(valueClassAnyVal = true)
    }
}
