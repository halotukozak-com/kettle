package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * [MetadataMemberExtractor.extractProperty]/[MetadataMemberExtractor.extractFunction] read the real compiled
 * JVM-ABI facts off the companion-surface fixture jar via the `KmFunction`/`KmProperty` extension facts in
 * `JvmSignatureFacts.kt`, not off Kotlin's source-level name alone.
 */
class JvmAbiFactThreadingTest {
    private val index = ClasspathIndex.of([companionFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val extractor = MetadataMemberExtractor(types, diagnostics)

    private val signalCompanion = index.kmClassOf(NES($$"kettle/companion/Signal$Companion"))!!
    private val envelopeCompanion = index.kmClassOf(NES($$"kettle/companion/Envelope$Companion"))!!

    @Test
    fun `Signal Companion READY is JvmField-hoisted -- no getter, a real field named READY`() {
        val ready = signalCompanion.properties.single { it.name == "READY" }

        withClue("library fact: no compiled getter for an @JvmField property") { ready.getterName.shouldBeNull() }
        withClue("library fact: the real backing-field name") { ready.fieldName shouldBe NES("READY") }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(ready, NES($$"kettle/companion/Signal$Companion"))!!
        }
        decl.jvmGetterName.shouldBeNull()
        decl.jvmFieldName shouldBe NES("READY")
    }

    @Test
    fun `Signal Companion DONE is JvmField-hoisted -- no getter, a real field named DONE`() {
        val done = signalCompanion.properties.single { it.name == "DONE" }

        done.getterName.shouldBeNull()
        done.fieldName shouldBe NES("DONE")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(done, NES($$"kettle/companion/Signal$Companion"))!!
        }
        decl.jvmGetterName.shouldBeNull()
        decl.jvmFieldName shouldBe NES("DONE")
    }

    @Test
    fun `NEGATIVE CONTROL -- Signal Companion PLAIN is an ordinary property, carrying BOTH a getter and a field`() {
        val plain = signalCompanion.properties.single { it.name == "PLAIN" }

        plain.getterName shouldBe NES("getPLAIN")
        plain.fieldName shouldBe NES("PLAIN")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(plain, NES($$"kettle/companion/Signal$Companion"))!!
        }
        decl.jvmGetterName shouldBe NES("getPLAIN")
        decl.jvmFieldName shouldBe NES("PLAIN")
    }

    @Test
    fun `Envelope Companion invoke keeps its Kotlin source name, but carries the real JvmName-renamed method name create`() {
        val invoke = envelopeCompanion.functions.single { it.name == "invoke" }

        withClue("library fact: the real @JvmName-compiled method name") { invoke.jvmName shouldBe NES("create") }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(invoke, NES($$"kettle/companion/Envelope$Companion"))!!
        }
        withClue("the Kotlin source name is unchanged") { decl.name shouldBe NES("invoke") }
        decl.jvmMethodName shouldBe NES("create")
    }

    @Test
    fun `NEGATIVE CONTROL -- Envelope Companion plainFactory has no real-name divergence, jvmMethodName stays null`() {
        val plainFactory = envelopeCompanion.functions.single { it.name == "plainFactory" }

        plainFactory.jvmName shouldBe NES("plainFactory")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(plainFactory, NES($$"kettle/companion/Envelope$Companion"))!!
        }
        decl.name shouldBe NES("plainFactory")
        decl.jvmMethodName.shouldBeNull()
    }
}
