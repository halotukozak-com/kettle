package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.testing.shouldHaveRefusals
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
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
        .unit.classDef
        .shouldNotBeNull()
        .methods
        .filterNot { it.synthesis is Scala3CurriedInline }

    // The top-level/file-facade sibling of mapHolder/methods above -- mirrors ExtensionMappingTest's own
    // topLevelFunctions helper shape.
    private fun mapFileTopLevel(fn: KFunctionDecl): MappedModule {
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = [fn])
        return KModule([file]).mapped()
    }

    private fun mapFileTopLevelFunctions(functions: List<KFunctionDecl>): MappedModule {
        val file = KFileDecl(PKG, NES("Ext.kt"), topLevelFunctions = functions)
        return KModule([file]).mapped()
    }

    private fun MappedModule.facadeMethods(): List<Scala3DefDef> = units
        .single()
        .unit.objectDef
        .shouldNotBeNull()
        .methods

    private fun contextual(
        name: String,
        context: List<KTypeRef>,
        params: List<KValueParam>,
    ) = KFunctionDecl(
        NES(name),
        KTypeRef.INT,
        valueParameters = params,
        contextParameters = context.mapIndexed { index, type -> KValueParam(NES("ctx$index"), type) },
    )

    @Test
    fun `a final contextual top-level function takes its using clause last on every overload`() {
        val result = mapFileTopLevel(
            contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)]),
        )
        result.diagnostics.shouldBeEmpty()
        val overloads = result.facadeMethods()
        overloads.map { it.params.size } shouldEqual [1, 0]
        overloads.forAll { it.usingLast.shouldBeTrue() }
    }

    @Test
    fun `a contextual function without defaults keeps its leading using clause`() {
        val result = mapFileTopLevel(contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT)]))
        result
            .facadeMethods()
            .single()
            .usingLast
            .shouldBeFalse()
    }

    @Test
    fun `a final contextual member of a class takes its using clause last on every overload`() {
        val result = mapHolder(
            contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)]),
        )
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods()
        overloads.map { it.params.size } shouldEqual [1, 0]
        overloads.forAll { it.usingLast.shouldBeTrue() }
    }

    @Test
    fun `a contextual overload without defaults follows the sibling that needs the using clause last`() {
        val result = mapFileTopLevelFunctions(
            [
                contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)]),
                contextual("f", [MARKER_REF], [KValueParam(NES("s"), KTypeRef.STRING)]),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val overloads = result.facadeMethods()
        overloads shouldHaveSize 3
        overloads.forAll { it.usingLast.shouldBeTrue() }
    }

    @Test
    fun `a contextual sibling that must keep the clause first drops the default overloads of the name`() {
        val result = mapFileTopLevelFunctions(
            [
                contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)]),
                contextual("f", [MARKER_REF], [KValueParam(NES("s"), KTypeRef.STRING)]).copy(isFinal = false),
            ],
        )
        result.diagnostics.single() shouldContain "keeps its `using` clause first"
        val overloads = result.facadeMethods()
        overloads shouldHaveSize 2
        overloads.forAll { it.usingLast.shouldBeFalse() }
    }

    @Test
    fun `a non-final contextual function keeps the leading clause and reports why`() {
        val result = mapFileTopLevel(
            contextual("f", [MARKER_REF], [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)])
                .copy(isFinal = false),
        )
        result.diagnostics.single() shouldContain "it is open or abstract"
        result
            .facadeMethods()
            .single()
            .usingLast
            .shouldBeFalse()
    }

    @Test
    fun `a contextual function whose mask does not fit one int keeps the leading clause`() {
        val params = (1..32).map { KValueParam(NES("p$it"), KTypeRef.INT, hasDefault = it == 32) }
        val result = mapFileTopLevel(contextual("f", [MARKER_REF], params))
        result.diagnostics.single() shouldContain "more than 32"
        result
            .facadeMethods()
            .single()
            .usingLast
            .shouldBeFalse()
    }

    @Test
    fun `using-last overloads that collide in Scala clause order drop the later one`() {
        val result = mapFileTopLevelFunctions(
            [
                contextual(
                    "f",
                    [KTypeRef.INT],
                    [
                        KValueParam(NES("x"), KTypeRef.STRING),
                        KValueParam(NES("y"), MARKER_REF, hasDefault = true),
                    ],
                ),
                contextual(
                    "f",
                    [KTypeRef.STRING, KTypeRef.INT],
                    [KValueParam(NES("z"), MARKER_REF, hasDefault = true)],
                ),
            ],
        )
        result.diagnostics shouldHaveSize 1
        result
            .facadeMethods()
            .filter { it.params.isEmpty() || it.params.map { p -> p.name } == [NES("x")] }
            .shouldHaveSize(1)
    }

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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("sum3") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["a", "b", "c"], ["a", "b"], ["a"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [null, 4, 6]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("middleDefault") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["a", "b", "c"], ["a", "c"]]
        val drop = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c"] }
        (drop.synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
        (drop.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["b"]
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
        result.methods().filter { (it.synthesis as? Scala3DefaultForward)?.mask == 2 }.shouldBeEmpty()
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("two") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [["a", "b", "c", "d"], ["a", "b", "d"], ["a", "c", "d"], ["a", "d"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [null, 4, 2, 6]
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "d"] }
        (dropBoth.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["b", "c"]
    }

    @Test
    fun `three non-trailing defaults produce every non-empty subset, fewest drops and latest drops first`() {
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("three") }
        val allNames = ["a", "b", "c", "d", "e", "f", "g"]
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [
                ["a", "b", "c", "d", "e", "f", "g"],
                ["a", "b", "c", "d", "e", "g"],
                ["a", "b", "c", "e", "f", "g"],
                ["a", "c", "d", "e", "f", "g"],
                ["a", "b", "c", "e", "g"],
                ["a", "c", "d", "e", "g"],
                ["a", "c", "e", "f", "g"],
                ["a", "c", "e", "g"],
            ]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [null, 32, 8, 2, 40, 34, 10, 42]
        overloads.filter { it.synthesis is Scala3DefaultForward }.forAll { overload ->
            val keptNames = overload.params.map { it.name.toString() }.toSet()
            val expectedDropped = allNames.filterNot { it in keptNames }
            (overload.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual
                expectedDropped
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("mixed") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [
                ["a", "b", "c", "d", "e"],
                ["a", "b", "c", "d"],
                ["a", "b", "c"],
                ["a", "c", "d", "e"],
                ["a", "c", "d"],
                ["a", "c"],
            ]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [null, 16, 24, 2, 18, 26]
    }

    @Test
    fun `a multi-drop sibling keeps its kotlin Result bridge index on the same parameter`() {
        // a, b, c, e each a different JVM type from r (and each other), isolating the bridge reindex from
        // any unrelated erasure collision.
        val resultRef = KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [KTypeRef.INT], isValueClass = true)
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.facadeMethods().filter { it.name == NES("bridged") }
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "b", "c", "r", "e"] }
        full.directBridgeParamIndices shouldEqual setOf(3)
        overloads.forAll { (val params, val directBridgeParamIndices) ->
            directBridgeParamIndices.map { params[it].name.toString() } shouldEqual ["r"]
        }
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "r", "e"] }
        dropBoth.directBridgeParamIndices shouldEqual setOf(1)
    }

    @Test
    fun `a new subset overload with the call shape of a declared overload is dropped silently, every other sibling survives`() {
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

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)

        val overloads = result.methods().filter { it.name == NES("pick") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [["x", "y"], ["a", "b", "c", "d"], ["a", "b", "d"], ["a", "c", "d"]]
        overloads.filter { it.params.map { p -> p.name.toString() } == ["a", "d"] }.shouldBeEmpty()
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("wide") }
        overloads shouldHaveSize 8
        overloads.mapNotNull { (it.synthesis as? Scala3DefaultForward)?.mask }.forAll { mask ->
            Integer.bitCount(mask) shouldEqual 1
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("atBudget") }
        overloads shouldHaveSize 64
        val masks = overloads.mapNotNull { (it.synthesis as? Scala3DefaultForward)?.mask }.toSet()
        masks shouldHaveSize 63
    }

    @Test
    fun `two omissions of one function that a declared sibling covers are not refused`() {
        val sibling = KFunctionDecl(
            NES("basic"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("name"), KTypeRef.STRING, hasDefault = true),
                KValueParam(NES("flag"), KTypeRef.BOOLEAN),
            ],
        )
        val twoDefaults = KFunctionDecl(
            NES("basic"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("name"), KTypeRef.STRING, hasDefault = true),
                KValueParam(NES("description"), KTypeRef.STRING, hasDefault = true),
                KValueParam(NES("flag"), KTypeRef.BOOLEAN),
            ],
            location = KSourceLocation(NES("Basic.kt"), 4),
        )

        val result = mapHolderWithFunctions([sibling, twoDefaults])

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
    }

    @Test
    fun `two omissions of one function that nothing declared covers refuse the second`() {
        val result = mapHolder(
            KFunctionDecl(
                NES("basic"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("name"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("description"), KTypeRef.STRING, hasDefault = true),
                    KValueParam(NES("flag"), KTypeRef.BOOLEAN),
                ],
                location = KSourceLocation(NES("Basic.kt"), 4),
            ),
        )

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 1)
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
        rendered shouldContain "kettle.sample.Clash.clash"
        rendered shouldContain "[default argument]"
        rendered shouldContain "Clash.kt:3"

        val overloads = result.methods().filter { it.name == NES("clash") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [["a", "b", "c", "d"], ["a", "b", "c"], ["a", "c"]]
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c"] }
        (dropBoth.synthesis as? Scala3DefaultForward)?.mask shouldEqual 10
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
        result.diagnostics.shouldBeEmpty()
        result.methods().count { it.name == NES("ext") } shouldEqual 1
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("bar") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["x"], []]
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["x"] }
        full.isAbstract.shouldBeTrue()
        (full.synthesis as? Scala3DefaultForward).shouldBeNull()
        val reduced = overloads.single { it.params.isEmpty() }
        reduced.isAbstract.shouldBeFalse()
        (reduced.synthesis as? Scala3DefaultForward)?.mask shouldEqual 1
        (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["x"]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("baz") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["x"], []]
        val full = overloads.single { it.params.map { p -> p.name.toString() } == ["x"] }
        full.isAbstract.shouldBeTrue()
        (full.synthesis as? Scala3DefaultForward).shouldBeNull()
        val reduced = overloads.single { it.params.isEmpty() }
        reduced.isAbstract.shouldBeFalse()
        (reduced.synthesis as? Scala3DefaultForward)?.mask shouldEqual 1
        (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["x"]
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
        result.diagnostics.single() shouldContain "defaulted parameters must be supplied explicitly"
        result.methods().count { it.name == NES("ctxDefault") } shouldEqual 1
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.facadeMethods().filter { it.name == NES("describe") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["prefix", "marker"], ["prefix"]]
        val reduced = overloads.single { it.params.map { p -> p.name.toString() } == ["prefix"] }
        (reduced.synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
        (reduced.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["marker"]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("tag") }
        // Kotlin's trailing-lambda call passes a positional prefix plus the block.
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [["classes", "block"], ["classes"], [], ["block"]]
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        (blockOnly.synthesis as? Scala3DefaultForward)?.mask shouldEqual 1
        (blockOnly.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual
            ["classes"]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("build") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [
                ["prefix", "count", "block"],
                ["prefix", "count"],
                ["prefix"],
                [],
                ["prefix", "block"],
                ["block"],
            ]
        val prefixBlock = overloads.single { it.params.map { p -> p.name.toString() } == ["prefix", "block"] }
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        (prefixBlock.synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
        (prefixBlock.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual
            ["count"]
        (blockOnly.synthesis as? Scala3DefaultForward)?.mask shouldEqual 3
        (blockOnly.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual
            ["prefix", "count"]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("f") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual
            [["x", "classes", "block"], ["x", "classes"], ["x"], ["x", "block"]]
        val xBlock = overloads.single { it.params.map { p -> p.name.toString() } == ["x", "block"] }
        (xBlock.synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
        overloads.filter { it.params.map { p -> p.name.toString() } == ["block"] }.shouldBeEmpty()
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.facadeMethods().filter { it.name == NES("tag") }
        val blockOnly = overloads.single { it.params.map { p -> p.name.toString() } == ["block"] }
        blockOnly.receiverParam.shouldNotBeNull()
        (blockOnly.synthesis as? Scala3DefaultForward)?.mask shouldEqual 1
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("g") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["onError", "block"], ["onError"], []]
        // The [block]-only candidate erases the same as the already-present [onError] single-drop sibling.
        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("h") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["x", "block"], ["x"]]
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
        result.diagnostics.shouldBeEmpty()
        val overloads = result.methods().filter { it.name == NES("k") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["a", "b", "c"], ["a", "b"], ["a"]]
        overloads
            .filter {
                (it.synthesis as? Scala3DefaultForward)?.mask == 2
            }.shouldBeEmpty()
    }

    @Test
    fun `a declared overload wins over a synthesized one with the same erasure regardless of declaration order`() {
        // The suffix sibling run(label) is synthesized from a defaulted trailing parameter and declared
        // textually before the real run(other), which has the identical JVM signature and the same Scala
        // parameter types: the declared one is the call, so the sibling is dropped without a diagnostic.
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
        withClue("exactly one run def must erase to (String): $sameErasure") {
            sameErasure shouldHaveSize 1
        }
        val survivor = sameErasure.single()
        survivor.params.map { it.name.toString() } shouldEqual ["other"]
        (survivor.synthesis as? Scala3DefaultForward).shouldBeNull()
        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)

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
        withClue("exactly one run2 def must erase to (Function0): $sameErasure2") {
            sameErasure2 shouldHaveSize 1
        }
        (sameErasure2.single().synthesis as? Scala3DefaultForward).shouldBeNull()
    }

    @Test
    fun `a facade overload pair where the omitted-parameter call is the declared overload derives without a refusal`() {
        // race(fa, fb) next to race(ctx = default, fa, fb): two different top-level functions of one file
        // facade, with differently named type parameters. Omitting ctx is the declared overload's own call.
        val declared = KFunctionDecl(
            NES("race"),
            KTypeRef.STRING,
            typeParameters = [KTypeParam(NES("A")), KTypeParam(NES("B"))],
            valueParameters = [
                KValueParam(NES("fa"), KTypeRef.typeParameter(NES("A"))),
                KValueParam(NES("fb"), KTypeRef.typeParameter(NES("B"))),
            ],
        )
        val withDefault = KFunctionDecl(
            NES("race"),
            KTypeRef.STRING,
            typeParameters = [KTypeParam(NES("X")), KTypeParam(NES("Y"))],
            valueParameters = [
                KValueParam(NES("ctx"), KTypeRef.LONG, hasDefault = true),
                KValueParam(NES("fa"), KTypeRef.typeParameter(NES("X"))),
                KValueParam(NES("fb"), KTypeRef.typeParameter(NES("Y"))),
            ],
            location = KSourceLocation(NES("Race.kt"), 9),
        )
        val sibling = KFunctionDecl(
            NES("other"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("n"), KTypeRef.INT)],
        )
        val result = mapFileTopLevelFunctions([declared, withDefault, sibling])

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        val overloads = result.facadeMethods().filter { it.name == NES("race") }
        overloads.map { m -> m.params.map { it.name.toString() } } shouldEqual [["fa", "fb"], ["ctx", "fa", "fb"]]
        overloads.forAll { it.synthesis.shouldBeNull() }
        result.facadeMethods().map { it.name.toString() } shouldEqual ["race", "race", "other"]
    }

    @Test
    fun `an erasure-equal declared overload with different Scala parameter types keeps the synthesized one under a target name`() {
        // pick[T](x: T, n: Int) erases to (Object, int), the same as the call that omits ctx from
        // pick(ctx = default, x: Any, n: Int), but T and Any are different Scala types.
        val declared = KFunctionDecl(
            NES("pick"),
            KTypeRef.STRING,
            typeParameters = [KTypeParam(NES("T"))],
            valueParameters = [
                KValueParam(NES("x"), KTypeRef.typeParameter(NES("T"))),
                KValueParam(NES("n"), KTypeRef.INT),
            ],
        )
        val withDefault = KFunctionDecl(
            NES("pick"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("ctx"), KTypeRef.LONG, hasDefault = true),
                KValueParam(NES("x"), KTypeRef.ANY),
                KValueParam(NES("n"), KTypeRef.INT),
            ],
            location = KSourceLocation(NES("Pick.kt"), 4),
        )
        val result = mapFileTopLevelFunctions([declared, withDefault])

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        val methods = result.facadeMethods()
        methods.map { m -> m.params.map { it.name.toString() } } shouldEqual [["x", "n"], ["ctx", "x", "n"], ["x", "n"]]
        methods.map { it.targetName?.toString() } shouldEqual [null, null, "pick\$omit\$1"]
    }
}
