package dev.kettle.metadata

import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

class AsmFactTest {
    @Test
    fun `sourceFileOf reads the SourceFile attribute, including per multifile-facade part`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertEquals("Shapes.kt", point.sourceFile)

        val partA = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsAKt.class"))
        assertEquals("UtilsA.kt", partA.sourceFile)

        val partB = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsBKt.class"))
        assertEquals("UtilsB.kt", partB.sourceFile)
    }

    @Test
    fun `nestingOf reports the companion's outer class, simple name and static-ness, top level is null`() {
        val companion = MetadataReader.classNodeOf(coreEntry($$"kettle/core/Widget$Companion.class"))
        val nesting = AsmClassFacts.nestingOf(companion)
        nesting.shouldNotBeNull()
        assertEquals("kettle/core/Widget", nesting.outerInternalName)
        assertEquals("Companion", nesting.innerSimpleName)
        nesting.isStatic.shouldBeTrue()

        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertNull(AsmClassFacts.nestingOf(point))
    }

    @Test
    fun `erasedDescriptor, jvmName, getterName and fieldDescriptor read off the metadata signature object`() {
        val point = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        val kmClass = (point.metadata as KotlinClassMetadata.Class).kmClass

        val sum = kmClass.functions.first { it.name == "sum" }
        assertEquals(NES("sum"), sum.jvmName)
        assertEquals(NES("()I"), sum.erasedDescriptor)

        val x = kmClass.properties.first { it.name == "x" }
        assertEquals(NES("getX"), x.getterName)
        assertEquals(NES("I"), x.fieldDescriptor)
    }

    @Test
    fun `permittedSubclassesOf is empty for a non-sealed class and never throws`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        AsmClassFacts.permittedSubclassesOf(point).shouldBeEmpty()
    }
}
