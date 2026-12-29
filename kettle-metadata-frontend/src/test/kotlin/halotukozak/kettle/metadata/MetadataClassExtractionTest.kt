package halotukozak.kettle.metadata

import halotukozak.kettle.metadata.support.shouldHaveSingleDiagnostic
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import java.nio.file.Files
import java.nio.file.Path
import kotlin.metadata.ClassKind
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmConstructor
import kotlin.metadata.KmType
import kotlin.metadata.KmValueParameter
import kotlin.metadata.Visibility
import kotlin.metadata.declaresDefaultValue
import kotlin.metadata.isSecondary
import kotlin.metadata.jvm.JvmMethodSignature
import kotlin.metadata.jvm.signature
import kotlin.metadata.kind
import kotlin.metadata.visibility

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
        val resolved = index.resolve(JvmInternalName(internalName)) as ResolvedClassifier.KotlinAuthored
        return resolved.classFile to resolved.kmClass
    }

    @Test
    fun `Point maps primary-ctor params, properties, functions, and superClass kotlin Any`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Point")

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        decl.packageName shouldEqual NES("kettle.core")
        decl.simpleName.toString() shouldEqual "Point"
        decl.kind shouldEqual KDeclKind.CLASS
        decl.primaryConstructorParams shouldEqual
            listOf(
                KValueParam(NES("x"), KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))),
                KValueParam(NES("y"), KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))),
            )
        decl.properties.map { it.name.toString() }.toSet() shouldEqual setOf("x", "y")
        decl.functions.map { it.name.toString() }.toSet() shouldEqual setOf("sum")
        decl.superClass shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any"))
        decl.superInterfaces.shouldBeEmpty()
    }

    @Test
    fun `Greeter is an INTERFACE with no superClass, is abstract, and declares greet`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Greeter")

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        decl.kind shouldEqual KDeclKind.INTERFACE
        decl.superClass.shouldBeNull()
        decl.isAbstract.shouldBeTrue()
        decl.functions.map { it.name.toString() }.toSet() shouldEqual setOf("greet")
    }

    @Test
    fun `EnglishGreeter partitions Greeter as a superInterface and drops the implicit Any`() {
        val [classFile, kmClass] = classFileOf("kettle/core/EnglishGreeter")

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        decl.superInterfaces shouldEqual
            listOf(KTypeRef(packageName = NES("kettle.core"), simpleName = NES("Greeter"), isInterface = true))
        decl.superClass.shouldBeNull()
    }

    @Test
    fun `Widget nested contains exactly the Companion, reachable only through nested`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Widget")

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        val companion = decl.nested.single()
        companion.isCompanion.shouldBeTrue()
        // A DECLARATION's own simpleName is the BARE relative name ("Companion"), matching
        // IrModuleExtractor's own `irClass.name.asString()` convention -- confirmed by the differential
        // test, which caught the pre-fix dot-qualified "Widget.Companion" value as a genuine divergence
        // from the IR oracle.
        companion.simpleName.toString() shouldEqual "Companion"
        companion.kind shouldEqual KDeclKind.OBJECT
        val create = companion.functions.single { it.name == NES("create") }
        create.jvmOwnerInternalName shouldEqual JvmInternalName($$"kettle/core/Widget$Companion")
    }

    @Test
    fun `Registry is an OBJECT with size and greet`() {
        val [classFile, kmClass] = classFileOf("kettle/core/Registry")

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        decl.kind shouldEqual KDeclKind.OBJECT
        decl.properties.map { it.name.toString() }.toSet() shouldEqual setOf("size")
        decl.functions.map { it.name.toString() }.toSet() shouldEqual setOf("greet")
    }

    @Test
    fun `Crate carries out-variance T, Sink carries in-variance T`() {
        val [crateFile, crateKm] = classFileOf("kettle/core/Crate")
        val [sinkFile, sinkKm] = classFileOf("kettle/core/Sink")

        val crateDecl = extractor.extractClass(crateFile, crateKm).shouldNotBeNull()
        val sinkDecl = extractor.extractClass(sinkFile, sinkKm).shouldNotBeNull()

        // Kotlin's own default upper bound for an unbounded type parameter is `Any?` -- the differential
        // test caught the pre-fix EMPTY `upperBounds` as a genuine divergence from the IR oracle
        // (`IrTypeParameter.superTypes` always carries this bound explicitly).
        val implicitAny = [KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any"), isNullable = true)]
        crateDecl.typeParameters shouldEqual
            listOf(KTypeParam(NES("T"), variance = KVariance.OUT, upperBounds = implicitAny))
        sinkDecl.typeParameters shouldEqual
            listOf(KTypeParam(NES("T"), variance = KVariance.IN, upperBounds = implicitAny))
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
        val resolved =
            isolatedIndex.resolve(JvmInternalName("kettle/core/EnglishGreeter")) as ResolvedClassifier.KotlinAuthored

        val decl = isolatedExtractor.extractClass(resolved.classFile, resolved.kmClass)

        decl.shouldNotBeNull().superInterfaces.shouldBeEmpty()
        val greeterDiagnostics = isolatedDiagnostics.all.filter { it.subject == NES("kettle/core/Greeter") }
        greeterDiagnostics.shouldHaveSingleDiagnostic().location.fileName shouldEqual NES("Shapes.kt")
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
        val secondaryCtor1 = KmConstructor().apply {
            isSecondary = true
            visibility = Visibility.PUBLIC
        }
        secondaryCtor1.valueParameters += KmValueParameter("s").apply {
            type = KmType().apply { classifier = KmClassifier.Class("kotlin/String") }
        }
        secondaryCtor1.valueParameters += KmValueParameter("flag").apply {
            type = KmType().apply { classifier = KmClassifier.Class("kotlin/Boolean") }
            declaresDefaultValue = true
        }
        val secondaryCtor2 = KmConstructor().apply {
            isSecondary = true
            visibility = Visibility.PUBLIC
        }

        kmClass.constructors += primaryCtor
        kmClass.constructors += secondaryCtor1
        kmClass.constructors += secondaryCtor2

        val node = ClassNode().apply {
            name = "kettle/sample/Widget"
            sourceFile = "Widget.kt"
            superName = "java/lang/Object"
            access = Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER
        }
        return KotlinClassFile(JvmInternalName("kettle/sample/Widget"), node, null) to kmClass
    }

    @Test
    fun `secondary constructors extract their params and the class source location`() {
        val [classFile, kmClass] = widgetWithSecondaryConstructors()

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        val location = KSourceLocation(NES("Widget.kt"), 0)
        val intRef = KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))
        val stringRef = KTypeRef(packageName = NES("kotlin"), simpleName = NES("String"))
        val booleanRef = KTypeRef(packageName = NES("kotlin"), simpleName = NES("Boolean"))

        decl.primaryConstructorParams shouldEqual listOf(KValueParam(NES("x"), intRef))
        decl.secondaryConstructors shouldEqual
            listOf(
                KSecondaryConstructor(
                    params = listOf(
                        KValueParam(NES("s"), stringRef),
                        KValueParam(NES("flag"), booleanRef, hasDefault = true),
                    ),
                    location = location,
                ),
                KSecondaryConstructor(params = emptyList(), location = location),
            )
    }

    @Test
    fun `a secondary constructor hidden with Deprecated HIDDEN is not extracted`() {
        val [classFile, kmClass] = widgetWithSecondaryConstructors()
        val hiddenCtor = kmClass.constructors.last()
        hiddenCtor.signature = JvmMethodSignature("<init>", "()V")
        classFile.node.methods.add(
            MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null).apply {
                visibleAnnotations = [
                    AnnotationNode("Lkotlin/Deprecated;").apply {
                        values = listOf("level", arrayOf("Lkotlin/DeprecationLevel;", "HIDDEN"))
                    },
                ]
            },
        )

        val decl = extractor.extractClass(classFile, kmClass).shouldNotBeNull()

        decl.secondaryConstructors.map { it.params.size } shouldEqual listOf(2)
    }
}
