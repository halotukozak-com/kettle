package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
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

    private val signalCompanion = index
        .kmClassOf(
            JvmInternalName($$"kettle/companion/Signal$Companion"),
        ).shouldNotBeNull()
    private val envelopeCompanion = index
        .kmClassOf(
            JvmInternalName($$"kettle/companion/Envelope$Companion"),
        ).shouldNotBeNull()

    @Test
    fun `Signal Companion READY is JvmField-hoisted -- no getter, a real field named READY`() {
        val ready = signalCompanion.properties.single { it.name == "READY" }

        ready.getterName.shouldBeNull()
        ready.fieldName shouldEqual NES("READY")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(ready, JvmInternalName($$"kettle/companion/Signal$Companion")).properties.single()
        }
        decl.jvmGetterName.shouldBeNull()
        decl.jvmFieldName shouldEqual NES("READY")
    }

    @Test
    fun `Signal Companion DONE is JvmField-hoisted -- no getter, a real field named DONE`() {
        val done = signalCompanion.properties.single { it.name == "DONE" }

        done.getterName.shouldBeNull()
        done.fieldName shouldEqual NES("DONE")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(done, JvmInternalName($$"kettle/companion/Signal$Companion")).properties.single()
        }
        decl.jvmGetterName.shouldBeNull()
        decl.jvmFieldName shouldEqual NES("DONE")
    }

    @Test
    fun `NEGATIVE CONTROL -- Signal Companion PLAIN is an ordinary property, carrying BOTH a getter and a field`() {
        val plain = signalCompanion.properties.single { it.name == "PLAIN" }

        plain.getterName shouldEqual NES("getPLAIN")
        plain.fieldName shouldEqual NES("PLAIN")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(plain, JvmInternalName($$"kettle/companion/Signal$Companion")).properties.single()
        }
        decl.jvmGetterName shouldEqual NES("getPLAIN")
        decl.jvmFieldName shouldEqual NES("PLAIN")
    }

    @Test
    fun `Envelope Companion invoke keeps its Kotlin source name, but carries the real JvmName-renamed method name create`() {
        val invoke = envelopeCompanion.functions.single { it.name == "invoke" }

        invoke.jvmName shouldEqual NES("create")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor
                .extractFunction(
                    invoke,
                    JvmInternalName($$"kettle/companion/Envelope$Companion"),
                ).shouldNotBeNull()
        }
        decl.name shouldEqual NES("invoke")
        decl.jvmMethodName shouldEqual NES("create")
    }

    @Test
    fun `NEGATIVE CONTROL -- Envelope Companion plainFactory has no real-name divergence, jvmMethodName stays null`() {
        val plainFactory = envelopeCompanion.functions.single { it.name == "plainFactory" }

        plainFactory.jvmName shouldEqual NES("plainFactory")

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor
                .extractFunction(
                    plainFactory,
                    JvmInternalName($$"kettle/companion/Envelope$Companion"),
                ).shouldNotBeNull()
        }
        decl.name shouldEqual NES("plainFactory")
        decl.jvmMethodName.shouldBeNull()
    }
}
