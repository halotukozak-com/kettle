package dev.kettle.metadata

import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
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
        val point = index.kmClassOf(NES("kettle/core/Point"))!!
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, NES("kettle/core/Point"))!!
        }

        assertEquals(NES("sum"), decl.name)
        assertEquals(
            KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int")),
            decl.returnType,
        )
        decl.valueParameters.shouldBeEmpty()
        assertEquals(NES("kettle/core/Point"), decl.jvmOwnerInternalName)
        assertEquals(KVisibility.PUBLIC, decl.visibility)
        decl.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Greeter greet is abstract, EnglishGreeter greet is not`() {
        val greeter = index.kmClassOf(NES("kettle/core/Greeter"))!!
        val englishGreeter = index.kmClassOf(NES("kettle/core/EnglishGreeter"))!!
        val greeterGreet = greeter.functions.single { it.name == "greet" }
        val englishGreet = englishGreeter.functions.single { it.name == "greet" }

        val greeterDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(greeterGreet, NES("kettle/core/Greeter"))!!
        }
        val englishDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractFunction(englishGreet, NES("kettle/core/EnglishGreeter"))!!
        }

        greeterDecl.isAbstract.shouldBeTrue()
        englishDecl.isAbstract.shouldBeFalse()
    }

    @Test
    fun `Sink accept has one value parameter named value typed as the class-level type parameter T`() {
        val sink = index.kmClassOf(NES("kettle/core/Sink"))!!
        val classScope = TypeParameterScope.EMPTY.push(sink.typeParameters)
        val accept = sink.functions.single { it.name == "accept" }

        val decl = context(KSourceLocation.UNKNOWN, classScope) {
            extractor.extractFunction(accept, NES("kettle/core/Sink"))!!
        }

        assertEquals(1, decl.valueParameters.size)
        assertEquals(NES("value"), decl.valueParameters.single().name)
        assertEquals(KTypeRef.typeParameter(NES("T")), decl.valueParameters.single().type)
    }

    @Test
    fun `Point x extracts as an immutable kotlin Int property, Registry size confirms isVar false too`() {
        val point = index.kmClassOf(NES("kettle/core/Point"))!!
        val x = point.properties.single { it.name == "x" }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(x, NES("kettle/core/Point"))!!
        }

        assertEquals(NES("x"), decl.name)
        assertEquals(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int")), decl.type)
        decl.isMutable.shouldBeFalse()
        assertEquals(NES("kettle/core/Point"), decl.jvmOwnerInternalName)

        // Registry.size is also a `val` (KmProperty.isVar == false) — the mutable (`var`) case is not in
        // this fixture set; it is covered by the differential test's IR-oracle comparison instead.
        val registry = index.kmClassOf(NES("kettle/core/Registry"))!!
        val size = registry.properties.single { it.name == "size" }
        val sizeDecl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(size, NES("kettle/core/Registry"))!!
        }
        sizeDecl.isMutable.shouldBeFalse()
    }

    @Test
    fun `an extension property and a contextual property are both skipped with a recorded diagnostic`() {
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
            assertNull(localExtractor.extractProperty(extensionProperty, NES("owner")))
            assertNull(localExtractor.extractProperty(contextualProperty, NES("owner")))
        }
        assertEquals(2, localDiagnostics.all.size)
    }

    @Test
    fun `location is the caller-supplied SourceFile-backed value, line 0`() {
        val node = MetadataReader.classNodeOf(coreEntry("kettle/core/Point.class"))
        val fileName = node.sourceFile
        val location = KSourceLocation(NES(fileName), 0)
        val point = index.kmClassOf(NES("kettle/core/Point"))!!
        val sum = point.functions.single { it.name == "sum" }

        val decl = context(location, TypeParameterScope.EMPTY) {
            extractor.extractFunction(sum, NES("kettle/core/Point"))
        }!!

        assertEquals(NES("Shapes.kt"), decl.location.fileName)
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

        assertEquals(
            KTypeRef(packageName = NES("kotlin"), simpleName = NES("String")),
            mapped.varargElementType,
        )
    }

    @Test
    fun `a non-vararg value parameter carries no element type`() {
        val param = KmValueParameter("name").apply { type = intType() }

        val mapped = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            types.run { param.toKotlin() }
        }

        assertNull(mapped.varargElementType)
    }

    @Test
    fun `a real DELEGATION forwarder function is kept as a declared member, with no box flag on an unboxed descriptor`() {
        val h = ReachHarness()
        val cachingRepo = h.index.kmClassOf(NES("kettle/reach/CachingRepo"))!!
        val get = cachingRepo.functions.single { it.name == "get" }
        assertEquals(
            MemberKind.DELEGATION,
            get.kind,
            "fixture premise: kettle/reach/CachingRepo.get must be a real kotlinc DELEGATION forwarder",
        )

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(get, NES("kettle/reach/CachingRepo"))
        }

        assertEquals(NES("get"), decl?.name)
        withClue(
            "expected no diagnostic for a kept DELEGATION function; got: ${h.diagnostics.all}",
        ) {
            h.diagnostics.all.shouldBeEmpty()
        }
        withClue(
            "CachingRepo.get's real descriptor (Ljava/lang/String;)I returns unboxed I -- expected no box flag",
        ) {
            decl!!.returnType.overridesPrimitiveGenericSupertypeMember.shouldBeFalse()
        }
    }

    @Test
    fun `a real DELEGATION function with a boxed descriptor return is flagged on its own box`() {
        val h = ReachHarness()
        val intRepo = h.index.kmClassOf(NES("kettle/reach/IntRepo"))!!
        val of = intRepo.functions.single { it.name == "of" }
        assertEquals(MemberKind.DELEGATION, of.kind)
        assertEquals(
            "()Ljava/lang/Integer;",
            of.signature?.descriptor,
            "fixture premise: kettle/reach/IntRepo.of must compile with a boxed Integer return",
        )

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(of, NES("kettle/reach/IntRepo"))
        }

        withClue(
            "IntRepo.of's real descriptor ()Ljava/lang/Integer; is this member's own boxed Int -- expected the flag",
        ) {
            decl?.returnType?.overridesPrimitiveGenericSupertypeMember shouldBe true
        }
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
            h.extractor.extractProperty(uses, NES("kettle/deleg/LoudGreeter"))
        }

        assertEquals(NES("uses"), decl?.name)
        withClue(
            "a DELEGATION property forwarder overrides the interface member it forwards -- expected isOverride",
        ) {
            decl?.isOverride shouldBe true
        }
        decl?.isMutable shouldBe true
        assertEquals(NES("getUses"), decl?.jvmGetterName)
        withClue(
            "getUses()I returns unboxed I -- expected no box flag",
        ) {
            decl!!.type.overridesPrimitiveGenericSupertypeMember.shouldBeFalse()
        }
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
            h.extractor.extractProperty(v, NES("kettle/deleg/IntBox"))
        }

        assertEquals(NES("v"), decl?.name)
        decl?.isOverride shouldBe true
        withClue(
            "getV()Ljava/lang/Integer; boxes this property's own declared Int return -- expected the flag",
        ) {
            decl?.type?.overridesPrimitiveGenericSupertypeMember shouldBe true
        }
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
            h.extractor.extractFunction(f, NES("kettle/deleg/Whatever"))
        }

        assertEquals(NES("f"), decl?.name)
        withClue(
            "the declared return is kotlin/Int but the real descriptor boxes Long, not Int -- a box of a " + "different primitive is not this member's own box, expected no flag",
        ) {
            decl!!.returnType.overridesPrimitiveGenericSupertypeMember.shouldBeFalse()
        }
    }

    @Test
    fun `a DECLARATION property with a boxed getter descriptor is NOT flagged -- the box rule is DELEGATION-scoped`() {
        val h = ReachHarness()
        val w = KmProperty("w").apply {
            kind = MemberKind.DECLARATION
            modality = Modality.OPEN
            returnType = intType()
            getterSignature = JvmMethodSignature("getW", "()Ljava/lang/Integer;")
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractProperty(w, NES("kettle/deleg/Whatever"))
        }

        withClue(
            "a non-DELEGATION (DECLARATION) member must not pick up the DELEGATION-scoped box rule",
        ) {
            decl!!.type.overridesPrimitiveGenericSupertypeMember.shouldBeFalse()
        }
        decl!!.isOverride.shouldBeFalse()
    }

    @Test
    fun `a FAKE_OVERRIDE function is still skipped with a recorded diagnostic`() {
        val h = ReachHarness()
        val g = KmFunction("g").apply {
            kind = MemberKind.FAKE_OVERRIDE
            returnType = intType()
        }

        val decl = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            h.extractor.extractFunction(g, NES("kettle/deleg/Whatever"))
        }

        assertNull(decl)
        assertEquals(1, h.diagnostics.all.size)
        h.diagnostics.all.single().reason shouldContain "FAKE_OVERRIDE"
    }
}
