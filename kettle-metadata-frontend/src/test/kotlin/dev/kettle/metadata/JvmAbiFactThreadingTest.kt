package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Phase 38 (COMPANION-01/COMPANION-02) RED-first proof: [MetadataMemberExtractor.extractProperty]/
 * [MetadataMemberExtractor.extractFunction] read the real compiled JVM-ABI facts off the companion-surface
 * fixture jar (plan 38-01) via the `KmFunction`/`KmProperty` extension facts in `JvmSignatureFacts.kt`, not
 * off Kotlin's source-level name alone.
 */
class JvmAbiFactThreadingTest {
    private val index = ClasspathIndex.of(listOf(companionFixtureJar, kotlinStdlibJar))
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapper(index, diagnostics)
    private val extractor = MetadataMemberExtractor(types, diagnostics)

    private val signalCompanion = index.kmClassOf("kettle/companion/Signal\$Companion")!!
    private val envelopeCompanion = index.kmClassOf("kettle/companion/Envelope\$Companion")!!

    @Test
    fun `Signal Companion READY is JvmField-hoisted -- no getter, a real field named READY`() {
        val ready = signalCompanion.properties.single { it.name == "READY" }

        assertNull(ready.getterName(), "library fact: no compiled getter for an @JvmField property")
        assertEquals("READY", ready.fieldName(), "library fact: the real backing-field name")

        val decl =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                extractor.extractProperty(
                    ready,
                    "kettle/companion/Signal\$Companion",
                )!!
            }
        assertNull(decl.jvmGetterName)
        assertEquals("READY", decl.jvmFieldName)
    }

    @Test
    fun `Signal Companion DONE is JvmField-hoisted -- no getter, a real field named DONE`() {
        val done = signalCompanion.properties.single { it.name == "DONE" }

        assertNull(done.getterName())
        assertEquals("DONE", done.fieldName())

        val decl =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                extractor.extractProperty(
                    done,
                    "kettle/companion/Signal\$Companion",
                )!!
            }
        assertNull(decl.jvmGetterName)
        assertEquals("DONE", decl.jvmFieldName)
    }

    @Test
    fun `NEGATIVE CONTROL -- Signal Companion PLAIN is an ordinary property, carrying BOTH a getter and a field`() {
        val plain = signalCompanion.properties.single { it.name == "PLAIN" }

        assertEquals("getPLAIN", plain.getterName())
        assertEquals("PLAIN", plain.fieldName())

        val decl =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                extractor.extractProperty(
                    plain,
                    "kettle/companion/Signal\$Companion",
                )!!
            }
        assertEquals("getPLAIN", decl.jvmGetterName)
        assertEquals("PLAIN", decl.jvmFieldName)
    }

    @Test
    fun `Envelope Companion invoke keeps its Kotlin source name, but carries the real JvmName-renamed method name create`() {
        val invoke = envelopeCompanion.functions.single { it.name == "invoke" }

        assertEquals(
            "create",
            invoke.jvmName(),
            "library fact: the real @JvmName-compiled method name",
        )

        val decl =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                extractor.extractFunction(
                    invoke,
                    "kettle/companion/Envelope\$Companion",
                )!!
            }
        assertEquals("invoke", decl.name, "the Kotlin source name is unchanged")
        assertEquals("create", decl.jvmMethodName)
    }

    @Test
    fun `NEGATIVE CONTROL -- Envelope Companion plainFactory has no real-name divergence, jvmMethodName stays null`() {
        val plainFactory = envelopeCompanion.functions.single { it.name == "plainFactory" }

        assertEquals("plainFactory", plainFactory.jvmName())

        val decl =
            context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
                extractor.extractFunction(
                    plainFactory,
                    "kettle/companion/Envelope\$Companion",
                )!!
            }
        assertEquals("plainFactory", decl.name)
        assertNull(decl.jvmMethodName)
    }
}
