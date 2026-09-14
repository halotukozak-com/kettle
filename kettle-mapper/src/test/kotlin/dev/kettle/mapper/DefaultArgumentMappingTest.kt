package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefDef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val MARKER_REF = KTypeRef(PKG, "Marker")

/**
 * DEFARG-02 coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes and no scalac. Pins the pre-DEFARG-02 trailing-run overload set
 * as a regression tripwire (test 1), the new non-trailing single-drop trigger (tests 2, 4), the two
 * deliberate exclusions (tests 3, 6), and the mandatory erased-signature collision refusal (test 5).
 */
class DefaultArgumentMappingTest {
    private fun mapModule(module: KModule) = KotlinToScala3Mapper().map(module)

    private fun mapHolder(
        fn: KFunctionDecl,
        holderName: String = "Holder",
    ): MappedModule {
        val holder = KClassDecl(PKG, holderName, KDeclKind.CLASS, functions = listOf(fn))
        val file = KFileDecl(PKG, "$holderName.kt", classes = listOf(holder))
        return mapModule(KModule(listOf(file)))
    }

    private fun MappedModule.methods(): List<Scala3DefDef> = units.single().unit.classDef!!.methods

    // DEFAULTBRIDGE-01 (39-02): the top-level/file-facade sibling of mapHolder/methods above -- mirrors
    // ExtensionMappingTest's own topLevelFunctions helper shape.
    private fun mapFileTopLevel(fn: KFunctionDecl): MappedModule {
        val file = KFileDecl(PKG, "Ext.kt", topLevelFunctions = listOf(fn))
        return mapModule(KModule(listOf(file)))
    }

    private fun MappedModule.facadeMethods(): List<Scala3DefDef> = units.single().unit.objectDef!!.methods

    @Test
    fun `a trailing default run still produces exactly the pre-DEFARG-02 overload set`() {
        // fun sum3(a: Int, b: Int = 10, c: Int = 100) -- FIDELITY-01a regression tripwire at the mapper level.
        val result =
            mapHolder(
                KFunctionDecl(
                    "sum3",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("a", INT_REF),
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", INT_REF, hasDefault = true),
                        ),
                ),
            )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == "sum3" }
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("a", "b"), listOf("a")),
            overloads.map { m -> m.params.map { it.name } },
        )
        assertEquals(listOf(null, 4, 6), overloads.map { it.defaultForward?.mask })
    }

    @Test
    fun `a non-trailing defaulted parameter gets exactly one extra overload dropping only itself`() {
        val result =
            mapHolder(
                KFunctionDecl(
                    "middleDefault",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("a", INT_REF),
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", INT_REF),
                        ),
                ),
            )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == "middleDefault" }
        assertEquals(
            listOf(listOf("a", "b", "c"), listOf("a", "c")),
            overloads.map { m -> m.params.map { it.name } },
        )
        val drop = overloads.single { it.params.map { p -> p.name } == listOf("a", "c") }
        assertEquals(2, drop.defaultForward?.mask)
        assertEquals(listOf("b"), drop.defaultForward?.droppedParams?.map { it.name })
    }

    @Test
    fun `a defaulted parameter inside the trailing run gets NO extra single-drop overload`() {
        // Reusing sum3: a hypothetical drop-b-only overload would have mask 2. It must not exist -- that is
        // exactly what prevents an erasure collision with the drop-c (mask 4) trailing overload.
        val result =
            mapHolder(
                KFunctionDecl(
                    "sum3",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("a", INT_REF),
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", INT_REF, hasDefault = true),
                        ),
                ),
            )
        assertTrue(
            result.methods().none { it.defaultForward?.mask == 2 },
            "no drop-b-only overload may be synthesized",
        )
    }

    @Test
    fun `two non-trailing defaults each get their own overload`() {
        // fun two(a: Int, b: Int = 1, c: String = "x", d: Int): trailing run is 0, so both b and c are
        // non-trailing defaults. Erased signatures (ILjava/lang/String;I) and (III) are distinct -- nothing
        // is refused.
        val result =
            mapHolder(
                KFunctionDecl(
                    "two",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("a", INT_REF),
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", STRING_REF, hasDefault = true),
                            KValueParam("d", INT_REF),
                        ),
                ),
            )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == "two" }
        assertEquals(
            listOf(listOf("a", "b", "c", "d"), listOf("a", "c", "d"), listOf("a", "b", "d")),
            overloads.map { m -> m.params.map { it.name } },
        )
        assertEquals(listOf(null, 2, 4), overloads.map { it.defaultForward?.mask })
    }

    @Test
    fun `an erased-signature collision refuses that overload with a located DEFAULT_ARGUMENT diagnostic`() {
        // fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2): trailing run is 1 (d), so overloads are
        // drop-d [a,b,c] and drop-b [a,c,d] -- both erase to (III). First-seen (drop-d) wins.
        val result =
            mapHolder(
                KFunctionDecl(
                    "clash",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("a", INT_REF),
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", INT_REF),
                            KValueParam("d", INT_REF, hasDefault = true),
                        ),
                    location = KSourceLocation("Clash.kt", 3),
                ),
                holderName = "Clash",
            )

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Clash.clash"), "render was: $rendered")
        assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), "render was: $rendered")
        assertTrue(rendered.contains("Clash.kt:3"), "render was: $rendered")

        val overloads = result.methods().filter { it.name == "clash" }
        assertEquals(
            listOf(listOf("a", "b", "c", "d"), listOf("a", "b", "c")),
            overloads.map { m -> m.params.map { it.name } },
        )
    }

    @Test
    fun `abstract members, extension functions and contextual functions still get no overload at all`() {
        // DEFAULTBRIDGE-01 (39-02): this pins the NARROWER, still-excluded sub-case -- a CLASS-MEMBER
        // extension function (mapHolder's own jvmOwnerIsStatic = false shape), never the top-level/
        // file-facade shape the test below (mapFileTopLevel) now covers. The relaxed gate is
        // `receiverParam == null || jvmOwnerIsStatic`; for this shape both operands are false, so the
        // exclusion is unchanged.
        val result =
            mapHolder(
                KFunctionDecl(
                    "ext",
                    INT_REF,
                    valueParameters =
                        listOf(
                            KValueParam("b", INT_REF, hasDefault = true),
                            KValueParam("c", INT_REF),
                        ),
                    extensionReceiver = KValueParam("self", INT_REF),
                ),
            )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(1, result.methods().count { it.name == "ext" })
    }

    @Test
    fun `a top-level extension function with a trailing default parameter synthesizes a reduced-arity overload`() {
        // DEFAULTBRIDGE-01 (39-02): fun Box.describe(prefix: String, marker: Marker = Marker.INSTANCE): String
        // -- a top-level/file-facade extension function (jvmOwnerIsStatic = true at mapFile's own top-level-
        // function call site). TODAY (pre-fix) the `receiverParam == null` gate excludes this shape entirely,
        // so only 1 overload (the uncallable full-arity primary) is produced -- this is the RED assertion.
        val result =
            mapFileTopLevel(
                KFunctionDecl(
                    "describe",
                    STRING_REF,
                    valueParameters =
                        listOf(
                            KValueParam("prefix", STRING_REF),
                            KValueParam("marker", MARKER_REF, hasDefault = true),
                        ),
                    extensionReceiver = KValueParam("self", INT_REF),
                ),
            )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.facadeMethods().filter { it.name == "describe" }
        assertEquals(
            listOf(listOf("prefix", "marker"), listOf("prefix")),
            overloads.map { m -> m.params.map { it.name } },
        )
        val reduced = overloads.single { it.params.map { p -> p.name } == listOf("prefix") }
        assertEquals(2, reduced.defaultForward?.mask)
        assertEquals(listOf("marker"), reduced.defaultForward?.droppedParams?.map { it.name })
    }
}
