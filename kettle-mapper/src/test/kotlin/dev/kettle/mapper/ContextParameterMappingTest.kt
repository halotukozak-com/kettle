package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val LOGGER_REF = KTypeRef(PKG, "Logger")
private val EXTRA_REF = KTypeRef("kotlin", "String")
private val BOX_REF = KTypeRef(PKG, "Box")

/**
 * CTXREC-01 coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked. Per this plan's own scope,
 * CTXREC-01 deliberately stays `[ ]` Pending in `.planning/REQUIREMENTS.md` after this test class — only
 * 10-06, the phase's closing plan, may close it.
 *
 * Structured exactly like [ExtensionMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper,
 * assert on the resulting [dev.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
 */
class ContextParameterMappingTest {
    private fun mapModule(module: KModule) = module.map()

    @Test
    fun `a function with one representable context parameter maps into contextParams`() {
        val fn = KFunctionDecl("greet", STRING_REF, contextParameters = listOf(KValueParam("logger", LOGGER_REF)))
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name })
        assertEquals(Scala3TypeRef(PKG, "Logger"), method.contextParams.single().type)
        assertTrue(method.params.isEmpty())
        assertTrue(method.isContextual)
    }

    @Test
    fun `two context parameters map in order, preserved`() {
        val fn = KFunctionDecl(
            "greetTwo",
            STRING_REF,
            contextParameters = listOf(KValueParam("logger", LOGGER_REF), KValueParam("extra", EXTRA_REF)),
        )
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger", "extra"), method.contextParams.map { it.name })
    }

    @Test
    fun `a context parameter whose type is unrepresentable is refused, and the module still maps every other declaration`() {
        // Same "nested reference with a non-identifier path segment" idiom ExtensionMappingTest's own
        // unrepresentable-receiver test uses -- still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val broken = KFunctionDecl("greet", STRING_REF, contextParameters = listOf(KValueParam("logger", nestedType)))
        val fine = KFunctionDecl("plain", INT_REF)
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(broken, fine))
        val result = mapModule(KModule(listOf(file)))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.NESTED_TYPE_REFERENCE, unsupported.construct)
        assertTrue(unsupported.render().contains("greet"))
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name })
    }

    @Test
    fun `a context parameter whose name is not a plain identifier is refused as NON_IDENTIFIER_NAME`() {
        val broken = KFunctionDecl("greet", STRING_REF, contextParameters = listOf(KValueParam("9logger", LOGGER_REF)))
        val fine = KFunctionDecl("plain", INT_REF)
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(broken, fine))
        val result = mapModule(KModule(listOf(file)))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.NON_IDENTIFIER_NAME, unsupported.construct)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name })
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
            "described",
            STRING_REF,
            contextParameters = listOf(KValueParam("logger", LOGGER_REF)),
            extensionReceiver = KValueParam("self", BOX_REF),
        )
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name })
        assertEquals("self", method.receiverParam?.name)
        assertEquals(Scala3TypeRef(PKG, "Box"), method.receiverParam?.type)
        assertTrue(method.isContextual)
        assertTrue(method.isExtension)
    }

    @Test
    fun `a function with no context parameters maps byte-for-byte as before -- regression`() {
        val fn = KFunctionDecl("triple", INT_REF)
        val file = KFileDecl(PKG, "Ctx.kt", topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.contextParams.isEmpty())
        assertTrue(!method.isContextual)
    }

    /**
     * Class-level fixture, in case a future reader wants a KClassDecl-routed variant nearby -- mirrors
     * ExtensionMappingTest's own object/class-member coverage pattern, kept minimal since mapFunction is
     * the SAME single shared mapping point for all three routings (top-level facade, class member, object
     * member) per its own KDoc.
     */
    @Test
    fun `a class-member function with a context parameter maps identically to the top-level case`() {
        val fn = KFunctionDecl("greet", STRING_REF, contextParameters = listOf(KValueParam("logger", LOGGER_REF)))
        val holder = KClassDecl(PKG, "Holder", KDeclKind.CLASS, functions = listOf(fn))
        val file = KFileDecl(PKG, "Ctx.kt", classes = listOf(holder))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name })
    }
}
