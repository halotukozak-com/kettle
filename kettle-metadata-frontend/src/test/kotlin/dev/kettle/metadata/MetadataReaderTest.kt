package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

class MetadataReaderTest {
    @Test
    fun `reads an ordinary class through the single call site`() {
        val file = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        assertEquals("kettle/core/Point", file.internalName)
        file.metadata.shouldBeInstanceOf<KotlinClassMetadata.Class>()
    }

    @Test
    fun `reads a multifile facade and its parts with the right KotlinClassMetadata subtype`() {
        val facade = MetadataReader.read(coreEntry("kettle/core/Utils.class"))
        facade.metadata.shouldBeInstanceOf<KotlinClassMetadata.MultiFileClassFacade>()

        val partNames = coreEntryNames().filter { it.startsWith("kettle/core/Utils__") }
        withClue("expected at least one Utils__* part class in the fixture jar") { partNames.shouldNotBeEmpty() }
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
        assertNull(file.metadata)
    }

    @Test
    fun `MetadataDiagnostics accumulates skips with subject, reason and location, in declaration order`() {
        val diagnostics = MetadataDiagnostics()
        context(KSourceLocation.UNKNOWN) { diagnostics.skip("kettle/core/A", "first reason") }
        context(KSourceLocation(NES("Shapes.kt"), 3)) { diagnostics.skip("kettle/core/B", "second reason") }

        val all = diagnostics.all
        assertEquals(2, all.size)
        assertEquals("kettle/core/A", all[0].subject)
        assertEquals("first reason", all[0].reason)
        assertEquals(KSourceLocation.UNKNOWN, all[0].location)
        assertEquals("kettle/core/B", all[1].subject)
        assertEquals("second reason", all[1].reason)
        assertEquals(KSourceLocation(NES("Shapes.kt"), 3), all[1].location)
    }
}
