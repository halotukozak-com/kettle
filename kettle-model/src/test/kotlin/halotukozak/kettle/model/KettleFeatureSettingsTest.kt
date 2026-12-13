package halotukozak.kettle.model

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class KettleFeatureSettingsTest {
    private val off = KettleFeatureOverrides(curriedInline = false)
    private val on = KettleFeatureOverrides(curriedInline = true)

    @Test
    fun `with nothing configured every library gets the defaults`() {
        KettleFeatureSettings().resolve("org.example:lib") shouldEqual KettleFeatures.DEFAULT
        KettleFeatureSettings().resolve() shouldEqual KettleFeatures.DEFAULT
    }

    @Test
    fun `a global setting applies to every library and to the project itself`() {
        val settings = KettleFeatureSettings(global = off)
        settings.resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = false)
        settings.resolve() shouldEqual KettleFeatures(curriedInline = false)
    }

    @Test
    fun `a library setting applies to that library only`() {
        val settings = KettleFeatureSettings(libraries = mapOf("org.example:lib" to off))
        settings.resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = false)
        settings.resolve("org.example:other") shouldEqual KettleFeatures.DEFAULT
        settings.resolve() shouldEqual KettleFeatures.DEFAULT
    }

    @Test
    fun `a library that is off beats a global that is on`() {
        val settings = KettleFeatureSettings(global = on, libraries = mapOf("org.example:lib" to off))
        settings.resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = false)
        settings.resolve("org.example:other") shouldEqual KettleFeatures(curriedInline = true)
    }

    @Test
    fun `a library that is on beats a global that is off`() {
        val settings = KettleFeatureSettings(global = off, libraries = mapOf("org.example:lib" to on))
        settings.resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = true)
        settings.resolve("org.example:other") shouldEqual KettleFeatures(curriedInline = false)
    }

    @Test
    fun `a library that sets nothing keeps the global value`() {
        val settings =
            KettleFeatureSettings(global = off, libraries = mapOf("org.example:lib" to KettleFeatureOverrides()))
        settings.resolve("org.example:lib") shouldEqual KettleFeatures(curriedInline = false)
    }

    @Test
    fun `settings survive the rendered form the transform carries`() {
        val settings = KettleFeatureSettings(global = on, libraries = mapOf("org.example:lib" to off))
        KettleFeatureSettings.parse(
            settings.global.render(),
            settings.libraries.mapValues { it.value.render() },
        ) shouldEqual settings
    }

    @Test
    fun `an explicit false is kept in the overrides even though it is the default`() {
        off.render() shouldEqual "curriedInline=false"
        KettleFeatureOverrides.parse("curriedInline=false") shouldEqual off
        KettleFeatureOverrides.parse("") shouldEqual KettleFeatureOverrides()
    }

    @Test
    fun `overrides refuse an unknown feature`() {
        shouldThrow<IllegalArgumentException> { KettleFeatureOverrides.parse("curriedInlne=true") }
    }
}
