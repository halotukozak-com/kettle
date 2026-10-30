package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

class MetadataReaderTest {
    @Test
    fun `reads an ordinary class through the single call site`() {
        val file = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        assertEquals("kettle/core/Point", file.internalName)
        assertTrue(file.metadata is KotlinClassMetadata.Class, "expected a Class metadata, got ${file.metadata}")
    }

    @Test
    fun `reads a multifile facade and its parts with the right KotlinClassMetadata subtype`() {
        val facade = MetadataReader.read(coreEntry("kettle/core/Utils.class"))
        assertTrue(
            facade.metadata is KotlinClassMetadata.MultiFileClassFacade,
            "expected a MultiFileClassFacade, got ${facade.metadata}",
        )

        val partNames = coreEntryNames().filter { it.startsWith("kettle/core/Utils__") }
        assertTrue(partNames.isNotEmpty(), "expected at least one Utils__* part class in the fixture jar")
        for (name in partNames) {
            val part = MetadataReader.read(coreEntry(name))
            assertTrue(
                part.metadata is KotlinClassMetadata.MultiFileClassPart,
                "expected $name to read as a MultiFileClassPart, got ${part.metadata}",
            )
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
        context(KSourceLocation(Name("Shapes.kt"), 3)) { diagnostics.skip("kettle/core/B", "second reason") }

        val all = diagnostics.all
        assertEquals(2, all.size)
        assertEquals("kettle/core/A", all[0].subject)
        assertEquals("first reason", all[0].reason)
        assertEquals(KSourceLocation.UNKNOWN, all[0].location)
        assertEquals("kettle/core/B", all[1].subject)
        assertEquals("second reason", all[1].reason)
        assertEquals(KSourceLocation(Name("Shapes.kt"), 3), all[1].location)
    }
}
