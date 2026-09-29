package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * A top-level Kotlin function taking/returning a table-stakes `@JvmInline value class` (single
 * primitive/`String` field, direct non-nullable position) erases the value-class reference to its
 * underlying type in the emitted `Scala3DefDef` and flags `valueClassMangledHost`. Every other value-class
 * shape stays refused with a located diagnostic, unchanged.
 */
class ValueClassMappingTest {
    private val PKG = "kettle.sample"

    private val metersRef =
        KTypeRef(PKG, "Meters", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "Double"))
    private val nameRef =
        KTypeRef(PKG, "Name", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "String"))

    // A trivial always-supported sibling so the module still emits a unit even when every value-class
    // function under test is refused.
    private val sanity = KFunctionDecl(
        "sanity",
        KTypeRef("kotlin", "Int"),
        valueParameters = listOf(KValueParam("x", KTypeRef("kotlin", "Int"))),
    )

    private fun mapTopLevel(vararg fns: KFunctionDecl) = KModule(
        listOf(
            KFileDecl(
                PKG,
                "VC.kt",
                topLevelFunctions =
                    fns.toList() + sanity,
            ),
        ),
    ).map()

    @Test
    fun `stretch(Meters) Meters erases both param and return to Double and flags the mangled host`() {
        val result =
            mapTopLevel(KFunctionDecl("stretch", metersRef, valueParameters = listOf(KValueParam("m", metersRef))))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "stretch" }
        assertEquals(listOf(Scala3TypeRef("scala", "Double")), method.params.map { it.type })
        assertEquals(Scala3TypeRef("scala", "Double"), method.returnType)
        assertTrue(method.valueClassMangledHost, "stretch must flag valueClassMangledHost")
    }

    @Test
    fun `raw(Meters) Double erases the param, keeps the ordinary return, still flags the mangled host`() {
        val result = mapTopLevel(
            KFunctionDecl(
                "raw",
                KTypeRef("kotlin", "Double"),
                valueParameters = listOf(KValueParam("m", metersRef)),
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "raw" }
        assertEquals(listOf(Scala3TypeRef("scala", "Double")), method.params.map { it.type })
        assertEquals(Scala3TypeRef("scala", "Double"), method.returnType)
        assertTrue(method.valueClassMangledHost)
    }

    @Test
    fun `a String-underlying value class round-trips through the mapper`() {
        val result = mapTopLevel(KFunctionDecl("greet", nameRef, valueParameters = listOf(KValueParam("n", nameRef))))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "greet" }
        val stringRef = KTypeRef("kotlin", "String").toScala3()
        assertEquals(listOf(stringRef), method.params.map { it.type })
        assertEquals(stringRef, method.returnType)
        assertTrue(method.valueClassMangledHost)
    }

    @Test
    fun `an ordinary function is untouched - valueClassMangledHost stays false`() {
        val result = mapTopLevel(
            KFunctionDecl(
                "plainAdd",
                KTypeRef("kotlin", "Int"),
                valueParameters = listOf(
                    KValueParam("a", KTypeRef("kotlin", "Int")),
                    KValueParam("b", KTypeRef("kotlin", "Int")),
                ),
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "plainAdd" }
        assertFalse(method.valueClassMangledHost)
    }

    @Test
    fun `a value class at a generic position stays refused`() {
        val result = mapTopLevel(
            KFunctionDecl(
                "inList",
                KTypeRef("kotlin", "Int"),
                valueParameters = listOf(
                    KValueParam("xs", KTypeRef("kotlin.collections", "List", typeArguments = listOf(metersRef))),
                ),
            ),
        )
        assertTrue(result.diagnostics.any { it.contains("inList") }, "inList must be refused: ${result.diagnostics}")
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .methods
                .none { it.name == "inList" },
        )
    }

    @Test
    fun `a nullable value class stays refused`() {
        val result = mapTopLevel(
            KFunctionDecl(
                "boxNullable",
                metersRef.copy(isNullable = true),
                valueParameters = listOf(KValueParam("m", metersRef.copy(isNullable = true))),
            ),
        )
        assertTrue(
            result.diagnostics.any {
                it.contains("boxNullable")
            },
            "boxNullable must be refused: ${result.diagnostics}",
        )
    }

    private val innerRef =
        KTypeRef(PKG, "Inner", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "Int"))
    private val outerRef =
        KTypeRef(PKG, "Outer", isValueClass = true, valueClassUnderlying = innerRef)
    private val outer2Ref =
        KTypeRef(PKG, "Outer2", isValueClass = true, valueClassUnderlying = outerRef)

    @Test
    fun `a two-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl("wrap", outerRef, valueParameters = listOf(KValueParam("x", outerRef))),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "wrap" }
        val intRef = KTypeRef("kotlin", "Int").toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        assertTrue(method.valueClassMangledHost, "wrap must flag valueClassMangledHost")
    }

    @Test
    fun `a three-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl("wrap2", outer2Ref, valueParameters = listOf(KValueParam("x", outer2Ref))),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == "wrap2" }
        val intRef = KTypeRef("kotlin", "Int").toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        assertTrue(method.valueClassMangledHost, "wrap2 must flag valueClassMangledHost")
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level stays refused`() {
        val comparableInnerRef = innerRef.copy(valueClassHasExtraSupertype = true)
        val outerOverComparableInner = KTypeRef(
            PKG,
            "OuterOverComparableInner",
            isValueClass = true,
            valueClassUnderlying = comparableInnerRef,
        )
        val result = mapTopLevel(
            KFunctionDecl(
                "wrapIface",
                outerOverComparableInner,
                valueParameters = listOf(KValueParam("x", outerOverComparableInner)),
            ),
        )
        assertTrue(
            result.diagnostics.any { it.contains("wrapIface") && it.contains("FUTURE-05") },
            "wrapIface must be refused (interface-implementing intermediate level): ${result.diagnostics}",
        )
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .methods
                .none { it.name == "wrapIface" },
        )
    }

    @Test
    fun `a value-class function with a default parameter is a documented refused gap`() {
        val result = mapTopLevel(
            KFunctionDecl(
                "scaled",
                metersRef,
                valueParameters = listOf(
                    KValueParam("m", metersRef),
                    KValueParam("by", KTypeRef("kotlin", "Double"), hasDefault = true),
                ),
            ),
        )
        assertTrue(
            result.diagnostics.any { it.contains("scaled") && it.contains("FUTURE-05") },
            "a value-class fun with a default param must be refused with a FUTURE-05 diagnostic: ${result.diagnostics}",
        )
    }
}
