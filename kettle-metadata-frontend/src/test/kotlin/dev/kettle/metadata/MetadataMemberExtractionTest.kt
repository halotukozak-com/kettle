package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmProperty
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmValueParameter
import kotlin.metadata.KmVariance

/**
 * Proves `MetadataMemberExtractor` against the real core fixture jar — functions and properties map onto
 * `kettle-model` with IR-parity eligibility, correct `jvmOwnerInternalName`, and a legal, degraded (line-0)
 * `KSourceLocation`.
 */
class MetadataMemberExtractionTest {
    private val index = ClasspathIndex.of(listOf(coreFixtureJar, kotlinStdlibJar))
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapper(index, diagnostics)
    private val extractor = MetadataMemberExtractor(types, diagnostics)

    private fun intType(): KmType = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") }

    @Test
    fun `Point sum extracts with an empty parameter list, kotlin Int return, PUBLIC, not abstract`() {
        val point = index.kmClassOf("kettle/core/Point")!!
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, "kettle/core/Point")
        }!!

        assertEquals("sum", decl.name)
        assertEquals(KTypeRef(packageName = "kotlin", simpleName = "Int"), decl.returnType)
        assertTrue(decl.valueParameters.isEmpty())
        assertEquals("kettle/core/Point", decl.jvmOwnerInternalName)
        assertEquals(KVisibility.PUBLIC, decl.visibility)
        assertFalse(decl.isAbstract)
    }

    @Test
    fun `Greeter greet is abstract, EnglishGreeter greet is not`() {
        val greeter = index.kmClassOf("kettle/core/Greeter")!!
        val englishGreeter = index.kmClassOf("kettle/core/EnglishGreeter")!!
        val greeterGreet = greeter.functions.single { it.name == "greet" }
        val englishGreet = englishGreeter.functions.single { it.name == "greet" }

        val greeterDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(greeterGreet, "kettle/core/Greeter")
        }!!
        val englishDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(englishGreet, "kettle/core/EnglishGreeter")
        }!!

        assertTrue(greeterDecl.isAbstract)
        assertFalse(englishDecl.isAbstract)
    }

    @Test
    fun `Sink accept has one value parameter named value typed as the class-level type parameter T`() {
        val sink = index.kmClassOf("kettle/core/Sink")!!
        val classScope = TypeParameterScope.EMPTY.push(sink.typeParameters)
        val accept = sink.functions.single { it.name == "accept" }

        val decl = context(KSourceLocation.UNKNOWN, classScope) {
            extractor.extractFunction(accept, "kettle/core/Sink")
        }!!

        assertEquals(1, decl.valueParameters.size)
        assertEquals("value", decl.valueParameters.single().name)
        assertEquals(KTypeRef.typeParameter("T"), decl.valueParameters.single().type)
    }

    @Test
    fun `Point x extracts as an immutable kotlin Int property, Registry size confirms isVar false too`() {
        val point = index.kmClassOf("kettle/core/Point")!!
        val x = point.properties.single { it.name == "x" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(x, "kettle/core/Point")
        }!!

        assertEquals("x", decl.name)
        assertEquals(KTypeRef(packageName = "kotlin", simpleName = "Int"), decl.type)
        assertFalse(decl.isMutable)
        assertEquals("kettle/core/Point", decl.jvmOwnerInternalName)

        // Registry.size is also a `val` (KmProperty.isVar == false) — the mutable (`var`) case is not in
        // this fixture set; it is covered by the differential test's IR-oracle comparison instead.
        val registry = index.kmClassOf("kettle/core/Registry")!!
        val size = registry.properties.single { it.name == "size" }
        val sizeDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(size, "kettle/core/Registry")
        }!!
        assertFalse(sizeDecl.isMutable)
    }

    @Test
    fun `an extension property and a contextual property are both skipped with a recorded diagnostic`() {
        val localDiagnostics = MetadataDiagnostics()
        val localTypes = MetadataTypeMapper(index, localDiagnostics)
        val localExtractor = MetadataMemberExtractor(localTypes, localDiagnostics)

        val extensionProperty = KmProperty("ext").apply {
            returnType = intType()
            receiverParameterType = intType()
        }
        val contextualProperty = KmProperty("ctx").apply {
            returnType = intType()
            @OptIn(ExperimentalContextParameters::class)
            contextParameters.add(KmValueParameter("logger").apply { type = intType() })
        }

        context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            assertNull(localExtractor.extractProperty(extensionProperty, "owner"))
            assertNull(localExtractor.extractProperty(contextualProperty, "owner"))
        }
        assertEquals(2, localDiagnostics.all.size)
    }

    @Test
    fun `location is the caller-supplied SourceFile-backed value, line 0`() {
        val node = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        val fileName = AsmClassFacts.sourceFileOf(node)
        val location = KSourceLocation(fileName, 0)
        val point = index.kmClassOf("kettle/core/Point")!!
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(location, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, "kettle/core/Point")
        }!!

        assertEquals("Shapes.kt", decl.location.fileName)
        assertEquals(0, decl.location.line)
    }

    @Test
    fun `a vararg value parameter carries its element type`() {
        val stringType = KmType().apply { classifier = KmClassifier.Class("kotlin/String") }
        val param = KmValueParameter("parts").apply {
            type = KmType().apply {
                classifier = KmClassifier.Class("kotlin/Array")
                arguments += KmTypeProjection(KmVariance.OUT, stringType)
            }
            varargElementType = stringType
        }

        val mapped = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            types.run { param.toKotlin() }
        }

        assertEquals(KTypeRef(packageName = "kotlin", simpleName = "String"), mapped.varargElementType)
    }

    @Test
    fun `a non-vararg value parameter carries no element type`() {
        val param = KmValueParameter("name").apply { type = intType() }

        val mapped = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            types.run { param.toKotlin() }
        }

        assertNull(mapped.varargElementType)
    }
}
