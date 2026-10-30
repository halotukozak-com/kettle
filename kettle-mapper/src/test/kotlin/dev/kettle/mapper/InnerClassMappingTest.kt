package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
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

private const val PKG = "kettle.sample"

private val ANY_REF = KTypeRef("kotlin", "Any")
private val INT_REF = KTypeRef("kotlin", "Int")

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
        KModule(listOf(KFileDecl(PKG, Name("Inner.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a single-level non-generic-outer inner class flows through the existing companion routing with no refusal`() {
        val inner =
            KClassDecl(
                packageName = PKG,
                simpleName = "Inner",
                shape = KPlainClass(isInner = true),
                primaryConstructorParams = listOf(
                    KValueParam("outer", KTypeRef(PKG, "Outer")),
                    KValueParam("n", INT_REF),
                ),
            )
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(inner),
            )

        val result = mapModule(fileWith(outer))
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val nestedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == "Inner" }
        val outerParam = nestedInner.ctorParams.first()
        assertEquals("outer", outerParam.name)
        assertEquals("Outer", outerParam.type.simpleName)
    }

    @Test
    fun `an inner class of a generic outer is promoted -- outer type parameters lead, folded ctor param applies them`() {
        val ginner =
            KClassDecl(
                packageName = PKG,
                simpleName = "GInner",
                shape = KPlainClass(isInner = true, isOuterGeneric = true),
                typeParameters = listOf(KTypeParam("Q")),
                primaryConstructorParams = listOf(
                    KValueParam("outer", KTypeRef(PKG, "GOuter")),
                    KValueParam("extra", INT_REF),
                ),
                location = loc,
            )
        val gouter =
            KClassDecl(
                packageName = PKG,
                simpleName = "GOuter",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(KTypeParam("P")),
                nested = listOf(ginner),
            )

        val result = mapModule(fileWith(gouter))
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val mappedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == "GInner" }

        assertEquals(
            listOf("P", "Q"),
            mappedInner.typeParams.map { it.name },
            "the outer's own type parameter must LEAD, the inner's own declared parameters follow",
        )
        val outerCtorParam = mappedInner.ctorParams.first()
        assertEquals("outer", outerCtorParam.name)
        assertEquals("GOuter", outerCtorParam.type.simpleName)
        assertEquals(
            listOf("P"),
            outerCtorParam.type.typeArguments.map { it.simpleName },
            "the folded outer constructor parameter must apply the promoted type parameter explicitly",
        )
    }

    @Test
    fun `an inner class's own type parameter shadowing the outer's name is renamed, not refused`() {
        // Real kotlinc ACCEPTS this shadowing source (measured, 61-02's own ground truth) -- the promoted
        // outer parameter must be renamed to a fresh, non-colliding name, never left duplicated.
        val sinner =
            KClassDecl(
                packageName = PKG,
                simpleName = "SInner",
                shape = KPlainClass(isInner = true, isOuterGeneric = true),
                typeParameters = listOf(KTypeParam("P")),
                primaryConstructorParams = listOf(
                    KValueParam("outer", KTypeRef(PKG, "SOuter")),
                    KValueParam("extra", KTypeRef(packageName = "", simpleName = "P", isTypeParameterRef = true)),
                ),
                location = loc,
            )
        val souter =
            KClassDecl(
                packageName = PKG,
                simpleName = "SOuter",
                shape = KPlainClass(),
                superClass = ANY_REF,
                typeParameters = listOf(KTypeParam("P")),
                nested = listOf(sinner),
            )

        val result = mapModule(fileWith(souter))
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")

        val mappedInner = result.units
            .single()
            .unit.objectDef!!
            .nestedClasses
            .single { it.simpleName == "SInner" }

        val typeParamNames = mappedInner.typeParams.map { it.name }
        assertEquals(2, typeParamNames.size, "renaming must never collapse two distinct parameters into one")
        assertEquals(
            typeParamNames.size,
            typeParamNames.toSet().size,
            "no duplicate type parameter names: $typeParamNames",
        )
        assertTrue("P" in typeParamNames, "the inner's own declared P must survive unrenamed: $typeParamNames")
        val promotedName = typeParamNames.first { it != "P" }

        val outerCtorParam = mappedInner.ctorParams.first()
        assertEquals(
            listOf(promotedName),
            outerCtorParam.type.typeArguments.map { it.simpleName },
            "the folded outer constructor parameter must apply the RENAMED promoted parameter",
        )
        // The inner's own `extra: P` parameter must keep referring to SInner's own P, not the renamed outer one.
        val extraCtorParam = mappedInner.ctorParams[1]
        assertEquals("P", extraCtorParam.type.simpleName)
    }

    @Test
    fun `an inner data class is refused because the folded outer would leak as a data component`() {
        val innerData =
            KClassDecl(
                packageName = PKG,
                simpleName = "InnerData",
                shape = KPlainClass(isInner = true, isData = true),
                primaryConstructorParams = listOf(
                    KValueParam("outer", KTypeRef(PKG, "Outer")),
                    KValueParam("v", INT_REF),
                ),
                location = loc,
            )
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(innerData),
            )

        val result = mapModule(fileWith(outer))
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.INNER_CLASS, refusal.construct)
        assertEquals("kettle.sample.InnerData", refusal.declarationName)
        assertTrue(refusal.reason.contains("copy") || refusal.reason.contains("component"), "reason: ${refusal.reason}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedClasses.none { it.simpleName == "InnerData" })
    }

    @Test
    fun `a multi-level nested inner class is refused, one level up from the leaf`() {
        val leaf =
            KClassDecl(
                packageName = PKG,
                simpleName = "Leaf",
                shape = KPlainClass(isInner = true),
                primaryConstructorParams = listOf(KValueParam("outer", KTypeRef(PKG, "Middle"))),
            )
        val middle =
            KClassDecl(
                packageName = PKG,
                simpleName = "Middle",
                shape = KPlainClass(isInner = true),
                primaryConstructorParams = listOf(KValueParam("outer", KTypeRef(PKG, "Outer"))),
                nested = listOf(leaf),
                location = loc,
            )
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(middle),
            )

        val result = mapModule(fileWith(outer))
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.INNER_CLASS, refusal.construct)
        assertEquals("kettle.sample.Middle", refusal.declarationName)
        assertTrue(refusal.reason.contains("multi-level"), "reason: ${refusal.reason}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedClasses.none { it.simpleName == "Middle" })
    }

    @Test
    fun `the static-nested control -- isInner false -- maps exactly as before, no refusal`() {
        val plain =
            KClassDecl(
                packageName = PKG,
                simpleName = "Plain",
                shape = KPlainClass(isInner = false),
                superClass = ANY_REF,
            )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = "Holder",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(plain),
            )

        val result = mapModule(fileWith(holder))
        assertTrue(result.unsupported.isEmpty(), "unexpected: ${result.diagnostics}")
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .nestedClasses
                .any { it.simpleName == "Plain" },
        )
    }

    @Test
    fun `refusing an inner class does not prevent the outer or a sibling nested class from emitting`() {
        val badInner =
            KClassDecl(
                packageName = PKG,
                simpleName = "BadInner",
                shape = KPlainClass(isInner = true, isOuterGeneric = true),
                location = loc,
            )
        val siblingPlain =
            KClassDecl(packageName = PKG, simpleName = "SiblingPlain", shape = KPlainClass(), superClass = ANY_REF)
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(badInner, siblingPlain),
            )

        val result = mapModule(fileWith(outer))
        assertEquals(1, result.unsupported.size)
        assertEquals(
            1,
            result.units.size,
            "the outer class must still emit its own unit -- skip with warning, never abort",
        )
        val objectDef = result.units
            .single()
            .unit.objectDef!!
        assertTrue(objectDef.nestedClasses.any { it.simpleName == "SiblingPlain" })
        assertTrue(objectDef.nestedClasses.none { it.simpleName == "BadInner" })
    }
}
