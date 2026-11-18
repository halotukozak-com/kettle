package halotukozak.kettle.metadata

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import kotlin.metadata.jvm.KotlinClassMetadata

class AsmFactTest {
    @Test
    fun `sourceFileOf reads the SourceFile attribute, including per multifile-facade part`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        point.sourceFile shouldEqual "Shapes.kt"

        val partA = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsAKt.class"))
        partA.sourceFile shouldEqual "UtilsA.kt"

        val partB = MetadataReader.classNodeOf(coreEntry("kettle/core/Utils__UtilsBKt.class"))
        partB.sourceFile shouldEqual "UtilsB.kt"
    }

    @Test
    fun `nestingOf reports the companion's outer class, simple name and static-ness, top level is null`() {
        val companion = MetadataReader.classNodeOf(coreEntry($$"kettle/core/Widget$Companion.class"))
        val nesting = AsmClassFacts.nestingOf(companion)
        nesting.shouldNotBeNull()
        nesting.outerInternalName shouldEqual JvmInternalName("kettle/core/Widget")
        nesting.innerSimpleName shouldEqual "Companion"
        nesting.isStatic.shouldBeTrue()

        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        AsmClassFacts.nestingOf(point).shouldBeNull()
    }

    @Test
    fun `erasedDescriptor, jvmName, getterName and fieldDescriptor read off the metadata signature object`() {
        val point = MetadataReader.read(coreEntry("kettle/core/Point.class"))
        val kmClass = (point.metadata as KotlinClassMetadata.Class).kmClass

        val sum = kmClass.functions.first { it.name == "sum" }
        sum.jvmName shouldEqual NES("sum")
        sum.erasedDescriptor shouldEqual Descriptor("()I")

        val x = kmClass.properties.first { it.name == "x" }
        x.getterName shouldEqual NES("getX")
        x.fieldDescriptor shouldEqual Descriptor("I")
    }

    @Test
    fun `permittedSubclassesOf is empty for a non-sealed class and never throws`() {
        val point = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        AsmClassFacts.permittedSubclassesOf(point).shouldBeEmpty()
    }
}
