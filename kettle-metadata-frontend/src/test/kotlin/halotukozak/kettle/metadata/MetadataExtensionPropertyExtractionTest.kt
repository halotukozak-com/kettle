package halotukozak.kettle.metadata

import halotukozak.kettle.metadata.support.shouldHaveReasonContaining
import halotukozak.kettle.metadata.support.shouldHaveSingleDiagnostic
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.PropertyExtraction
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmProperty
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmValueParameter
import kotlin.metadata.KmVariance
import kotlin.metadata.MemberKind
import kotlin.metadata.Modality
import kotlin.metadata.Visibility
import kotlin.metadata.isNullable
import kotlin.metadata.isVar
import kotlin.metadata.jvm.JvmMethodSignature
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.setterSignature
import kotlin.metadata.kind
import kotlin.metadata.modality
import kotlin.metadata.visibility

/**
 * A Kotlin extension property is handed to the mapper as the accessor functions it compiles to: a getter
 * named after the property and, for a `var`, a setter named `<name>_=`. Each carries the receiver, the
 * property's own type parameters and the real compiled accessor name read from the metadata signatures.
 */
class MetadataExtensionPropertyExtractionTest {
    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val extractor = MetadataMemberExtractor(MetadataTypeMapperImpl(index, diagnostics), diagnostics)

    private fun classType(name: String, vararg arguments: KmType): KmType = KmType().apply {
        classifier = KmClassifier.Class(name)
        this.arguments += arguments.map { KmTypeProjection(KmVariance.INVARIANT, it) }
    }

    private fun typeParameterType(id: Int): KmType = KmType().apply { classifier = KmClassifier.TypeParameter(id) }

    private fun extract(property: KmProperty, owner: String = "kettle/sample/TopsKt"): PropertyExtraction =
        context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            extractor.extractProperty(property, JvmInternalName(owner))
        }

    private val typeParameterT = KmTypeParameter("T", 0, KmVariance.INVARIANT)

    private fun genericVar(): KmProperty = KmProperty("value").apply {
        isVar = true
        typeParameters += typeParameterT
        receiverParameterType = classType("kotlin/collections/List", typeParameterType(0))
        returnType = typeParameterType(0)
        getterSignature = JvmMethodSignature("getValue", "(Ljava/util/List;)Ljava/lang/Object;")
        setterSignature = JvmMethodSignature("setValue", "(Ljava/util/List;Ljava/lang/Object;)V")
    }

    @Test
    fun `a generic var extension property yields a getter and a setter keeping the receiver and the type parameter`() {
        val extraction = extract(genericVar())

        extraction.properties.shouldBeEmpty()
        extraction.functions shouldHaveSize 2
        val (getter, setter) = extraction.functions

        getter.name shouldEqual NES("value")
        getter.jvmMethodName shouldEqual NES("getValue")
        getter.hasParameterClause.shouldBeFalse()
        getter.valueParameters.shouldBeEmpty()
        getter.typeParameters.map { it.name } shouldEqual listOf(NES("T"))
        getter.extensionReceiver
            .shouldNotBeNull()
            .type.typeArguments
            .single()
            .isTypeParameterRef
            .shouldBeTrue()
        getter.returnType.isTypeParameterRef.shouldBeTrue()
        getter.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/TopsKt")

        setter.name shouldEqual NES("value_=")
        setter.jvmMethodName shouldEqual NES("setValue")
        setter.typeParameters.map { it.name } shouldEqual listOf(NES("T"))
        setter.extensionReceiver.shouldNotBeNull()
        setter.valueParameters
            .single()
            .type.isTypeParameterRef
            .shouldBeTrue()
        setter.returnType shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("Unit"))
        setter.jvmOwnerInternalName shouldEqual JvmInternalName("kettle/sample/TopsKt")
    }

    @Test
    fun `a val extension property yields a getter and no setter`() {
        val shout = KmProperty("shout").apply {
            receiverParameterType = classType("kotlin/String")
            returnType = classType("kotlin/String")
            getterSignature = JvmMethodSignature("getShout", "(Ljava/lang/String;)Ljava/lang/String;")
        }

        val extraction = extract(shout)

        extraction.properties.shouldBeEmpty()
        val getter = extraction.functions.single()
        getter.name shouldEqual NES("shout")
        getter.jvmMethodName shouldEqual NES("getShout")
        getter.extensionReceiver.shouldNotBeNull().type shouldEqual KTypeRef(NES("kotlin"), NES("String"))
        getter.typeParameters.shouldBeEmpty()
    }

    @Test
    fun `a nullable receiver stays nullable on the getter`() {
        val len = KmProperty("len").apply {
            receiverParameterType = classType("kotlin/String").apply { isNullable = true }
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getLen", "(Ljava/lang/String;)I")
        }

        extract(len)
            .functions
            .single()
            .extensionReceiver
            .shouldNotBeNull()
            .type.isNullable
            .shouldBeTrue()
    }

    @Test
    fun `a bounded type parameter keeps its upper bound`() {
        val bounded = KmTypeParameter("T", 0, KmVariance.INVARIANT).apply {
            upperBounds += classType("kotlin/CharSequence")
        }
        val big = KmProperty("big").apply {
            typeParameters += bounded
            receiverParameterType = typeParameterType(0)
            returnType = classType("kotlin/Boolean")
            getterSignature = JvmMethodSignature("getBig", "(Ljava/lang/CharSequence;)Z")
        }

        val getter = extract(big).functions.single()

        getter.typeParameters
            .single()
            .upperBounds
            .map { it.simpleName } shouldEqual listOf(NES("CharSequence"))
    }

    @Test
    fun `a primitive receiver is carried as the kotlin primitive`() {
        val twice = KmProperty("twice").apply {
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getTwice", "(I)I")
        }

        val getter = extract(twice).functions.single()

        getter.extensionReceiver.shouldNotBeNull().type shouldEqual KTypeRef(NES("kotlin"), NES("Int"))
        getter.jvmMethodName shouldEqual NES("getTwice")
    }

    @Test
    fun `a getter renamed on the JVM keeps its real compiled name`() {
        val renamed = KmProperty("thrice").apply {
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("fetchThrice", "(I)I")
        }

        extract(renamed).functions.single().jvmMethodName shouldEqual NES("fetchThrice")
    }

    @Test
    fun `a member extension property of a class is owned by the class and keeps its accessor names`() {
        val qux = KmProperty("qux").apply {
            isVar = true
            receiverParameterType = classType("kotlin/String")
            returnType = classType("kotlin/String")
            getterSignature = JvmMethodSignature("getQux", "(Ljava/lang/String;)Ljava/lang/String;")
            setterSignature = JvmMethodSignature("setQux", "(Ljava/lang/String;Ljava/lang/String;)V")
        }

        val extraction = extract(qux, owner = "kettle/sample/Host")

        extraction.functions.map { it.name } shouldEqual listOf(NES("qux"), NES("qux_="))
        extraction.functions.map { it.jvmOwnerInternalName }.distinct() shouldEqual
            listOf(JvmInternalName("kettle/sample/Host"))
    }

    @Test
    fun `an abstract member extension property of an interface yields an abstract getter`() {
        val stmValue = KmProperty("stmValue").apply {
            modality = Modality.ABSTRACT
            visibility = Visibility.PUBLIC
            receiverParameterType = classType("kotlin/String")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getStmValue", "(Ljava/lang/String;)I")
        }

        val getter = extract(stmValue, owner = "kettle/sample/Stm").functions.single()

        getter.isAbstract.shouldBeTrue()
        getter.visibility shouldEqual KVisibility.PUBLIC
    }

    @Test
    fun `an extension property whose metadata has no getter signature is skipped with a reason`() {
        val unsigned = KmProperty("unsigned").apply {
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
        }

        val extraction = extract(unsigned)

        extraction.functions.shouldBeEmpty()
        extraction.properties.shouldBeEmpty()
        diagnostics.all.shouldHaveSingleDiagnostic() shouldHaveReasonContaining "getter signature"
    }

    @Test
    fun `a var extension property whose metadata has no setter signature is skipped with a reason`() {
        val unsigned = KmProperty("half").apply {
            isVar = true
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getHalf", "(I)I")
        }

        val extraction = extract(unsigned)

        extraction.functions.shouldBeEmpty()
        diagnostics.all.shouldHaveSingleDiagnostic() shouldHaveReasonContaining "setter signature"
    }

    @Test
    fun `a contextual extension property keeps its context parameters on the getter`() {
        val contextual = KmProperty("ctx").apply {
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getCtx", "(Ljava/lang/String;I)I")
            @OptIn(ExperimentalContextParameters::class)
            contextParameters.add(KmValueParameter("logger").apply { type = classType("kotlin/String") })
        }

        val extraction = extract(contextual)

        extraction.functions
            .single()
            .contextParameters
            .map { it.name } shouldEqual [NES("logger")]
        diagnostics.all.shouldBeEmpty()
    }

    @Test
    fun `a fake-override extension property is not a declared member and is skipped`() {
        val inherited = KmProperty("inherited").apply {
            kind = MemberKind.FAKE_OVERRIDE
            receiverParameterType = classType("kotlin/Int")
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getInherited", "(I)I")
        }

        extract(inherited).functions.shouldBeEmpty()
        diagnostics.all.shouldHaveSingleDiagnostic() shouldHaveReasonContaining "not a declared member"
    }

    @Test
    fun `an ordinary property still extracts as a property with no accessor functions`() {
        val plain = KmProperty("plain").apply {
            returnType = classType("kotlin/Int")
            getterSignature = JvmMethodSignature("getPlain", "()I")
        }

        val extraction = extract(plain)

        extraction.properties.single().jvmGetterName shouldEqual NES("getPlain")
        extraction.functions.shouldBeEmpty()
        extraction.properties
            .single()
            .jvmFieldName
            .shouldBeNull()
    }
}
