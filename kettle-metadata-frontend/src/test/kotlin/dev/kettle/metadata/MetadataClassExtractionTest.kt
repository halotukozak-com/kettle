package dev.kettle.metadata

import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVariance
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmConstructor
import kotlin.metadata.KmType
import kotlin.metadata.KmValueParameter
import kotlin.metadata.declaresDefaultValue
import kotlin.metadata.isSecondary
import kotlin.metadata.kind

/**
 * Proves `MetadataClassExtractor` against the real core fixture jar -- a `KmClass` maps to a `KClassDecl`
 * with correct kind/supertype-partition/companion-nested-recursion/type-parameter-variance, and an
 * unresolved supertype degrades to a located diagnostic rather than a crash.
 */
class MetadataClassExtractionTest {
    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val members = MetadataMemberExtractor(types, diagnostics)
    private val extractor = MetadataClassExtractor(index, types, members, diagnostics)

    private fun classFileOf(internalName: String): Pair<KotlinClassFile, kotlin.metadata.KmClass> {
        val resolved = index.resolve(Name(internalName)) as ResolvedClassifier.KotlinAuthored
        return resolved.classFile to resolved.kmClass
    }

    @Test
    fun `Point maps primary-ctor params, properties, functions, and superClass kotlin Any`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Point")

        val decl = extractor.extractClass(classFile, kmClass)!!

        assertEquals(Name("kettle.core"), decl.packageName)
        assertEquals("Point", decl.simpleName.toString())
        assertEquals(KDeclKind.CLASS, decl.kind)
        assertEquals(
            listOf(
                KValueParam(Name("x"), KTypeRef(packageName = Name("kotlin"), simpleName = Name("Int"))),
                KValueParam(Name("y"), KTypeRef(packageName = Name("kotlin"), simpleName = Name("Int"))),
            ),
            decl.primaryConstructorParams,
        )
        assertEquals(setOf("x", "y"), decl.properties.map { it.name.toString() }.toSet())
        assertEquals(setOf("sum"), decl.functions.map { it.name.toString() }.toSet())
        assertEquals(KTypeRef(packageName = Name("kotlin"), simpleName = Name("Any")), decl.superClass)
        assertTrue(decl.superInterfaces.isEmpty())
    }

    @Test
    fun `Greeter is an INTERFACE with no superClass, is abstract, and declares greet`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Greeter")

        val decl = extractor.extractClass(classFile, kmClass)!!

        assertEquals(KDeclKind.INTERFACE, decl.kind)
        assertNull(decl.superClass)
        assertTrue(decl.isAbstract)
        assertEquals(setOf("greet"), decl.functions.map { it.name.toString() }.toSet())
    }

    @Test
    fun `EnglishGreeter partitions Greeter as a superInterface and drops the implicit Any`() {
        val [classFile, kmClass] = classFileOf("kettle/core/EnglishGreeter")

        val decl = extractor.extractClass(classFile, kmClass)!!

        assertEquals(
            listOf(KTypeRef(packageName = Name("kettle.core"), simpleName = Name("Greeter"), isInterface = true)),
            decl.superInterfaces,
        )
        assertNull(decl.superClass)
    }

    @Test
    fun `Widget nested contains exactly the Companion, reachable only through nested`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Widget")

        val decl = extractor.extractClass(classFile, kmClass)!!

        val companion = decl.nested.single()
        assertTrue(companion.isCompanion)
        // A DECLARATION's own simpleName is the BARE relative name ("Companion"), matching
        // IrModuleExtractor's own `irClass.name.asString()` convention -- confirmed by the differential
        // test, which caught the pre-fix dot-qualified "Widget.Companion" value as a genuine divergence
        // from the IR oracle.
        assertEquals("Companion", companion.simpleName.toString())
        assertEquals(KDeclKind.OBJECT, companion.kind)
        val create = companion.functions.single { it.name == Name("create") }
        assertEquals("kettle/core/Widget\$Companion", create.jvmOwnerInternalName)
    }

    @Test
    fun `Registry is an OBJECT with size and greet`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Registry")

        val decl = extractor.extractClass(classFile, kmClass)!!

        assertEquals(KDeclKind.OBJECT, decl.kind)
        assertEquals(setOf("size"), decl.properties.map { it.name.toString() }.toSet())
        assertEquals(setOf("greet"), decl.functions.map { it.name.toString() }.toSet())
    }

    @Test
    fun `Crate carries out-variance T, Sink carries in-variance T`() {
        val [crateFile, crateKm] = classFileOf("kettle/core/Crate")
        val [sinkFile, sinkKm] = classFileOf("kettle/core/Sink")

        val crateDecl = extractor.extractClass(crateFile, crateKm)!!
        val sinkDecl = extractor.extractClass(sinkFile, sinkKm)!!

        // Kotlin's own default upper bound for an unbounded type parameter is `Any?` -- the differential
        // test caught the pre-fix EMPTY `upperBounds` as a genuine divergence from the IR oracle
        // (`IrTypeParameter.superTypes` always carries this bound explicitly).
        val implicitAny = [KTypeRef(packageName = Name("kotlin"), simpleName = Name("Any"), isNullable = true)]
        assertEquals(
            listOf(KTypeParam(Name("T"), variance = KVariance.OUT, upperBounds = implicitAny)),
            crateDecl.typeParameters,
        )
        assertEquals(
            listOf(KTypeParam(Name("T"), variance = KVariance.IN, upperBounds = implicitAny)),
            sinkDecl.typeParameters,
        )
    }

    @Test
    fun `an unresolved supertype does not crash -- a conservative superInterfaces plus one located diagnostic`(
        @TempDir tempDir: Path,
    ) {
        val target = tempDir.resolve("kettle/core/EnglishGreeter.class")
        Files.createDirectories(target.parent)
        Files.write(target, coreEntry("kettle/core/EnglishGreeter.class"))
        // Deliberately no Greeter.class copied alongside it.

        val isolatedIndex = ClasspathIndex.of([tempDir])
        val isolatedDiagnostics = MetadataDiagnostics()
        val isolatedTypes = MetadataTypeMapperImpl(isolatedIndex, isolatedDiagnostics)
        val isolatedMembers = MetadataMemberExtractor(isolatedTypes, isolatedDiagnostics)
        val isolatedExtractor =
            MetadataClassExtractor(isolatedIndex, isolatedTypes, isolatedMembers, isolatedDiagnostics)
        val resolved = isolatedIndex.resolve(Name("kettle/core/EnglishGreeter")) as ResolvedClassifier.KotlinAuthored

        val decl = isolatedExtractor.extractClass(resolved.classFile, resolved.kmClass)

        assertNotNull(decl)
        assertTrue(decl!!.superInterfaces.isEmpty())
        val greeterDiagnostics = isolatedDiagnostics.all.filter { it.subject == "kettle/core/Greeter" }
        assertEquals(1, greeterDiagnostics.size)
        assertEquals(Name("Shapes.kt"), greeterDiagnostics.single().location.fileName)
    }

    /** Models `class Widget(val x: Int) { constructor(s: String, flag: Boolean = false) : this(0); constructor() : this(0) }`. */
    private fun widgetWithSecondaryConstructors(): Pair<KotlinClassFile, KmClass> {
        val kmClass = KmClass().apply { name = "kettle/sample/Widget" }
        kmClass.kind = ClassKind.CLASS
        kmClass.supertypes += KmType().apply { classifier = KmClassifier.Class("kotlin/Any") }

        val primaryCtor = KmConstructor().apply {
            valueParameters += KmValueParameter("x").apply {
                type = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") }
            }
        }
        val secondaryCtor1 = KmConstructor().apply { isSecondary = true }
        secondaryCtor1.valueParameters += KmValueParameter("s").apply {
            type = KmType().apply { classifier = KmClassifier.Class("kotlin/String") }
        }
        secondaryCtor1.valueParameters += KmValueParameter("flag").apply {
            type = KmType().apply { classifier = KmClassifier.Class("kotlin/Boolean") }
            declaresDefaultValue = true
        }
        val secondaryCtor2 = KmConstructor().apply { isSecondary = true }

        kmClass.constructors += primaryCtor
        kmClass.constructors += secondaryCtor1
        kmClass.constructors += secondaryCtor2

        val node = ClassNode().apply {
            name = "kettle/sample/Widget"
            sourceFile = "Widget.kt"
            superName = "java/lang/Object"
            access = Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER
        }
        return KotlinClassFile("kettle/sample/Widget", node, null) to kmClass
    }

    @Test
    fun `secondary constructors extract their params and the class source location`() {
        val [classFile, kmClass] = widgetWithSecondaryConstructors()

        val decl = extractor.extractClass(classFile, kmClass)!!

        val location = KSourceLocation(Name("Widget.kt"), 0)
        val intRef = KTypeRef(packageName = Name("kotlin"), simpleName = Name("Int"))
        val stringRef = KTypeRef(packageName = Name("kotlin"), simpleName = Name("String"))
        val booleanRef = KTypeRef(packageName = Name("kotlin"), simpleName = Name("Boolean"))

        assertEquals(listOf(KValueParam(Name("x"), intRef)), decl.primaryConstructorParams)
        assertEquals(
            listOf(
                KSecondaryConstructor(
                    params = listOf(
                        KValueParam(Name("s"), stringRef),
                        KValueParam(Name("flag"), booleanRef, hasDefault = true),
                    ),
                    location = location,
                ),
                KSecondaryConstructor(params = listOf(), location = location),
            ),
            decl.secondaryConstructors,
        )
    }
}
