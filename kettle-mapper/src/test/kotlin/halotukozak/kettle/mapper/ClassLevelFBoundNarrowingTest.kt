package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldEndWith
import org.junit.jupiter.api.Test

private val PKG = NES("halotukozak.kettle.mapper.classfbound")

/**
 * Pins the class-level applied-bound boundary: a self-referencing bound, a bound naming a sibling type
 * parameter and a class-led intersection are mapped; several interface-only bounds, one of them applied,
 * stay refused.
 */
class ClassLevelFBoundNarrowingTest {
    private fun classRefusals(result: MappedModule) = result.unsupported.filter {
        it.construct == UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND
    }

    @Test
    fun `Sorter with a self-referencing Comparable bound is not refused`() {
        // class Sorter<T : Comparable<T>>
        val comparableOfT = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            isInterface = true,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Sorter"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        val typeParam = classDef.typeParams.single { it.name == NES("T") }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }

    @Test
    fun `Builder with a self-referencing owner-class bound is not refused`() {
        // class Builder<T : Builder<T>>
        val builderOfT = KTypeRef(PKG, NES("Builder"), typeArguments = [KTypeRef.typeParameter(NES("T"))])
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Builder"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [builderOfT])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        val typeParam = classDef.typeParams.single { it.name == NES("T") }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }

    @Test
    fun `EnumBox with a self-referencing Enum bound is not refused`() {
        // class EnumBox<T : Enum<T>>
        val enumOfT = KTypeRef(
            NES("kotlin"),
            NES("Enum"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("EnumBox"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [enumOfT])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        val typeParam = classDef.typeParams.single { it.name == NES("T") }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }

    @Test
    fun `Labeled with a bound not referencing any type parameter is not refused`() {
        // class Labeled<T : Comparable<String>>
        val comparableOfString = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.STRING],
            isInterface = true,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Labeled"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfString])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        val typeParam = classDef.typeParams.single { it.name == NES("T") }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }

    @Test
    fun `Named with a plain non-applied bound is unaffected`() {
        // class Named<T : CharSequence>
        val charSequence = KTypeRef.CHAR_SEQUENCE
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Named"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [charSequence])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        val typeParam = classDef.typeParams.single { it.name == NES("T") }
        typeParam.upperBound.isApplied.shouldBeFalse()
    }

    @Test
    fun `Ranked with several interface bounds including an applied one is refused (erasure differs from Scala's)`() {
        // class Ranked<T> where T : Comparable<T>, T : java.io.Serializable
        val comparableOfT = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            isInterface = true,
        )
        val serializable = KTypeRef(NES("java.io"), NES("Serializable"), isInterface = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Ranked"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT, serializable])],
        )

        val result = fileWith(PKG, decl).mapped()

        val refusal = result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND
        refusal.declarationName shouldEndWith ".T"
    }

    @Test
    fun `Ranked with the interface Scala erases to listed first maps to an intersection bound`() {
        // class Ranked<T> where T : java.io.Serializable, T : Comparable<T>
        val comparableOfT = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            isInterface = true,
        )
        val serializable = KTypeRef(NES("java.io"), NES("Serializable"), isInterface = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Ranked"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [serializable, comparableOfT])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single { it.name == NES("T") }
            .additionalUpperBounds
            .shouldHaveSize(1)
    }

    @Test
    fun `Ranked with a class bound listed first and an applied interface bound maps to an intersection bound`() {
        // open class Base; class Ranked<T> where T : Base, T : Comparable<T>
        val base = KTypeRef(PKG, NES("Base"))
        val comparableOfT = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("T"))],
            isInterface = true,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Ranked"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT, base])],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val typeParam = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single { it.name == NES("T") }
        typeParam.upperBound.simpleName shouldEqual NES("Base")
        typeParam.additionalUpperBounds
            .single()
            .isApplied
            .shouldBeTrue()
    }

    @Test
    fun `Paired with a bound naming a sibling type parameter is not refused`() {
        // class Paired<A, B : Comparable<A>>
        val comparableOfA = KTypeRef(
            NES("kotlin"),
            NES("Comparable"),
            typeArguments = [KTypeRef.typeParameter(NES("A"))],
            isInterface = true,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Paired"),
            shape = KPlainClass(),
            typeParameters = [
                KTypeParam(NES("A")),
                KTypeParam(NES("B"), upperBounds = [comparableOfA]),
            ],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val typeParam = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .typeParams
            .single { it.name == NES("B") }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }

    @Test
    fun `Handler with a Self bound naming sibling type parameters is not refused (the http4k RoutingHandler shape)`() {
        // class Handler<R, F, Self : Matcher<R, F>>
        val matcherOfRF = KTypeRef(
            PKG,
            NES("Matcher"),
            typeArguments = [
                KTypeRef.typeParameter(NES("R")),
                KTypeRef.typeParameter(NES("F")),
            ],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Handler"),
            shape = KPlainClass(),
            typeParameters = [
                KTypeParam(NES("R")),
                KTypeParam(NES("F")),
                KTypeParam(NES("Self"), upperBounds = [matcherOfRF]),
            ],
        )

        val result = fileWith(PKG, decl).mapped()

        classRefusals(result).shouldBeEmpty()
        val typeParam = result.units.single().unit.classDef.shouldNotBeNull().typeParams.single {
            it.name == NES(
                "Self",
            )
        }
        typeParam.upperBound.isApplied.shouldBeTrue()
    }
}
