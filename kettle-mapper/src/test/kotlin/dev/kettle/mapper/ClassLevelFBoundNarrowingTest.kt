package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "dev.kettle.mapper.classfbound"

/**
 * Pins the class-level applied-bound guard's boundary: a single bound that references only its own
 * type parameter (or none) is emitted; several bounds, or a bound naming another type parameter, stay
 * refused.
 */
class ClassLevelFBoundNarrowingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())])

    private fun classRefusals(result: MappedModule) = result.unsupported.filter {
        it.construct == UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND
    }

    @Test
    fun `Sorter with a self-referencing Comparable bound is not refused`() {
        // class Sorter<T : Comparable<T>>
        val comparableOfT =
            KTypeRef(
                "kotlin",
                Name("Comparable"),
                typeArguments = [KTypeRef.typeParameter(Name("T"))],
                isInterface = true,
            )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Sorter"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [comparableOfT])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            classRefusals(result).isEmpty(),
            "self-referencing single bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val typeParam = classDef.typeParams.single { it.name == Name("T") }
        assertTrue(typeParam.upperBound.isApplied, "Sorter's own upper bound must stay applied")
    }

    @Test
    fun `Builder with a self-referencing owner-class bound is not refused`() {
        // class Builder<T : Builder<T>>
        val builderOfT = KTypeRef(PKG, Name("Builder"), typeArguments = [KTypeRef.typeParameter(Name("T"))])
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Builder"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [builderOfT])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            classRefusals(result).isEmpty(),
            "CRTP self-referencing bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val typeParam = classDef.typeParams.single { it.name == Name("T") }
        assertTrue(typeParam.upperBound.isApplied, "Builder's own upper bound must stay applied")
    }

    @Test
    fun `EnumBox with a self-referencing Enum bound is not refused`() {
        // class EnumBox<T : Enum<T>>
        val enumOfT = KTypeRef("kotlin", Name("Enum"), typeArguments = [KTypeRef.typeParameter(Name("T"))])
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("EnumBox"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [enumOfT])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            classRefusals(result).isEmpty(),
            "self-referencing Enum bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val typeParam = classDef.typeParams.single { it.name == Name("T") }
        assertTrue(typeParam.upperBound.isApplied, "EnumBox's own upper bound must stay applied")
    }

    @Test
    fun `Labeled with a bound not referencing any type parameter is not refused`() {
        // class Labeled<T : Comparable<String>>
        val comparableOfString = KTypeRef(
            "kotlin",
            Name("Comparable"),
            typeArguments = [KTypeRef.STRING],
            isInterface = true,
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Labeled"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [comparableOfString])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            classRefusals(result).isEmpty(),
            "a bound with no type-parameter reference must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val typeParam = classDef.typeParams.single { it.name == Name("T") }
        assertTrue(typeParam.upperBound.isApplied, "Labeled's own upper bound must stay applied")
    }

    @Test
    fun `Named with a plain non-applied bound is unaffected`() {
        // class Named<T : CharSequence>
        val charSequence = KTypeRef.CHAR_SEQUENCE
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Named"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [charSequence])],
        )

        val result = fileWith(decl).mapped()

        assertTrue(
            classRefusals(result).isEmpty(),
            "a plain non-applied bound must not be refused: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef
        requireNotNull(classDef)
        val typeParam = classDef.typeParams.single { it.name == Name("T") }
        assertTrue(!typeParam.upperBound.isApplied, "Named's own upper bound must stay non-applied")
    }

    @Test
    fun `Ranked with several bounds including an applied one is refused`() {
        // class Ranked<T> where T : Comparable<T>, T : java.io.Serializable
        val comparableOfT =
            KTypeRef(
                "kotlin",
                Name("Comparable"),
                typeArguments = [KTypeRef.typeParameter(Name("T"))],
                isInterface = true,
            )
        val serializable = KTypeRef("java.io", Name("Serializable"), isInterface = true)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Ranked"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("T"), upperBounds = [comparableOfT, serializable])],
        )

        val result = fileWith(decl).mapped()

        val refusals = classRefusals(result)
        assertEquals(1, refusals.size, "exactly one CLASS_LEVEL_APPLIED_FBOUND refusal expected: ${result.unsupported}")
        assertTrue(
            refusals
                .single()
                .declarationName
                .toString()
                .endsWith(".T"),
        )
    }

    @Test
    fun `Paired with a bound naming a sibling type parameter is refused`() {
        // class Paired<A, B : Comparable<A>>
        val comparableOfA =
            KTypeRef(
                "kotlin",
                Name("Comparable"),
                typeArguments = [KTypeRef.typeParameter(Name("A"))],
                isInterface = true,
            )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Paired"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(Name("A")), KTypeParam(Name("B"), upperBounds = [comparableOfA])],
        )

        val result = fileWith(decl).mapped()

        val refusals = classRefusals(result)
        assertEquals(1, refusals.size, "exactly one CLASS_LEVEL_APPLIED_FBOUND refusal expected: ${result.unsupported}")
        assertTrue(
            refusals
                .single()
                .declarationName
                .toString()
                .endsWith(".B"),
        )
    }

    @Test
    fun `Handler with a Self bound naming sibling type parameters is refused (the http4k RoutingHandler shape)`() {
        // class Handler<R, F, Self : Matcher<R, F>>
        val matcherOfRF = KTypeRef(
            PKG,
            Name("Matcher"),
            typeArguments = [
                KTypeRef.typeParameter(Name("R")),
                KTypeRef.typeParameter(Name("F")),
            ],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Handler"),
            shape = KPlainClass(),
            typeParameters = [
                KTypeParam(Name("R")),
                KTypeParam(Name("F")),
                KTypeParam(Name("Self"), upperBounds = [matcherOfRF]),
            ],
        )

        val result = fileWith(decl).mapped()

        val refusals = classRefusals(result)
        assertEquals(1, refusals.size, "exactly one CLASS_LEVEL_APPLIED_FBOUND refusal expected: ${result.unsupported}")
        assertTrue(
            refusals
                .single()
                .declarationName
                .toString()
                .endsWith(".Self"),
        )
    }
}
