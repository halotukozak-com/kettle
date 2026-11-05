package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val LOGGER_REF = KTypeRef(PKG, NES("Logger"))
private val BOX_REF = KTypeRef(PKG, NES("Box"))

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked.
 *
 * Structured exactly like [ExtensionMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper,
 * assert on the resulting [dev.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
 */
class ContextParameterMappingTest {
    @Test
    fun `a function with one representable context parameter maps into contextParams`() {
        val fn =
            KFunctionDecl(
                NES("greet"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name.toString() })
        assertEquals(Scala3TypeRef(PKG, NES("Logger")), method.contextParams.single().type)
        assertTrue(method.params.isEmpty())
    }

    @Test
    fun `two context parameters map in order, preserved`() {
        val fn = KFunctionDecl(
            NES("greetTwo"),
            KTypeRef.STRING,
            contextParameters = [
                KValueParam(
                    NES("logger"),
                    LOGGER_REF,
                ), KValueParam(NES("extra"), KTypeRef.STRING),
            ],
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger", "extra"), method.contextParams.map { it.name.toString() })
    }

    @Test
    fun `a context parameter whose type is unrepresentable is refused, and the module still maps every other declaration`() {
        // Same "nested reference with a non-identifier path segment" idiom ExtensionMappingTest's own
        // unrepresentable-receiver test uses -- still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val broken =
            KFunctionDecl(
                NES("greet"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("logger"), nestedType)],
            )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [broken, fine])
        val result = KModule([file]).mapped()

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.NESTED_TYPE_REFERENCE, unsupported.construct)
        assertTrue(unsupported.render().contains("greet"))
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name.toString() })
    }

    @Test
    fun `a context parameter whose name is not a plain identifier is refused as NON_IDENTIFIER_NAME`() {
        val broken =
            KFunctionDecl(
                NES("greet"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("9logger"), LOGGER_REF)],
            )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [broken, fine])
        val result = KModule([file]).mapped()

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.NON_IDENTIFIER_NAME, unsupported.construct)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name.toString() })
    }

    /**
     * The context + extension-receiver combination: 10-02's `ContextParameterGroundTruthTest` measured
     * `EXTENSION_WITH_USING_IS_REPRODUCIBLE == true` -- real scalac's own `[PARAM(GIVEN), SPLITCLAUSE,
     * PARAM]` shape for `extension (using ...)(...)` is exactly what Kettle's existing pickler clause
     * machinery already produces once a leading context clause is prepended. The mapper therefore MAPS
     * this combination rather than refusing it -- both fields are populated together.
     */
    @Test
    fun `a context parameter plus an extension receiver both map together, not refused`() {
        val fn = KFunctionDecl(
            NES("described"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name.toString() })
        assertEquals("self", method.receiverParam?.name?.toString())
        assertEquals(Scala3TypeRef(PKG, NES("Box")), method.receiverParam?.type)
        assertTrue(method.isExtension)
    }

    @Test
    fun `a function with no context parameters maps byte-for-byte as before -- regression`() {
        val fn = KFunctionDecl(NES("triple"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.contextParams.isEmpty())
    }

    /**
     * Class-level fixture, in case a future reader wants a KClassDecl-routed variant nearby -- mirrors
     * ExtensionMappingTest's own object/class-member coverage pattern, kept minimal since mapFunction is
     * the SAME single shared mapping point for all three routings (top-level facade, class member, object
     * member) per its own KDoc.
     */
    @Test
    fun `a class-member function with a context parameter maps identically to the top-level case`() {
        val fn =
            KFunctionDecl(
                NES("greet"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            )
        val holder =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Holder"),
                shape = KPlainClass(),
                functions = [fn],
            )
        val file = KFileDecl(PKG, NES("Ctx.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name.toString() })
    }

    @Test
    fun `a context parameter suppresses default overloads, the operator alias and the JvmName alias together`() {
        val fn = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT, hasDefault = true)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            isOperator = true,
            jvmMethodName = NES("add"),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plus"), methods.map { it.name.toString() })
        assertEquals(1, methods.single().params.size)
    }

    @Test
    fun `the same operator without a context parameter does get default overloads, the operator alias and the JvmName alias`() {
        val fn = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT, hasDefault = true)],
            isOperator = true,
            jvmMethodName = NES("add"),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val names = result.units
            .single()
            .unit.objectDef!!
            .methods
            .map { it.name.toString() }
        // Proves the previous test's negative assertion is not vacuous: the SAME shape, minus the
        // context parameter, really does produce all three suppressed members.
        assertTrue(names.contains("+"), "expected an operator alias in $names")
        assertTrue(names.contains("add"), "expected a JvmName alias in $names")
        assertTrue(
            names.count { it == "plus" } >= 2,
            "expected plus to occur at least twice (primary + a default overload): $names",
        )
    }
}
