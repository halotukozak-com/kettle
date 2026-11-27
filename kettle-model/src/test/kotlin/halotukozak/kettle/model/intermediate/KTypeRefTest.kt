package halotukozak.kettle.model.intermediate

import halotukozak.kettle.model.intermediate.KTypeRef.starProjectionArgument
import halotukozak.kettle.model.intermediate.KTypeRef.starProjectionSubstitute
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test

/**
 * `KTypeRef.valueClassUnderlying` is an additive, defaulted-null field carrying a `@JvmInline value
 * class`'s single primary-constructor parameter type. It is populated by
 * `IrModuleExtractor.IrType.toKTypeRef` and consumed only by the position-scoped
 * `Scala3TypeMapping.tableStakesValueClassUnderlying` erase path — never from `toScala3`, so every existing
 * `KTypeRef` caller is unaffected.
 */
class KTypeRefTest {
    @Test
    fun `a value-class ref carries its underlying primitive type`() {
        val meters = KTypeRef(
            packageName = NES("kettle.sample"),
            simpleName = NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        meters.valueClassUnderlying?.dottedName shouldEqual NES("kotlin.Double")
    }

    @Test
    fun `a value-class ref carries a String underlying type`() {
        val name = KTypeRef(
            packageName = NES("kettle.sample"),
            simpleName = NES("Name"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.STRING,
        )
        name.valueClassUnderlying?.dottedName shouldEqual NES("kotlin.String")
    }

    @Test
    fun `an ordinary ref has a null valueClassUnderlying by default`() {
        KTypeRef.STRING.valueClassUnderlying.shouldBeNull()
        KTypeRef.typeParameter(NES("T")).valueClassUnderlying.shouldBeNull()
    }

    @Test
    fun `valueClassUnderlying does not participate in equality surprises - it is a normal data-class field`() {
        val a = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        val b = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.DOUBLE,
        )
        val c = KTypeRef(
            NES("kettle.sample"),
            NES("Meters"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.STRING,
        )
        b shouldEqual a
        assert(a != c) { "a different underlying makes two otherwise-equal refs unequal" }
    }

    @Test
    fun `a covariant star bounded only by Any stands for Any`() {
        KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")) shouldEqual
            starProjectionSubstitute(NES("kotlinx.html"), KVariance.OUT, boundedOnlyByAny = true)
    }

    @Test
    fun `a contravariant star stands for Nothing regardless of its bound`() {
        KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing")) shouldEqual
            starProjectionSubstitute(NES("kettle.core"), KVariance.IN, boundedOnlyByAny = false)
    }

    @Test
    fun `a covariant star with a real bound has no substitute`() {
        starProjectionSubstitute(NES("kettle.core"), KVariance.OUT, boundedOnlyByAny = false).shouldBeNull()
    }

    @Test
    fun `an invariant star has no substitute`() {
        starProjectionSubstitute(NES("kettle.core"), KVariance.INVARIANT, boundedOnlyByAny = true).shouldBeNull()
    }

    @Test
    fun `a star against a kotlin dot prefixed target has no substitute even when otherwise eligible`() {
        starProjectionSubstitute(NES("kotlin.collections"), KVariance.OUT, boundedOnlyByAny = true).shouldBeNull()
        starProjectionSubstitute(NES("kotlin"), KVariance.IN, boundedOnlyByAny = true).shouldBeNull()
    }

    @Test
    fun `the kotlin dot prefix check does not exclude a package that merely starts with the letters kotlin`() {
        KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")) shouldEqual
            starProjectionSubstitute(NES("kotlinx.html"), KVariance.OUT, boundedOnlyByAny = true)
    }

    @Test
    fun `a star argument keeps the sound substitute when there is one`() {
        starProjectionArgument(NES("kettle.core"), KVariance.OUT, boundedOnlyByAny = true) shouldEqual KTypeRef.ANY
        starProjectionArgument(NES("kettle.core"), KVariance.IN, boundedOnlyByAny = false) shouldEqual KTypeRef.NOTHING
    }

    @Test
    fun `a star argument with no sound substitute is the wildcard`() {
        starProjectionArgument(NES("kettle.core"), KVariance.INVARIANT, boundedOnlyByAny = true) shouldEqual
            KTypeRef.STAR_PROJECTION
        starProjectionArgument(NES("kettle.core"), KVariance.OUT, boundedOnlyByAny = false) shouldEqual
            KTypeRef.STAR_PROJECTION
    }

    @Test
    fun `a star argument of an unresolved parameter is the wildcard`() {
        starProjectionArgument(NES("java.util.concurrent"), variance = null, boundedOnlyByAny = false) shouldEqual
            KTypeRef.STAR_PROJECTION
    }

    @Test
    fun `a star argument of a kotlin target has no argument at all`() {
        starProjectionArgument(NES("kotlin.collections"), KVariance.INVARIANT, boundedOnlyByAny = true).shouldBeNull()
        starProjectionArgument(NES("kotlin"), variance = null, boundedOnlyByAny = false).shouldBeNull()
    }

    @Test
    fun `stars without an argument next to a concrete argument keep their slots as wildcards`() {
        KTypeRef.starProjectedArguments([KTypeRef.STRING, null]) shouldEqual
            [KTypeRef.STRING, KTypeRef.STAR_PROJECTION]
        KTypeRef.starProjectedArguments([null, KTypeRef.STRING]) shouldEqual
            [KTypeRef.STAR_PROJECTION, KTypeRef.STRING]
    }

    @Test
    fun `stars without an argument in every slot leave no argument at all`() {
        KTypeRef.starProjectedArguments([null, null]) shouldEqual emptyList()
    }

    @Test
    fun `a flat named ref exposes its package and is not a type-parameter ref`() {
        val ref = KTypeRef(NES("com.example"), NES("Widget"))
        ref.packageName shouldEqual NES("com.example")
        ref.isTypeParameterRef.shouldBeFalse()
        ref.dottedName shouldEqual NES("com.example.Widget")
        ref.toString() shouldEqual "com.example.Widget"
    }

    @Test
    fun `typeParameter builds a package-less type-parameter ref`() {
        val ref = KTypeRef.typeParameter(NES("T"))
        ref.packageName.shouldBeNull()
        ref.isTypeParameterRef.shouldBeTrue()
        ref.toString() shouldEqual "T"
    }

    @Test
    fun `a flat type-parameter ref equals the typeParameter factory result`() {
        val flat = KTypeRef(null, NES("T"), isTypeParameterRef = true)
        val factory = KTypeRef.typeParameter(NES("T"))
        flat shouldEqual factory
        flat.hashCode() shouldEqual factory.hashCode()
    }

    @Test
    fun `a type-parameter ref with a package is rejected with the invariant message`() {
        val error = shouldThrow<IllegalArgumentException> {
            KTypeRef(NES("kotlin"), NES("T"), isTypeParameterRef = true)
        }
        error.message shouldEqual
            "a type-parameter ref must have an empty package and a named type must have one; got " +
            "packageName='kotlin', isTypeParameterRef=true"
    }

    @Test
    fun `a named ref without a package is rejected with the invariant message`() {
        val error = shouldThrow<IllegalArgumentException> {
            KTypeRef(null, NES("T"))
        }
        error.message shouldEqual
            "a type-parameter ref must have an empty package and a named type must have one; got " +
            "packageName='null', isTypeParameterRef=false"
    }

    @Test
    fun `copying a non-invariant field keeps a type-parameter ref package-less`() {
        val ref = KTypeRef.typeParameter(NES("R")).copy(isNullable = true)
        ref.isTypeParameterRef.shouldBeTrue()
        ref.packageName.shouldBeNull()
        ref.isNullable.shouldBeTrue()
        ref shouldEqual KTypeRef(null, NES("R"), isTypeParameterRef = true, isNullable = true)
    }

    @Test
    fun `copying a non-invariant field keeps a named ref package`() {
        val ref = KTypeRef.INT.copy(overridesPrimitiveGenericSupertypeMember = true)
        ref.packageName shouldEqual NES("kotlin")
        ref.isTypeParameterRef.shouldBeFalse()
        ref shouldNotEqual KTypeRef.INT
    }

    @Test
    fun `a type-parameter ref with type arguments is rejected as higher-kinded`() {
        val error = shouldThrow<IllegalArgumentException> {
            KTypeRef(null, NES("F"), typeArguments = [KTypeRef.INT], isTypeParameterRef = true)
        }
        error.message shouldEqual
            "a type-parameter reference cannot carry type arguments (Kotlin has no higher-kinded types); got " +
            "F with 1 type argument(s)"
        shouldThrow<IllegalArgumentException> {
            KTypeRef.typeParameter(NES("F")).copy(typeArguments = [KTypeRef.INT])
        }
    }

    @Test
    fun `a Named shape builds the same ref as the flat bridge`() {
        val ref = KTypeRef(KTypeRef.Named(NES("com.example")), NES("Widget"))
        ref shouldEqual KTypeRef(NES("com.example"), NES("Widget"))
        ref.packageName shouldEqual NES("com.example")
    }

    @Test
    fun `the TypeParam shape builds the same ref as typeParameter`() {
        val ref = KTypeRef(KTypeRef.TypeParam, NES("T"))
        ref shouldEqual KTypeRef.typeParameter(NES("T"))
        ref.isTypeParameterRef.shouldBeTrue()
    }

    @Test
    fun `the flat bridge picks the Named shape for a packaged ref`() {
        KTypeRef(NES("kotlin"), NES("Int")).shape shouldEqual KTypeRef.Named(NES("kotlin"))
        KTypeRef.typeParameter(NES("T")).shape shouldEqual KTypeRef.TypeParam
    }
}
