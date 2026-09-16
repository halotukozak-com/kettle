package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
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
    private val loc = KSourceLocation("Inner.kt", 5)

    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, "Inner.kt", classes = classes.toList())))

    private fun mapModule(module: KModule) = module.map()

    @Test
    fun `a single-level non-generic-outer inner class flows through the existing companion routing with no refusal`() {
        val inner = KClassDecl(
            PKG,
            "Inner",
            KDeclKind.CLASS,
            isInner = true,
            primaryConstructorParams = listOf(
                KValueParam("outer", KTypeRef(PKG, "Outer")),
                KValueParam("n", INT_REF),
            ),
        )
        val outer = KClassDecl(PKG, "Outer", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(inner))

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
    fun `an inner class of a generic outer is refused with a located INNER_CLASS diagnostic and no nested entry`() {
        val ginner = KClassDecl(PKG, "GInner", KDeclKind.CLASS, isInner = true, isOuterGeneric = true, location = loc)
        val gouter = KClassDecl(PKG, "GOuter", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(ginner))

        val result = mapModule(fileWith(gouter))
        val refusal = result.unsupported.single()
        assertEquals(UnsupportedConstruct.INNER_CLASS, refusal.construct)
        assertEquals("inner class", refusal.declarationKind)
        assertEquals("kettle.sample.GInner", refusal.declarationName)
        assertEquals(loc, refusal.location)
        assertTrue(refusal.reason.contains("type parameter"), "reason: ${refusal.reason}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedClasses.none { it.simpleName == "GInner" })
    }

    @Test
    fun `an inner data class is refused because the folded outer would leak as a data component`() {
        val innerData = KClassDecl(
            PKG,
            "InnerData",
            KDeclKind.CLASS,
            isInner = true,
            isData = true,
            primaryConstructorParams = listOf(
                KValueParam("outer", KTypeRef(PKG, "Outer")),
                KValueParam("v", INT_REF),
            ),
            location = loc,
        )
        val outer = KClassDecl(PKG, "Outer", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(innerData))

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
        val leaf = KClassDecl(
            PKG,
            "Leaf",
            KDeclKind.CLASS,
            isInner = true,
            primaryConstructorParams = listOf(KValueParam("outer", KTypeRef(PKG, "Middle"))),
        )
        val middle = KClassDecl(
            PKG,
            "Middle",
            KDeclKind.CLASS,
            isInner = true,
            primaryConstructorParams = listOf(KValueParam("outer", KTypeRef(PKG, "Outer"))),
            nested = listOf(leaf),
            location = loc,
        )
        val outer = KClassDecl(PKG, "Outer", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(middle))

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
        val plain = KClassDecl(PKG, "Plain", KDeclKind.CLASS, isInner = false, superClass = ANY_REF)
        val holder = KClassDecl(PKG, "Holder", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(plain))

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
            KClassDecl(PKG, "BadInner", KDeclKind.CLASS, isInner = true, isOuterGeneric = true, location = loc)
        val siblingPlain = KClassDecl(PKG, "SiblingPlain", KDeclKind.CLASS, superClass = ANY_REF)
        val outer =
            KClassDecl(PKG, "Outer", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(badInner, siblingPlain))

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
