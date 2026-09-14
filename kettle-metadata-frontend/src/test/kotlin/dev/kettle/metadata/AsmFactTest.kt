package dev.kettle.metadata

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.Opcodes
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
    fun `isSyntheticOrBridge screens real synthetic-bridge bitmasks`() {
        // Measured: kotlinc does not emit a synthetic/bridge accept() for this fixture's Sink<in T> — no
        // erased-signature collision forces one (a real member, but a negative control). Per the plan's own
        // documented fallback, the predicate is additionally asserted directly against the bitmasks.
        val sink = MetadataReader.classNodeOf(coreEntry("kettle/core/Sink.class"))
        val accept = sink.methods.first { it.name == "accept" && it.desc == "(Ljava/lang/Object;)I" }
        assertFalse(AsmClassFacts.isSyntheticOrBridge(accept.access))

        assertTrue(AsmClassFacts.isSyntheticOrBridge(Opcodes.ACC_SYNTHETIC))
        assertTrue(AsmClassFacts.isSyntheticOrBridge(Opcodes.ACC_BRIDGE))
        assertFalse(AsmClassFacts.isSyntheticOrBridge(Opcodes.ACC_PUBLIC))
    }

    @Test
    fun `erasedDescriptor, jvmName, getterName and fieldDescriptor read off the metadata signature object`() {
        val point = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        val kmClass = (point.metadata as KotlinClassMetadata.Class).kmClass

        val sum = kmClass.functions.first { it.name == "sum" }
        assertEquals("sum", JvmSignatureFacts.jvmName(sum))
        assertEquals("()I", JvmSignatureFacts.erasedDescriptor(sum))

        val x = kmClass.properties.first { it.name == "x" }
        assertEquals("getX", JvmSignatureFacts.getterName(x))
        assertEquals("I", JvmSignatureFacts.fieldDescriptor(x))
    }

    @Test
    fun `permittedSubclassesOf is empty for a non-sealed class and never throws`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        assertTrue(AsmClassFacts.permittedSubclassesOf(point).isEmpty())
    }
}
