package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAbbreviation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeParameter
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmVariance
import kotlin.metadata.Visibility
import kotlin.metadata.isSecondary

/**
 * Proves `MetadataTypeMapper` against the real core fixture jar — types, type parameters, value
 * parameters and visibility all map onto `kettle-model` the same way `IrModuleExtractor` would.
 */
class MetadataTypeMappingTest {
    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val diagnostics = MetadataDiagnostics()
    private val mapper = MetadataTypeMapperImpl(index, diagnostics)

    @Test
    fun `Point's primary-ctor param x maps to kotlin Int, non-nullable, not a type-parameter ref`() {
        val point = index.kmClassOf(JvmInternalName("kettle/core/Point")).shouldNotBeNull()
        val primaryCtor = point.constructors.first { !it.isSecondary }
        val x = primaryCtor.valueParameters.first { it.name == "x" }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { x.type.toKotlin() } }

        ref shouldEqual KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int"))
        ref.isNullable.shouldBeFalse()
        ref.isTypeParameterRef.shouldBeFalse()
    }

    @Test
    fun `Crate's type parameter is OUT and Sink's is IN, carried verbatim`() {
        val crate = index.kmClassOf(JvmInternalName("kettle/core/Crate")).shouldNotBeNull()
        val sink = index.kmClassOf(JvmInternalName("kettle/core/Sink")).shouldNotBeNull()

        val crateT = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { crate.typeParameters.single().toKotlin() }
        }
        val sinkT = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { sink.typeParameters.single().toKotlin() }
        }

        crateT.name shouldEqual NES("T")
        crateT.variance shouldEqual KVariance.OUT
        sinkT.name shouldEqual NES("T")
        sinkT.variance shouldEqual KVariance.IN
    }

    @Test
    fun `Crate item's type resolves the numeric TypeParameter id to the name T through the scope stack`() {
        val crate = index.kmClassOf(JvmInternalName("kettle/core/Crate")).shouldNotBeNull()
        val primaryCtor = crate.constructors.first { !it.isSecondary }
        val item = primaryCtor.valueParameters.single { it.name == "item" }
        val scope = TypeParameterScope.EMPTY.push(crate.typeParameters)

        val ref = context(KSourceLocation.UNKNOWN, scope) { mapper.run { item.type.toKotlin() } }

        ref shouldEqual KTypeRef.typeParameter(NES("T"))
        ref.isTypeParameterRef.shouldBeTrue()
    }

    @Test
    fun `nested-scope probe - class-level and method-level ids resolve independently, popping loses the inner one`() {
        val classScope = TypeParameterScope.EMPTY.push([KmTypeParameter("T", 0, KmVariance.INVARIANT)])
        val methodScope = classScope.push([KmTypeParameter("R", 1, KmVariance.INVARIANT)])

        methodScope.nameOf(0) shouldEqual "T"
        methodScope.nameOf(1) shouldEqual "R"

        // "Popping" the method scope means going back to the pre-push scope value - R's id is then
        // unresolvable (a diagnostic-bearing fallback at the toK layer, never a crash here).
        classScope.nameOf(0) shouldEqual "T"
        classScope.nameOf(1).shouldBeNull()
    }

    @Test
    fun `a nested class name splits on the last slash, dot-nested simple name preserved`() {
        val type = KmType().apply {
            classifier = KmClassifier.Class("kettle/core/Widget.Companion")
        }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }

        ref.packageName shouldEqual NES("kettle.core")
        ref.simpleName shouldEqual NES("Widget.Companion")
    }

    @Test
    fun `visibility maps 1-to-1, PRIVATE_TO_THIS to PRIVATE, and an unmapped case defaults to PUBLIC`() {
        mapper.run {
            Visibility.PUBLIC.toKotlin() shouldEqual KVisibility.PUBLIC
            Visibility.PROTECTED.toKotlin() shouldEqual KVisibility.PROTECTED
            Visibility.INTERNAL.toKotlin() shouldEqual KVisibility.INTERNAL
            Visibility.PRIVATE.toKotlin() shouldEqual KVisibility.PRIVATE
            Visibility.PRIVATE_TO_THIS.toKotlin() shouldEqual KVisibility.PRIVATE
            Visibility.LOCAL.toKotlin() shouldEqual KVisibility.PUBLIC
        }
    }

    private fun starProbeParamType(function: String): KTypeRef {
        val probe = index.kmClassOf(JvmInternalName("kettle/core/StarProbe")).shouldNotBeNull()
        val param = probe.functions
            .single { it.name == function }
            .valueParameters
            .single()
        return context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { param.type.toKotlin() } }
    }

    @Test
    fun `a star projection against an unbounded covariant parameter keeps its slot as kotlin Any`() {
        val ref = starProbeParamType("crate")

        ref.simpleName shouldEqual NES("Crate")
        ref.typeArguments shouldEqual listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")))
    }

    @Test
    fun `a star projection against a contravariant parameter keeps its slot as kotlin Nothing`() {
        val ref = starProbeParamType("sink")

        ref.simpleName shouldEqual NES("Sink")
        ref.typeArguments shouldEqual listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing")))
    }

    @Test
    fun `a star projection against an invariant parameter keeps its slot as a wildcard`() {
        val ref = starProbeParamType("shelf")

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection against an explicitly bounded covariant parameter keeps its slot as a wildcard`() {
        val ref = starProbeParamType("labelled")

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection against a java class keeps its slot as a wildcard`() {
        val type = KmType().apply {
            classifier = KmClassifier.Class("java/util/concurrent/Callable")
            arguments.add(KmTypeProjection.STAR)
        }

        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection on a kotlin stdlib type is still dropped`() {
        val ref = starProbeParamType("list")

        ref.typeArguments shouldEqual emptyList<KTypeRef>()
    }

    private fun mapOf(vararg arguments: KmTypeProjection) = KmType().apply {
        classifier = KmClassifier.Class("kotlin/collections/Map")
        this.arguments.addAll(arguments)
    }

    private fun stringProjection() = KmTypeProjection(KmVariance.INVARIANT, classType("kotlin/String"))

    @Test
    fun `a star next to a concrete argument of a kotlin stdlib type keeps its slot as a wildcard`() {
        val trailing = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { mapOf(stringProjection(), KmTypeProjection.STAR).toKotlin() }
        }
        val leading = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { mapOf(KmTypeProjection.STAR, stringProjection()).toKotlin() }
        }

        trailing.typeArguments shouldEqual listOf(KTypeRef.STRING, KTypeRef.STAR_PROJECTION)
        leading.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION, KTypeRef.STRING)
    }

    @Test
    fun `a kotlin stdlib type whose every argument is a star drops them all`() {
        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            mapper.run { mapOf(KmTypeProjection.STAR, KmTypeProjection.STAR).toKotlin() }
        }

        ref.typeArguments shouldEqual emptyList<KTypeRef>()
    }

    private val propsAliasMapper =
        MetadataTypeMapperImpl(index, diagnostics, kotlin.collections.mapOf("kettle/sample/Props" to NES("Stars")))

    private fun starStarAliasUse(expansion: String) = KmType().apply {
        classifier = KmClassifier.Class(expansion)
        arguments.addAll([KmTypeProjection.STAR, KmTypeProjection.STAR])
        abbreviatedType = KmType().apply {
            classifier = KmClassifier.TypeAlias("kettle/sample/Props")
            arguments.addAll([KmTypeProjection.STAR, KmTypeProjection.STAR])
        }
    }

    @Test
    fun `an alias of a kotlin Map used with two stars maps to the expanded bare Map and records no alias`() {
        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            propsAliasMapper.run { starStarAliasUse("kotlin/collections/Map").toKotlin() }
        }

        ref.packageName shouldEqual NES("kotlin.collections")
        ref.simpleName shouldEqual NES("Map")
        ref.typeArguments shouldEqual emptyList<KTypeRef>()
        ref.abbreviation.shouldBeNull()
    }

    @Test
    fun `an alias of a java class used with two stars keeps both slots as wildcards on the alias`() {
        val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) {
            propsAliasMapper.run { starStarAliasUse("java/util/HashMap").toKotlin() }
        }

        ref.simpleName shouldEqual NES("HashMap")
        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION, KTypeRef.STAR_PROJECTION)
        ref.abbreviation shouldEqual KTypeAbbreviation(
            packageName = NES("kettle.sample"),
            simpleName = NES("Props"),
            typeArguments = [KTypeRef.STAR_PROJECTION, KTypeRef.STAR_PROJECTION],
            facadeBaseName = NES("Stars"),
        )
    }

    private fun classType(name: String) = KmType().apply { classifier = KmClassifier.Class(name) }

    @Test
    fun `isInterface matches the IR front end for interfaces, classes, annotations and Kotlin built-ins`() {
        fun isInterfaceOf(name: String) = context(
            KSourceLocation.UNKNOWN,
            TypeParameterScope.EMPTY,
        ) { mapper.run { classType(name).toKotlin() } }.isInterface

        // Kotlin interface / class on the real core fixture jar.
        isInterfaceOf("kettle/core/Greeter").shouldBeTrue()
        isInterfaceOf("kettle/core/Point").shouldBeFalse()

        // JDK: an interface, an abstract class, and an annotation (annotations carry ACC_INTERFACE but are
        // not interfaces here, matching IR's ANNOTATION_CLASS kind).
        isInterfaceOf("java/io/Serializable").shouldBeTrue()
        isInterfaceOf("java/lang/Number").shouldBeFalse()
        isInterfaceOf("java/lang/Deprecated").shouldBeFalse()

        // Kotlin built-in interfaces, never resolved (no physical .class file).
        isInterfaceOf("kotlin/Comparable").shouldBeTrue()
        isInterfaceOf("kotlin/collections/List").shouldBeTrue()
        isInterfaceOf("kotlin/Function1").shouldBeTrue()

        // Kotlin built-in non-interfaces.
        isInterfaceOf("kotlin/Any").shouldBeFalse()
        isInterfaceOf("kotlin/String").shouldBeFalse()
        isInterfaceOf("kotlin/Int").shouldBeFalse()
    }

    @Test
    fun `a type parameter's upper bounds carry isInterface so the mapper can sort a class bound first`() {
        val tp = KmTypeParameter("T", 0, KmVariance.INVARIANT)
        tp.upperBounds += classType("kettle/core/Greeter")
        tp.upperBounds += classType("kettle/core/Point")
        val scope = TypeParameterScope.EMPTY.push(listOf(tp))

        val mapped = context(KSourceLocation.UNKNOWN, scope) { mapper.run { tp.toKotlin() } }

        mapped.upperBounds.map { it.isInterface } shouldEqual listOf(true, false)
    }
}
