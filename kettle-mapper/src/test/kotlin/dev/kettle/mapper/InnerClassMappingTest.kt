package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = Name("kettle.sample")

/**
 * 13-02 Task 2: `KotlinToScala3Mapper.mapTopLevelClass`'s new `inner class` refusal branch, evaluated
 * BEFORE the existing 08-07 companion-hosted nested-class routing. The single-level, non-generic-outer,
 * non-data case (Option B) needs NO new emission path — it flows through the EXISTING routing once the
 * outer parameter is an ordinary entry in `primaryConstructorParams` (Task 1's extractor change).
 *
 * Idiom copied from [NestedClassMappingTest] (hand-built `KModule`/`KFileDecl` fixtures) and
 * [TypeAliasMappingTest] (asserting on `MappedModule.unsupported`).
 */
class InnerClassMappingTest {
    private val loc = KSourceLocation(Name("Inner.kt"), 5)

    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, Name("Inner.kt"), classes = classes.toList())])

    @Test
    fun `a single-level non-generic-outer inner class flows through the existing companion routing with no refusal`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = Name("Inner"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [
                KValueParam(Name("outer"), KTypeRef(PKG, Name("Outer"))),
                KValueParam(Name("n"), KTypeRef.INT),
            ],
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(outer).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val nestedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == Name("Inner") }
        val outerParam = nestedInner.ctorParams.first()
        assertEquals("outer", outerParam.name.toString())
        assertEquals(Name("Outer"), outerParam.type.simpleName)
    }

    @Test
    fun `an inner class of a generic outer is promoted -- outer type parameters lead, folded ctor param applies them`() {
        val ginner = KClassDecl(
            packageName = PKG,
            simpleName = Name("GInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            typeParameters = [KTypeParam(Name("Q"))],
            primaryConstructorParams = [
                KValueParam(Name("outer"), KTypeRef(PKG, Name("GOuter"))),
                KValueParam(Name("extra"), KTypeRef.INT),
            ],
            location = loc,
        )
        val gouter = KClassDecl(
            packageName = PKG,
            simpleName = Name("GOuter"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(Name("P"))],
            nested = [ginner],
        )

        val result = fileWith(gouter).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val mappedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == Name("GInner") }

        assertEquals(
            listOf("P", "Q"),
            mappedInner.typeParams.map { it.name.toString() },
            "the outer's own type parameter must LEAD, the inner's own declared parameters follow",
        )
        val outerCtorParam = mappedInner.ctorParams.first()
        assertEquals("outer", outerCtorParam.name.toString())
        assertEquals(Name("GOuter"), outerCtorParam.type.simpleName)
        assertEquals(
            listOf(Name("P")),
            outerCtorParam.type.typeArguments.map { it.simpleName },
            "the folded outer constructor parameter must apply the promoted type parameter explicitly",
        )
    }

    @Test
    fun `an inner class's own type parameter shadowing the outer's name is renamed, not refused`() {
        // Real kotlinc ACCEPTS this shadowing source (measured, 61-02's own ground truth) -- the promoted
        // outer parameter must be renamed to a fresh, non-colliding name, never left duplicated.
        val sinner = KClassDecl(
            packageName = PKG,
            simpleName = Name("SInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            typeParameters = [KTypeParam(Name("P"))],
            primaryConstructorParams = [
                KValueParam(Name("outer"), KTypeRef(PKG, Name("SOuter"))),
                KValueParam(
                    Name("extra"),
                    KTypeRef(packageName = null, simpleName = Name("P"), isTypeParameterRef = true),
                ),
            ],
            location = loc,
        )
        val souter = KClassDecl(
            packageName = PKG,
            simpleName = Name("SOuter"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(Name("P"))],
            nested = [sinner],
        )

        val result = fileWith(souter).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val mappedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == Name("SInner") }

        val typeParamNames = mappedInner.typeParams.map { it.name }
        assertEquals(2, typeParamNames.size, "renaming must never collapse two distinct parameters into one")
        assertEquals(
            typeParamNames.size,
            typeParamNames.toSet().size,
            "no duplicate type parameter names: $typeParamNames",
        )
        assertTrue(Name("P") in typeParamNames, "the inner's own declared P must survive unrenamed: $typeParamNames")
        val promotedName = typeParamNames.first { it != Name("P") }

        val outerCtorParam = mappedInner.ctorParams.first()
        assertEquals(
            listOf(promotedName),
            outerCtorParam.type.typeArguments.map { it.simpleName },
            "the folded outer constructor parameter must apply the RENAMED promoted parameter",
        )
        // The inner's own `extra: P` parameter must keep referring to SInner's own P, not the renamed outer one.
        val extraCtorParam = mappedInner.ctorParams[1]
        assertEquals(Name("P"), extraCtorParam.type.simpleName)
    }

    @Test
    fun `an inner data class is refused because the folded outer would leak as a data component`() {
        val innerData = KClassDecl(
            packageName = PKG,
            simpleName = Name("InnerData"),
            shape = KPlainClass(isInner = true, isData = true),
            primaryConstructorParams = [
                KValueParam(Name("outer"), KTypeRef(PKG, Name("Outer"))),
                KValueParam(Name("v"), KTypeRef.INT),
            ],
            location = loc,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [innerData],
        )

        val result = fileWith(outer).mapped()
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.INNER_CLASS, refusal.construct)
        assertEquals(Name("kettle.sample.InnerData"), refusal.declarationName)
        assertTrue(refusal.reason.contains("copy") || refusal.reason.contains("component"), "reason: ${refusal.reason}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedClasses.none { it.simpleName == Name("InnerData") })
    }

    @Test
    fun `a multi-level nested inner class is refused, one level up from the leaf`() {
        val leaf = KClassDecl(
            packageName = PKG,
            simpleName = Name("Leaf"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [KValueParam(Name("outer"), KTypeRef(PKG, Name("Middle")))],
        )
        val middle = KClassDecl(
            packageName = PKG,
            simpleName = Name("Middle"),
            shape = KPlainClass(isInner = true),
            primaryConstructorParams = [KValueParam(Name("outer"), KTypeRef(PKG, Name("Outer")))],
            nested = [leaf],
            location = loc,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [middle],
        )

        val result = fileWith(outer).mapped()
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.INNER_CLASS, refusal.construct)
        assertEquals(Name("kettle.sample.Middle"), refusal.declarationName)
        assertTrue(refusal.reason.contains("multi-level"), "reason: ${refusal.reason}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedClasses.none { it.simpleName == Name("Middle") })
    }

    @Test
    fun `the static-nested control -- isInner false -- maps exactly as before, no refusal`() {
        val plain = KClassDecl(
            packageName = PKG,
            simpleName = Name("Plain"),
            shape = KPlainClass(isInner = false),
            superClass = KTypeRef.ANY,
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = Name("Holder"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [plain],
        )

        val result = fileWith(holder).mapped()
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .nestedClasses
                .any { it.simpleName == Name("Plain") },
        )
    }

    @Test
    fun `refusing an inner class does not prevent the outer or a sibling nested class from emitting`() {
        val badInner = KClassDecl(
            packageName = PKG,
            simpleName = Name("BadInner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            location = loc,
        )
        val siblingPlain =
            KClassDecl(
                packageName = PKG,
                simpleName = Name("SiblingPlain"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
            )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [badInner, siblingPlain],
        )

        val result = fileWith(outer).mapped()
        assertEquals(1, result.unsupported.size)
        assertEquals(
            1,
            result.units.size,
            "the outer class must still emit its own unit -- skip with warning, never abort",
        )
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == Name("SiblingPlain") })
        assertTrue(objectDef.nestedClasses.none { it.simpleName == Name("BadInner") })
    }
}
