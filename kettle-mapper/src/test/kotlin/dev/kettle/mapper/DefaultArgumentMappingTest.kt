package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KClassShape
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val MARKER_REF = KTypeRef(PKG, NES("Marker"))

private val FUNCTION0_REF = KTypeRef(NES("kotlin"), NES("Function0"), typeArguments = [KTypeRef.UNIT])
private val FUNCTION1_REF = KTypeRef(NES("kotlin"), NES("Function1"), typeArguments = [MARKER_REF, KTypeRef.UNIT])

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac. Pins the trailing-run overload set as a regression tripwire, the
 * non-trailing single-drop trigger, the two deliberate exclusions, the mandatory erased-signature
 * collision refusal, and every non-empty subset of the non-trailing defaulted parameters -- alone and
 * combined with a trailing-suffix drop -- including the kotlin.Result bridge reindex and the candidate
 * budget's silent fallback.
 */
class DefaultArgumentMappingTest {
    private fun mapHolder(fn: KFunctionDecl, holderName: String = "Holder"): MappedModule {
        val holder =
            KClassDecl(packageName = PKG, simpleName = NES(holderName), shape = KPlainClass(), functions = [fn])
        val file = KFileDecl(PKG, NES("$holderName.kt"), classes = [holder])
        return KModule([file]).mapped()
    }

    private fun mapHolderWithFunctions(functions: List<KFunctionDecl>, holderName: String = "Holder"): MappedModule {
        val holder =
            KClassDecl(packageName = PKG, simpleName = NES(holderName), shape = KPlainClass(), functions = functions)
        val file = KFileDecl(PKG, NES("$holderName.kt"), classes = [holder])
        return KModule([file]).mapped()
    }

    private fun mapAbstractHolder(
        fn: KFunctionDecl,
        shape: KClassShape,
        holderName: String,
    ): MappedModule {
        val holder = KClassDecl(PKG, NES(holderName), shape, functions = [fn], isAbstract = true)
        val file = KFileDecl(PKG, NES("$holderName.kt"), classes = [holder])
        return KModule([file]).mapped()
    }

    private fun MappedModule.methods(): List<Scala3DefDef> = units
        .single()
        .unit.classDef!!
        .methods

    // The top-level/file-facade sibling of mapHolder/methods above -- mirrors ExtensionMappingTest's own
    // topLevelFunctions helper shape.
    private fun mapFileTopLevel(fn: KFunctionDecl): MappedModule {
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        return KModule([file]).mapped()
    }

    private fun MappedModule.facadeMethods(): List<Scala3DefDef> = units
        .single()
        .unit.objectDef!!
        .methods

    @Test
    fun `a trailing default run still produces exactly today's overload set`() {
        // fun sum3(a: Int, b: Int = 10, c: Int = 100) -- regression tripwire at the mapper level.
        val result = mapHolder(
            KFunctionDecl(
                NES("sum3"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("sum3") }
        assertEquals(
            [["a", "b", "c"], ["a", "b"], ["a"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertEquals([null, 4, 6], overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
    }

    @Test
    fun `a non-trailing defaulted parameter gets exactly one extra overload dropping only itself`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("middleDefault"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("middleDefault") }
        assertEquals(
            [["a", "b", "c"], ["a", "c"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val drop = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c"] }
        assertEquals(2, (drop.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(["b"], (drop.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() })
    }

    @Test
    fun `a defaulted parameter inside the trailing run gets NO extra single-drop overload`() {
        // Reusing sum3: a hypothetical drop-b-only overload would have mask 2. It must not exist -- that is
        // exactly what prevents an erasure collision with the drop-c (mask 4) trailing overload.
        val result = mapHolder(
            KFunctionDecl(
                NES("sum3"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        assertTrue(
            result.methods().none { (it.synthesis as? Scala3DefaultForward)?.mask == 2 },
            "no drop-b-only overload may be synthesized",
        )
    }

    @Test
    fun `two non-trailing defaults get one overload each plus one dropping both`() {
        // fun two(a: Int, b: Int = 1, c: String = "x", d: Int): trailing run is 0, so both b and c are
        // non-trailing defaults. Erased signatures (ILjava/lang/String;I) for drop-b, (III) for drop-c,
        // and (II) for the new drop-both sibling are all distinct -- nothing is refused.
        val result = mapHolder(
            KFunctionDecl(
                NES("two"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("d"), KTypeRef.INT),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("two") }
        assertEquals(
            [["a", "b", "c", "d"], ["a", "c", "d"], ["a", "b", "d"], ["a", "d"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertEquals([null, 2, 4, 6], overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "d"] }
        assertEquals(
            ["b", "c"],
            (dropBoth.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `three non-trailing defaults produce every non-empty subset in size-then-mask order`() {
        // Six genuinely different JVM types across a, b, c, d, e, f, g -- a same-typed fixture would
        // collide between already-shipped singletons instead of proving the new subset enumeration.
        val result = mapHolder(
            KFunctionDecl(
                NES("three"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.STRING),
                    KValueParam(NES("d"), KTypeRef.DOUBLE, hasDefault = true),
                    KValueParam(NES("e"), KTypeRef.LONG),
                    KValueParam(NES("f"), KTypeRef.FLOAT, hasDefault = true),
                    KValueParam(NES("g"), KTypeRef.SHORT),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("three") }
        val allNames = ["a", "b", "c", "d", "e", "f", "g"]
        assertEquals(
            [
                ["a", "b", "c", "d", "e", "f", "g"],
                ["a", "c", "d", "e", "f", "g"],
                ["a", "b", "c", "e", "f", "g"],
                ["a", "b", "c", "d", "e", "g"],
                ["a", "c", "e", "f", "g"],
                ["a", "c", "d", "e", "g"],
                ["a", "b", "c", "e", "g"],
                ["a", "c", "e", "g"],
            ],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertEquals(
            [null, 2, 8, 32, 10, 34, 40, 42],
            overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask },
        )
        overloads.filter { it.synthesis is Scala3DefaultForward }.forEach { overload ->
            val keptNames = overload.params.map { it.name.toString() }.toSet()
            val expectedDropped = allNames.filterNot { it in keptNames }
            assertEquals(
                expectedDropped,
                (overload.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
                "dropped params must equal the complement of kept params, in original order",
            )
        }
    }

    @Test
    fun `a non-trailing default combines with every trailing-suffix drop`() {
        // a, c, d, e each a different JVM type from b and each other, so a kept-type-sequence collision
        // is impossible.
        val result = mapHolder(
            KFunctionDecl(
                NES("mixed"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.STRING),
                    KValueParam(NES("d"), KTypeRef.DOUBLE, hasDefault = true),
                    KValueParam(NES("e"), KTypeRef.LONG, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("mixed") }
        assertEquals(
            [
                ["a", "b", "c", "d", "e"],
                ["a", "b", "c", "d"],
                ["a", "b", "c"],
                ["a", "c", "d", "e"],
                ["a", "c", "d"],
                ["a", "c"],
            ],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertEquals([null, 16, 24, 2, 18, 26], overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
    }

    @Test
    fun `a multi-drop sibling keeps its kotlin Result bridge index on the same parameter`() {
        // a, b, c, e each a different JVM type from r (and each other), isolating the bridge reindex from
        // any unrelated erasure collision.
        val resultRef =
            KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
        val result = mapFileTopLevel(
            KFunctionDecl(
                NES("bridged"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("r"), resultRef),
                    KValueParam(NES("e"), KTypeRef.LONG),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.facadeMethods().filter { it.name == NES("bridged") }
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "b", "c", "r", "e"] }
        assertEquals(setOf(3), full.directBridgeParamIndices)
        for ([_, _, _, _, _, params, _, _, _, _, _, _, _, _, _, directBridgeParamIndices] in overloads) {
            assertEquals(
                ["r"],
                directBridgeParamIndices.map { params[it].name.toString() },
                "every bridged sibling must keep its bridge on r: ${params.map { it.name }}",
            )
        }
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "r", "e"] }
        assertEquals(setOf(1), dropBoth.directBridgeParamIndices)
    }

    @Test
    fun `a new subset overload colliding with a declared overload is refused, every other sibling survives`() {
        // pick(x, y) is declared first; pick(a, b = true, c = 1.0, d) second. b: Boolean and c: Double are
        // distinct from a: Int and d: String, so only the drop-both-b-and-c sibling erases the same as the
        // declared overload.
        val declared = KFunctionDecl(
            NES("pick"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("x"), KTypeRef.INT),
                KValueParam(NES("y"), KTypeRef.STRING),
            ],
        )
        val withDefaults = KFunctionDecl(
            NES("pick"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.DOUBLE, hasDefault = true),
                KValueParam(NES("d"), KTypeRef.STRING),
            ],
            location = KSourceLocation(NES("Holder.kt"), 7),
        )
        val result = mapHolderWithFunctions([declared, withDefaults])

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Holder.pick"), "render was: $rendered")

        val overloads = result.methods().filter { it.name == NES("pick") }
        assertEquals(
            [["x", "y"], ["a", "b", "c", "d"], ["a", "c", "d"], ["a", "b", "d"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertTrue(
            overloads.none { it.params.map { p -> p.name.toString() } == ["a", "d"] },
            "the colliding [a, d] sibling must be refused",
        )
    }

    @Test
    fun `a signature over the subset budget keeps exactly the single-drop overload set`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("wide"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("p1"), KTypeRef.BOOLEAN, hasDefault = true),
                    KValueParam(NES("x1"), KTypeRef.STRING),
                    KValueParam(NES("p2"), KTypeRef.BYTE, hasDefault = true),
                    KValueParam(NES("x2"), KTypeRef.STRING),
                    KValueParam(NES("p3"), KTypeRef.SHORT, hasDefault = true),
                    KValueParam(NES("x3"), KTypeRef.STRING),
                    KValueParam(NES("p4"), KTypeRef.CHAR, hasDefault = true),
                    KValueParam(NES("x4"), KTypeRef.STRING),
                    KValueParam(NES("p5"), KTypeRef.FLOAT, hasDefault = true),
                    KValueParam(NES("x5"), KTypeRef.STRING),
                    KValueParam(NES("p6"), KTypeRef.DOUBLE, hasDefault = true),
                    KValueParam(NES("x6"), KTypeRef.STRING),
                    KValueParam(NES("p7"), KTypeRef.LONG, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("wide") }
        assertEquals(8, overloads.size, "over budget: only the suffix drop plus the six singletons may be emitted")
        overloads.mapNotNull { (it.synthesis as? Scala3DefaultForward)?.mask }.forEach { mask ->
            assertEquals(1, Integer.bitCount(mask), "every synthesized mask must be a single bit over budget: $mask")
        }
    }

    @Test
    fun `a signature exactly at the subset budget gets the full power set`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("atBudget"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("p1"), KTypeRef.BOOLEAN, hasDefault = true),
                    KValueParam(NES("x1"), KTypeRef.STRING),
                    KValueParam(NES("p2"), KTypeRef.BYTE, hasDefault = true),
                    KValueParam(NES("x2"), KTypeRef.STRING),
                    KValueParam(NES("p3"), KTypeRef.SHORT, hasDefault = true),
                    KValueParam(NES("x3"), KTypeRef.STRING),
                    KValueParam(NES("p4"), KTypeRef.CHAR, hasDefault = true),
                    KValueParam(NES("x4"), KTypeRef.STRING),
                    KValueParam(NES("p5"), KTypeRef.FLOAT, hasDefault = true),
                    KValueParam(NES("x5"), KTypeRef.STRING),
                    KValueParam(NES("p6"), KTypeRef.DOUBLE, hasDefault = true),
                    KValueParam(NES("x6"), KTypeRef.STRING),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("atBudget") }
        assertEquals(
            64,
            overloads.size,
            "at budget: the full power set of the six non-trailing defaults must be emitted",
        )
        val masks = overloads.mapNotNull { (it.synthesis as? Scala3DefaultForward)?.mask }.toSet()
        assertEquals(63, masks.size, "every non-empty subset mask must be distinct")
    }

    @Test
    fun `an erased-signature collision refuses that overload with a located DEFAULT_ARGUMENT diagnostic`() {
        // fun clash(a: Int, b: Int = 1, c: Int, d: Int = 2): trailing run is 1 (d), so the drop-d suffix
        // [a,b,c] and the drop-b single [a,c,d] both erase to (III) -- first-seen (drop-d) wins and
        // drop-b is refused. The NEW drop-b-and-d combo [a,c] erases to (II), distinct from both, so it
        // survives alongside the suffix sibling (the same "single non-trailing default plus a trailing
        // suffix" shape the mixed-JVM-type test above pins without a collision).
        val result = mapHolder(
            KFunctionDecl(
                NES("clash"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT),
                    KValueParam(NES("d"), KTypeRef.INT, hasDefault = true),
                ],
                location = KSourceLocation(NES("Clash.kt"), 3),
            ),
            holderName = "Clash",
        )

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Clash.clash"), "render was: $rendered")
        assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), "render was: $rendered")
        assertTrue(rendered.contains("Clash.kt:3"), "render was: $rendered")

        val overloads = result.methods().filter { it.name == NES("clash") }
        assertEquals(
            [["a", "b", "c", "d"], ["a", "b", "c"], ["a", "c"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c"] }
        assertEquals(10, (dropBoth.synthesis as? Scala3DefaultForward)?.mask)
    }

    @Test
    fun `class-member extension functions still get no overload at all`() {
        // Pins the still-excluded sub-case: a class-member extension function (mapHolder's own
        // jvmOwnerIsStatic = false shape), not the top-level/file-facade shape the test below covers. The
        // gate is `receiverParam == null || jvmOwnerIsStatic`; for this shape both operands are false, so
        // it stays excluded.
        val result = mapHolder(
            KFunctionDecl(
                NES("ext"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT),
                ],
                extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(1, result.methods().count { it.name == NES("ext") })
    }

    @Test
    fun `an interface member with a default parameter gets a deferred full-arity def plus a concrete reduced-arity overload`() {
        val result = mapAbstractHolder(
            KFunctionDecl(
                NES("bar"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
                isAbstract = true,
            ),
            KInterface(),
            holderName = "Svc",
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("bar") }
        assertEquals(
            [["x"], []],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["x"] }
        assertTrue(full.isAbstract, "the full-arity def must stay deferred")
        assertEquals(null, (full.synthesis as? Scala3DefaultForward))
        val reduced = overloads.single { it.params.isEmpty() }
        assertTrue(!reduced.isAbstract, "the reduced-arity def must be concrete")
        assertEquals(1, (reduced.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["x"],
            (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `an abstract-class member with a default parameter behaves the same as an interface member`() {
        val result = mapAbstractHolder(
            KFunctionDecl(
                NES("baz"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
                isAbstract = true,
            ),
            KPlainClass(),
            holderName = "Base",
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("baz") }
        assertEquals(
            [["x"], []],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["x"] }
        assertTrue(full.isAbstract, "the full-arity def must stay deferred")
        assertEquals(null, (full.synthesis as? Scala3DefaultForward))
        val reduced = overloads.single { it.params.isEmpty() }
        assertTrue(!reduced.isAbstract, "the reduced-arity def must be concrete")
        assertEquals(1, (reduced.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["x"],
            (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `an abstract member with a context parameter still gets exactly one def`() {
        val result = mapAbstractHolder(
            KFunctionDecl(
                NES("ctxDefault"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
                contextParameters = [KValueParam(NES("ctx"), MARKER_REF)],
                isAbstract = true,
            ),
            KInterface(),
            holderName = "CtxSvc",
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(1, result.methods().count { it.name == NES("ctxDefault") })
    }

    @Test
    fun `a top-level extension function with a trailing default parameter synthesizes a reduced-arity overload`() {
        // fun Box.describe(prefix: String, marker: Marker = Marker.INSTANCE): String -- a top-level/
        // file-facade extension function (jvmOwnerIsStatic = true at mapFile's own top-level-function call
        // site), which does get the reduced-arity overload.
        val result = mapFileTopLevel(
            KFunctionDecl(
                NES("describe"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("prefix"), KTypeRef.STRING),
                    KValueParam(NES("marker"), MARKER_REF, hasDefault = true),
                ],
                extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.facadeMethods().filter { it.name == NES("describe") }
        assertEquals(
            [["prefix", "marker"], ["prefix"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val reduced = overloads.single { it.params.map { p -> p.name.toString() } == ["prefix"] }
        assertEquals(2, (reduced.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["marker"],
            (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `a defaulted block after a defaulted leading parameter gets an overload keeping only the block`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("tag"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("block"), FUNCTION1_REF, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("tag") }
        // Kotlin's trailing-lambda call passes a positional prefix plus the block.
        assertEquals(
            [["classes", "block"], ["classes"], [], ["block"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        assertEquals(1, (blockOnly.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["classes"],
            (blockOnly.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `a longer defaulted run keeps the block after every positional prefix`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("build"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("prefix"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("block"), FUNCTION1_REF, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("build") }
        assertEquals(
            [
                ["prefix", "count", "block"],
                ["prefix", "count"],
                ["prefix"],
                [],
                ["prefix", "block"],
                ["block"],
            ],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val prefixBlock = overloads.single { it.params.map { p -> p.name.toString() } == ["prefix", "block"] }
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        assertEquals(2, (prefixBlock.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["count"],
            (prefixBlock.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
        assertEquals(3, (blockOnly.synthesis as? Scala3DefaultForward)?.mask)
        assertEquals(
            ["prefix", "count"],
            (blockOnly.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `a required leading parameter stays in every trailing-block overload`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("f"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("x"), KTypeRef.INT),
                    KValueParam(NES("classes"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("block"), FUNCTION0_REF, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("f") }
        assertEquals(
            [["x", "classes", "block"], ["x", "classes"], ["x"], ["x", "block"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        val xBlock = overloads.single { it.params.map { p -> p.name.toString() } == ["x", "block"] }
        assertEquals(2, (xBlock.synthesis as? Scala3DefaultForward)?.mask)
        assertTrue(
            overloads.none { it.params.map { p -> p.name.toString() } == ["block"] },
            "a required leading parameter can never be dropped from the trailing-block overload",
        )
    }

    @Test
    fun `a top-level extension with a defaulted block gets the block-only overload with its receiver kept`() {
        val result = mapFileTopLevel(
            KFunctionDecl(
                NES("tag"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("classes"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("block"), FUNCTION1_REF, hasDefault = true),
                ],
                extensionReceiver = KValueParam(NES("self"), MARKER_REF),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.facadeMethods().filter { it.name == NES("tag") }
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        assertTrue(blockOnly.receiverParam != null, "the receiver must survive the trailing-block overload")
        assertEquals(1, (blockOnly.synthesis as? Scala3DefaultForward)?.mask)
    }

    @Test
    fun `a same-erasure trailing-block candidate is dropped silently`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("g"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("onError"), FUNCTION1_REF, hasDefault = true),
                    KValueParam(NES("block"), FUNCTION1_REF, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("g") }
        assertEquals(
            [["onError", "block"], ["onError"], []],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertTrue(
            result.unsupported.none { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT },
            // The [block]-only candidate erases the same as the already-present [onError] single-drop sibling.
            "a same-erasure trailing-block candidate must be dropped with no new diagnostic: ${result.unsupported}",
        )
    }

    @Test
    fun `a lone defaulted block keeps today's overload set`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("h"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("x"), KTypeRef.INT),
                    KValueParam(NES("block"), FUNCTION0_REF, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("h") }
        assertEquals(
            [["x", "block"], ["x"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
    }

    @Test
    fun `a non-function last parameter gets no trailing-block overload`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("k"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("c"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.methods().filter { it.name == NES("k") }
        assertEquals(
            [["a", "b", "c"], ["a", "b"], ["a"]],
            overloads.map { m -> m.params.map { it.name.toString() } },
        )
        assertTrue(
            overloads.none {
                (it.synthesis as? Scala3DefaultForward)?.mask == 2
            },
            "no trailing-block overload may be synthesized",
        )
    }

    @Test
    fun `a declared overload wins over a synthesized one with the same erasure regardless of declaration order`() {
        // The suffix sibling run(label) is synthesized from a defaulted trailing parameter and declared
        // textually before the real run(other), which happens to erase to the identical JVM signature.
        val result = mapHolderWithFunctions(
            [
                KFunctionDecl(
                    NES("run"),
                    KTypeRef.STRING,
                    valueParameters = [
                        KValueParam(NES("label"), KTypeRef.STRING),
                        KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                    ],
                ),
                KFunctionDecl(
                    NES("run"),
                    KTypeRef.STRING,
                    valueParameters = [KValueParam(NES("other"), KTypeRef.STRING)],
                ),
            ],
        )
        val sameErasure = result
            .methods()
            .filter { it.name == NES("run") && it.jvmOverloadKey == NES("run(Ljava/lang/String;)") }
        assertEquals(1, sameErasure.size, "exactly one run def must erase to (String): $sameErasure")
        val survivor = sameErasure.single()
        assertEquals(["other"], survivor.params.map { it.name.toString() })
        assertEquals(null, (survivor.synthesis as? Scala3DefaultForward))
        val refusals = result.unsupported.filter { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        assertEquals(
            1,
            refusals.size,
            "the synthesized run(label) overload must be refused, not kept beside the declared one",
        )
        assertTrue(
            refusals.single().render().contains("kettle.sample.Holder.run"),
            "render was: ${refusals.single().render()}",
        )

        // Same precedence, trailing-block shape: run2(label = default, block = default) synthesizes a
        // block-only candidate that erases the same as the real run2(block) declared after it.
        val result2 = mapHolderWithFunctions(
            [
                KFunctionDecl(
                    NES("run2"),
                    KTypeRef.STRING,
                    valueParameters = [
                        KValueParam(NES("label"), KTypeRef.STRING, hasDefault = true),
                        KValueParam(NES("block"), FUNCTION0_REF, hasDefault = true),
                    ],
                ),
                KFunctionDecl(
                    NES("run2"),
                    KTypeRef.STRING,
                    valueParameters = [KValueParam(NES("block"), FUNCTION0_REF)],
                ),
            ],
        )
        val sameErasure2 = result2
            .methods()
            .filter { it.name == NES("run2") && it.jvmOverloadKey == NES("run2(Lkotlin/jvm/functions/Function0;)") }
        assertEquals(1, sameErasure2.size, "exactly one run2 def must erase to (Function0): $sameErasure2")
        assertEquals(
            null,
            (sameErasure2.single().synthesis as? Scala3DefaultForward),
            "the declared run2(block) must be the survivor",
        )
    }
}
