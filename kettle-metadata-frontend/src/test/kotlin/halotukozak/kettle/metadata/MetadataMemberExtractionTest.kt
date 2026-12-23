package halotukozak.kettle.metadata

import halotukozak.kettle.metadata.support.shouldHaveReasonContaining
import halotukozak.kettle.metadata.support.shouldHaveSingleDiagnostic
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.testing.shouldNotOverridePrimitiveGenericSupertypeMember
import halotukozak.kettle.model.testing.shouldOverridePrimitiveGenericSupertypeMember
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmFunction
import kotlin.metadata.KmProperty
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmValueParameter
import kotlin.metadata.KmVariance
import kotlin.metadata.MemberKind
import kotlin.metadata.Modality
import kotlin.metadata.isVar
import kotlin.metadata.jvm.JvmMethodSignature
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.setterSignature
import kotlin.metadata.jvm.signature
import kotlin.metadata.kind
import kotlin.metadata.modality

/**
 * Proves `MetadataMemberExtractor` against the real core fixture jar — functions and properties map onto
 * `kettle-model` with IR-parity eligibility, correct `jvmOwnerInternalName`, and a legal, degraded (line-0)
 * `KSourceLocation`. kotlinc's interface-delegation forwarders are real members in
 * `KmClass.functions`/`.properties`, tagged `MemberKind.DELEGATION`.
 */
class MetadataMemberExtractionTest {
    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val types = MetadataTypeMapperImpl(index, diagnostics)
    private val extractor = MetadataMemberExtractor(types, diagnostics)

    private fun intType(): KmType = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") }

    /** A fresh `ClasspathIndex`/`MetadataDiagnostics`/`MetadataTypeMapper`/`MetadataMemberExtractor` set,
     *  over the real `kettle.reach` package's DELEGATION fixtures, so one test's diagnostics never leak
     *  into another's assertion. */
    private class ReachHarness {
        val index: ClasspathIndex = ClasspathIndex.of([reachFixtureJar, kotlinStdlibJar])
        val diagnostics: MetadataDiagnostics = MetadataDiagnostics()
        val extractor: MetadataMemberExtractor =
            MetadataMemberExtractor(MetadataTypeMapperImpl(index, diagnostics), diagnostics)
    }

    @Test
    fun `Point sum extracts with an empty parameter list, kotlin Int return, PUBLIC, not abstract`() {
        val point = index.kmClassOf(JvmInternalName("kettle/core/Point")).shouldNotBeNull()
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, JvmInternalName("kettle/core/Point")).shouldNotBeNull()
        }

        decl.name shouldEqual NES("sum")
        decl.returnType shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))
        decl.valueParameters.shouldBeEmpty()
        decl.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/core/Point")
        decl.visibility shouldEqual KVisibility.PUBLIC
        decl.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Greeter greet is abstract, EnglishGreeter greet is not`() {
        val greeter = index.kmClassOf(JvmInternalName("kettle/core/Greeter")).shouldNotBeNull()
        val englishGreeter = index.kmClassOf(JvmInternalName("kettle/core/EnglishGreeter")).shouldNotBeNull()
        val greeterGreet = greeter.functions.single { it.name == "greet" }
        val englishGreet = englishGreeter.functions.single { it.name == "greet" }

        val greeterDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(greeterGreet, JvmInternalName("kettle/core/Greeter")).shouldNotBeNull()
        }
        val englishDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(englishGreet, JvmInternalName("kettle/core/EnglishGreeter")).shouldNotBeNull()
        }

        greeterDecl.isAbstract.shouldBeTrue()
        englishDecl.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Sink accept has one value parameter named value typed as the class-level type parameter T`() {
        val sink = index.kmClassOf(JvmInternalName("kettle/core/Sink")).shouldNotBeNull()
        val classScope = TypeParameterScope.EMPTY.push(sink.typeParameters)
        val accept = sink.functions.single { it.name == "accept" }

        val decl = context(KSourceLocation.UNKNOWN, classScope) {
            extractor.extractFunction(accept, JvmInternalName("kettle/core/Sink")).shouldNotBeNull()
        }

        decl.valueParameters shouldHaveSize 1
        decl.valueParameters.single().name shouldEqual NES("value")
        decl.valueParameters.single().type shouldEqual KTypeRef.typeParameter(NES("T"))
    }

    @Test
    fun `Point x extracts as an immutable kotlin Int property, Registry size confirms isVar false too`() {
        val point = index.kmClassOf(JvmInternalName("kettle/core/Point")).shouldNotBeNull()
        val x = point.properties.single { it.name == "x" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(x, JvmInternalName("kettle/core/Point")).properties.single()
        }

        decl.name shouldEqual NES("x")
        decl.type shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))
        decl.isMutable.shouldBeFalse()
        decl.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/core/Point")

        // Registry.size is also a `val` (KmProperty.isVar == false) — the mutable (`var`) case is not in
        // this fixture set; it is covered by the differential test's IR-oracle comparison instead.
        val registry = index.kmClassOf(JvmInternalName("kettle/core/Registry")).shouldNotBeNull()
        val size = registry.properties.single { it.name == "size" }
        val sizeDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(size, JvmInternalName("kettle/core/Registry")).properties.single()
        }
        sizeDecl.isMutable.shouldBeFalse()
    }

    @Test
    fun `an extension property without a getter signature and a contextual property are both skipped with a recorded diagnostic`() {
        val localDiagnostics = MetadataDiagnostics()
        val localTypes = MetadataTypeMapperImpl(index, localDiagnostics)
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
            localExtractor.extractProperty(extensionProperty, JvmInternalName("owner")).properties.shouldBeEmpty()
            localExtractor.extractProperty(contextualProperty, JvmInternalName("owner")).properties.shouldBeEmpty()
        }
        localDiagnostics.all shouldHaveSize 2
    }

    @Test
    fun `location is the caller-supplied SourceFile-backed value, line 0`() {
        val node = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        val fileName = node.sourceFile
        val location = KSourceLocation(NES(fileName), 0)
        val point = index.kmClassOf(JvmInternalName("kettle/core/Point")).shouldNotBeNull()
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(location, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, JvmInternalName("kettle/core/Point"))
        }.shouldNotBeNull()

        decl.location.fileName shouldEqual NES("Shapes.kt")
        decl.location.line shouldEqual 0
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

        mapped.varargElementType shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("String"))
    }

    @Test
    fun `a non-vararg value parameter carries no element type`() {
        val param = KmValueParameter("name").apply { type = intType() }

        val mapped = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            types.run { param.toKotlin() }
        }

        mapped.varargElementType.shouldBeNull()
    }

    @Test
    fun `a real DELEGATION forwarder function is kept as a declared member, with no box flag on an unboxed descriptor`() {
        val h = ReachHarness()
        val cachingRepo = h.index.kmClassOf(JvmInternalName("kettle/reach/CachingRepo")).shouldNotBeNull()
        val get = cachingRepo.functions.single { it.name == "get" }
        withClue("fixture premise: kettle/reach/CachingRepo.get must be a real kotlinc DELEGATION forwarder") {
            get.kind shouldEqual MemberKind.DELEGATION
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(get, JvmInternalName("kettle/reach/CachingRepo"))
        }

        decl?.name shouldEqual NES("get")
        h.diagnostics.all.shouldBeEmpty()
        decl.shouldNotBeNull().returnType.shouldNotOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a real DELEGATION function with a boxed descriptor return is flagged on its own box`() {
        val h = ReachHarness()
        val intRepo = h.index.kmClassOf(JvmInternalName("kettle/reach/IntRepo")).shouldNotBeNull()
        val of = intRepo.functions.single { it.name == "of" }
        of.kind shouldEqual MemberKind.DELEGATION
        withClue("fixture premise: kettle/reach/IntRepo.of must compile with a boxed Integer return") {
            of.signature?.descriptor shouldEqual "()Ljava/lang/Integer;"
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(of, JvmInternalName("kettle/reach/IntRepo"))
        }

        decl?.returnType.shouldOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a hand-built DELEGATION var property is kept with isOverride set, and an unboxed getter is not flagged`() {
        val h = ReachHarness()
        val uses = KmProperty("uses").apply {
            kind = MemberKind.DELEGATION
            isVar = true
            modality = Modality.OPEN
            returnType = intType()
            getterSignature = JvmMethodSignature("getUses", "()I")
            setterSignature = JvmMethodSignature("setUses", "(I)V")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor
                .extractProperty(uses, JvmInternalName("kettle/deleg/LoudGreeter"))
                .properties
                .singleOrNull()
        }

        decl?.name shouldEqual NES("uses")
        decl?.isOverride shouldEqual true
        decl?.isMutable shouldEqual true
        decl?.jvmGetterName shouldEqual NES("getUses")
        decl.shouldNotBeNull().type.shouldNotOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a hand-built DELEGATION property with a boxed getter descriptor is flagged on its own box`() {
        val h = ReachHarness()
        val v = KmProperty("v").apply {
            kind = MemberKind.DELEGATION
            modality = Modality.OPEN
            returnType = intType()
            getterSignature = JvmMethodSignature("getV", "()Ljava/lang/Integer;")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor
                .extractProperty(v, JvmInternalName("kettle/deleg/IntBox"))
                .properties
                .singleOrNull()
        }

        decl?.name shouldEqual NES("v")
        decl?.isOverride shouldEqual true
        decl?.type.shouldOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a DELEGATION function whose descriptor boxes a DIFFERENT primitive is not flagged -- own-box precision`() {
        val h = ReachHarness()
        val f = KmFunction("f").apply {
            kind = MemberKind.DELEGATION
            returnType = intType()
            signature = JvmMethodSignature("f", "()Ljava/lang/Long;")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(f, JvmInternalName("kettle/deleg/Whatever"))
        }

        decl?.name shouldEqual NES("f")
        decl.shouldNotBeNull().returnType.shouldNotOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a DECLARATION var with a boxed getter descriptor is NOT flagged -- its setter stays unboxed`() {
        val h = ReachHarness()
        val w = KmProperty("w").apply {
            kind = MemberKind.DECLARATION
            modality = Modality.OPEN
            isVar = true
            returnType = intType()
            getterSignature = JvmMethodSignature("getW", "()Ljava/lang/Integer;")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor
                .extractProperty(w, JvmInternalName("kettle/deleg/Whatever"))
                .properties
                .singleOrNull()
        }

        decl.shouldNotBeNull().type.shouldNotOverridePrimitiveGenericSupertypeMember()
        decl.isOverride.shouldBeFalse()
    }

    @Test
    fun `a DECLARATION val with a boxed getter descriptor is flagged on its own box`() {
        val h = ReachHarness()
        val w = KmProperty("w").apply {
            kind = MemberKind.DECLARATION
            modality = Modality.OPEN
            returnType = intType()
            getterSignature = JvmMethodSignature("getW", "()Ljava/lang/Integer;")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor
                .extractProperty(w, JvmInternalName("kettle/deleg/Whatever"))
                .properties
                .singleOrNull()
        }

        decl?.type.shouldOverridePrimitiveGenericSupertypeMember()
    }

    @Test
    fun `a FAKE_OVERRIDE function is still skipped with a recorded diagnostic`() {
        val h = ReachHarness()
        val g = KmFunction("g").apply {
            kind = MemberKind.FAKE_OVERRIDE
            returnType = intType()
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(g, JvmInternalName("kettle/deleg/Whatever"))
        }

        decl.shouldBeNull()
        h.diagnostics.all.shouldHaveSingleDiagnostic() shouldHaveReasonContaining "FAKE_OVERRIDE"
    }
}
