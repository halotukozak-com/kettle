package dev.kettle.metadata

import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

class AsmFactTest {
    @Test
    fun `sourceFileOf reads the SourceFile attribute, including per multifile-facade part`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertEquals("Shapes.kt", AsmClassFacts.sourceFileOf(point))

        val partA = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsAKt.class"))
        assertEquals("UtilsA.kt", AsmClassFacts.sourceFileOf(partA))

        val partB = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsBKt.class"))
        assertEquals("UtilsB.kt", AsmClassFacts.sourceFileOf(partB))
    }

    @Test
    fun `nestingOf reports the companion's outer class, simple name and static-ness, top level is null`() {
        val companion = MetadataReader.classNodeOf(coreEntry("kettle/core/Widget\$Companion.class"))
        val nesting = AsmClassFacts.nestingOf(companion)
        assertTrue(nesting != null, "expected Widget\$Companion to report a Nesting")
        assertEquals("kettle/core/Widget", nesting!!.outerInternalName)
        assertEquals("Companion", nesting.innerSimpleName)
        assertTrue(nesting.isStatic)

        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertNull(AsmClassFacts.nestingOf(point))
    }


    @Test
    fun `erasedDescriptor, jvmName, getterName and fieldDescriptor read off the metadata signature object`() {
        val point = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        val kmClass = (point.metadata as KotlinClassMetadata.Class).kmClass

        val sum = kmClass.functions.first { it.name == "sum" }
        assertEquals(Name("sum"), sum.jvmName())
        assertEquals(Name("()I"), sum.erasedDescriptor())

        val x = kmClass.properties.first { it.name == "x" }
        assertEquals(Name("getX"), x.getterName())
        assertEquals(Name("I"), x.fieldDescriptor())
    }

    @Test
    fun `permittedSubclassesOf is empty for a non-sealed class and never throws`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertTrue(AsmClassFacts.permittedSubclassesOf(point).isEmpty())
    }
}
