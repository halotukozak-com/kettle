package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.tree.AnnotationNode
import kotlin.metadata.jvm.KotlinClassMetadata

class MetadataReaderTest {
    @Test
    fun `annotation value reads a stored value, and is null when absent or of another type`() {
        val annotation = AnnotationNode("Lx/A;").apply { values = listOf("k", 2, "xs", "text") }
        annotation.value<Int>("k") shouldBe 2
        annotation.value<String>("xs") shouldBe "text"
        annotation.value<String>("k").shouldBeNull()
        annotation.value<Int>("missing").shouldBeNull()
    }

    @Test
    fun `reads an ordinary class through the single call site`() {
        val file = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        file.internalName shouldEqual JvmInternalName("kettle/core/Point")
        file.metadata.shouldBeInstanceOf<KotlinClassMetadata.Class>()
    }

    @Test
    fun `reads a multifile facade and its parts with the right KotlinClassMetadata subtype`() {
        val facade = MetadataReader.read(coreEntry("kettle/core/Utils.class"))
        facade.metadata.shouldBeInstanceOf<KotlinClassMetadata.MultiFileClassFacade>()

        val partNames = coreEntryNames().filter { it.startsWith("kettle/core/Utils__") }
        partNames.shouldNotBeEmpty()
        for (name in partNames) {
            val part = MetadataReader.read(coreEntry(name))
            withClue("expected $name to read as a MultiFileClassPart") {
                part.metadata.shouldBeInstanceOf<KotlinClassMetadata.MultiFileClassPart>()
            }
        }
    }

    @Test
    fun `a metadata-stripped class reads as a detectable null, never a crash`() {
        val stripped = stripMetadata(coreEntry("kettle/core/Point.class"))
        val file = MetadataReader.read(stripped)
        file.metadata.shouldBeNull()
    }

    @Test
    fun `MetadataDiagnostics accumulates skips with subject, reason and location, in declaration order`() {
        val diagnostics = MetadataDiagnostics()
        context(KSourceLocation.UNKNOWN) { diagnostics.skip(NES("kettle/core/A"), "first reason") }
        context(KSourceLocation(NES("Shapes.kt"), 3)) { diagnostics.skip(NES("kettle/core/B"), "second reason") }

        val all = diagnostics.all
        all shouldHaveSize 2
        all[0].subject shouldBe NES("kettle/core/A")
        all[0].reason shouldBe "first reason"
        all[0].location shouldBe KSourceLocation.UNKNOWN
        all[1].subject shouldBe NES("kettle/core/B")
        all[1].reason shouldBe "second reason"
        all[1].location shouldBe KSourceLocation(NES("Shapes.kt"), 3)
    }
}
