package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3CtorDefaultApply
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.testing.shouldHaveRefusals
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val FUNCTION1_REF =
    KTypeRef(NES("kotlin"), NES("Function1"), typeArguments = [KTypeRef.STRING, KTypeRef.UNIT])

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac. Pins the primary-constructor overload set the mapper produces
 * (trailing-suffix drops, a single non-trailing drop, the no-op class with no defaulted constructor
 * parameter), the mandatory erased-signature collision guard shared with default-argument overloads, and
 * the secondary-constructor overload set derived from a defaulted public secondary constructor.
 */
class ConstructorDefaultMappingTest {
    private fun mapModule(decl: KClassDecl): MappedModule {
        val file = KFileDecl(PKG, NES("${decl.simpleName}.kt"), classes = [decl])
        return KModule([file]).mapped()
    }

    private fun MappedModule.classDef(): Scala3ClassDef = units
        .single()
        .unit.classDef
        .shouldNotBeNull()

    private fun MappedModule.ctorOverloads(): List<Scala3DefDef> = classDef().methods.filter {
        it.name == NES("<init>")
    }

    @Test
    fun `a trailing defaulted primary-constructor parameter produces one reduced-arity init overload`() {
        // class Sized(val w: Int, val h: Int = 5)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Sized"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("w"), KTypeRef.INT),
                KValueParam(NES("h"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        result.classDef().ctorParams.map {
            it.name.toString()
        } shouldEqual ["w", "h"]

        val overloads = result.ctorOverloads()
        withClue("expected exactly one <init> overload, got: $overloads") {
            overloads shouldHaveSize 1
        }
        overloads.single().params.map { it.name.toString() } shouldEqual ["w"]
        (overloads.single().synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
    }

    @Test
    fun `two trailing defaults produce two overloads`() {
        // class Two(val a: Int, val b: Int = 1, val c: Int = 2)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Two"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        val overloads = result.ctorOverloads()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual [["a", "b"], ["a"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [4, 6]
    }

    @Test
    fun `a non-trailing defaulted constructor parameter produces its own single-drop overload`() {
        // class Middle(val a: Int, val b: Int = 1, val c: Int)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Middle"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.INT),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        val overloads = result.ctorOverloads()
        withClue("expected exactly one <init> overload, got: $overloads") {
            overloads shouldHaveSize 1
        }
        overloads.single().params.map { it.name.toString() } shouldEqual ["a", "c"]
        (overloads.single().synthesis as? Scala3DefaultForward)?.mask shouldEqual 2
    }

    @Test
    fun `two non-trailing defaulted constructor parameters produce every non-empty subset`() {
        // b: Boolean, c: String, d: Double, e: Long -- four genuinely different JVM types, so no two
        // overloads can collide on erasure.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Multi"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.STRING),
                KValueParam(NES("d"), KTypeRef.DOUBLE, hasDefault = true),
                KValueParam(NES("e"), KTypeRef.LONG),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        val overloads = result.ctorOverloads()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual
            [["a", "b", "c", "e"], ["a", "c", "d", "e"], ["a", "c", "e"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [8, 2, 10]
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c", "e"] }
        (dropBoth.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() } shouldEqual ["b", "d"]
    }

    @Test
    fun `a non-trailing constructor default combines with a trailing-suffix drop`() {
        // b: Boolean is distinct from a: Int, c: String, and d: Double, so every drop combination erases
        // distinctly.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Tail"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.STRING),
                KValueParam(NES("d"), KTypeRef.DOUBLE, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        val overloads = result.ctorOverloads()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual
            [["a", "b", "c"], ["a", "c", "d"], ["a", "c"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [8, 2, 10]
    }

    @Test
    fun `a class with no defaulted constructor parameter produces NO init overload`() {
        // class Plain(val a: Int, val b: Int) -- the regression tripwire that guarantees every existing
        // emitted class is byte-identical.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Plain"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.INT),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        result
            .classDef()
            .methods
            .filter { it.name == NES("<init>") }
            .shouldBeEmpty()
    }

    @Test
    fun `a value class with a defaulted primary-constructor parameter produces NO init overload`() {
        // @JvmInline value class Cache<K, V>(val map: Map<K, V> = emptyMap()): its real constructor is the
        // static constructor-impl$default, there is no marker+mask <init> to forward to.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Cache"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = [KValueParam(NES("size"), KTypeRef.INT, hasDefault = true)],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        result.ctorOverloads().shouldBeEmpty()
    }

    @Test
    fun `a colliding constructor overload is refused with a located DEFAULT_ARGUMENT diagnostic`() {
        // class Clash(val a: Int, val b: Int = 1, val c: Int, val d: Int = 2): drop-d yields (III) and
        // drop-b yields (III) too -- first-seen (drop-d, from the trailing run) wins and drop-b is
        // refused. The NEW drop-b-and-d combo [a,c] erases to (II), distinct from both, so it survives
        // alongside the suffix sibling -- the same shape the function-path mixed-JVM-type test pins
        // without a collision.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Clash"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.INT),
                KValueParam(NES("d"), KTypeRef.INT, hasDefault = true),
            ],
            location = KSourceLocation(NES("Clash.kt"), 3),
        )
        val result = mapModule(decl)

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        rendered shouldContain "kettle.sample.Clash"
        rendered shouldContain "[default argument]"

        val overloads = result.ctorOverloads()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual [["a", "b", "c"], ["a", "c"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [8, 10]
    }

    @Test
    fun `a secondary constructor WITH a default derives itself plus one reduced overload per omission`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Labeled"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("tag"), KTypeRef.STRING),
                KValueParam(NES("count"), KTypeRef.INT),
            ],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(NES("tag"), KTypeRef.STRING),
                        KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                        KValueParam(NES("extra"), KTypeRef.BOOLEAN),
                    ],
                    location = KSourceLocation(NES("Labeled.kt"), 5),
                ),
            ],
        )
        val result = mapModule(decl)

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        val overloads = result.ctorOverloads()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual
            [["tag", "count", "extra"], ["tag", "extra"]]
        overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask } shouldEqual [null, 2]
    }

    @Test
    fun `a secondary constructor WITHOUT a default derives as an own init and stays silent`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Plain2"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("tag"), KTypeRef.STRING)],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(NES("tag"), KTypeRef.STRING),
                        KValueParam(NES("extra"), KTypeRef.BOOLEAN),
                    ],
                    location = KSourceLocation(NES("Plain2.kt"), 5),
                ),
            ],
        )
        val result = mapModule(decl)
        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        val ctors = result.ctorOverloads()
        ctors.single().params.map { it.name } shouldEqual [NES("tag"), NES("extra")]
        ctors.single().synthesis shouldEqual null
    }

    @Test
    fun `a defaulted secondary constructor's omission is marked as targeting the secondary constructor`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mixed"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("n"), KTypeRef.INT, hasDefault = true)],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(NES("tag"), KTypeRef.STRING),
                        KValueParam(NES("extra"), KTypeRef.BOOLEAN, hasDefault = true),
                    ],
                    location = KSourceLocation(NES("Mixed.kt"), 5),
                ),
            ],
        )
        val forwards = mapModule(decl).ctorOverloads().mapNotNull { it.synthesis as? Scala3DefaultForward }
        forwards.map { it.targetsSecondaryConstructor } shouldEqual [false, true]
    }

    @Test
    fun `a secondary-constructor omission that erases like the primary constructor is dropped silently`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Folded"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("a"), KTypeRef.INT)],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(NES("a"), KTypeRef.INT),
                        KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    ],
                    location = KSourceLocation(NES("Folded.kt"), 4),
                ),
            ],
        )
        val result = mapModule(decl)

        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        result.ctorOverloads().map { it.params.map { p -> p.name.toString() } } shouldEqual [["a", "b"]]
    }

    @Test
    fun `a non-public secondary constructor with a default derives nothing and is silent`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("a"), KTypeRef.INT)],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(NES("a"), KTypeRef.INT),
                        KValueParam(NES("b"), KTypeRef.INT, hasDefault = true),
                    ],
                    visibility = KVisibility.PRIVATE,
                    location = KSourceLocation(NES("Hidden.kt"), 4),
                ),
            ],
        )
        val result = mapModule(decl)
        result.unsupported.shouldHaveRefusals(UnsupportedConstruct.DEFAULT_ARGUMENT, 0)
        result.ctorOverloads().shouldBeEmpty()
    }

    @Test
    fun `a defaulted block constructor parameter gets no block-only init overload`() {
        // The trailing-block overload mechanism is function-path only; constructors keep today's set.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Blocky"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(NES("label"), KTypeRef.STRING, hasDefault = true),
                KValueParam(NES("init"), FUNCTION1_REF, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        result.diagnostics.shouldBeEmpty()
        val overloads = result.ctorOverloads()
        overloads.filter { it.params.map { p -> p.name.toString() } == ["init"] }.shouldBeEmpty()
        overloads.map { it.params.map { p -> p.name.toString() } } shouldEqual [["label"], []]
    }

    private fun MappedModule.companionApplies(): List<Scala3DefDef> = units
        .single()
        .unit.objectDef
        .shouldNotBeNull()
        .methods
        .filter { it.name == NES("apply") }

    private fun dataClass(vararg params: KValueParam, secondary: List<KSecondaryConstructor> = []) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Point"),
        shape = KPlainClass(isData = true),
        primaryConstructorParams = params.toList(),
        secondaryConstructors = secondary,
    )

    @Test
    fun `a data class with a trailing default gets a reduced companion apply next to the full one`() {
        // data class Point(val x: Int, val y: Int = 2)
        val result = mapModule(
            dataClass(KValueParam(NES("x"), KTypeRef.INT), KValueParam(NES("y"), KTypeRef.INT, hasDefault = true)),
        )
        result.diagnostics.shouldBeEmpty()

        val applies = result.companionApplies()
        applies.map { it.params.map { p -> p.name.toString() } } shouldEqual [["x", "y"], ["x"]]
        applies.map { it.synthesis is Scala3CtorDefaultApply } shouldEqual [false, true]
        val reduced = applies.last()
        reduced.returnType shouldEqual applies.first().returnType
        (reduced.synthesis as Scala3CtorDefaultApply).forward.mask shouldEqual 2
    }

    @Test
    fun `a data class gets one reduced companion apply per reduced constructor overload`() {
        // data class Three(val a: Int, val b: Boolean = true, val c: String = "")
        val result = mapModule(
            dataClass(
                KValueParam(NES("a"), KTypeRef.INT),
                KValueParam(NES("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(NES("c"), KTypeRef.STRING, hasDefault = true),
            ),
        )
        result.diagnostics.shouldBeEmpty()

        result.companionApplies().map { it.params.map { p -> p.name.toString() } } shouldEqual
            [["a", "b", "c"], ["a", "b"], ["a"]]
        result.companionApplies().mapNotNull {
            (it.synthesis as? Scala3CtorDefaultApply)?.forward?.mask
        } shouldEqual [4, 6]
    }

    @Test
    fun `a data class without a defaulted parameter has only the full-arity companion apply`() {
        val result = mapModule(dataClass(KValueParam(NES("x"), KTypeRef.INT), KValueParam(NES("y"), KTypeRef.INT)))

        result.companionApplies().map { it.params.map { p -> p.name.toString() } } shouldEqual [["x", "y"]]
    }

    @Test
    fun `a reduced overload of a secondary constructor never becomes a companion apply`() {
        val result = mapModule(
            dataClass(
                KValueParam(NES("tag"), KTypeRef.STRING),
                KValueParam(NES("count"), KTypeRef.INT),
                secondary = [
                    KSecondaryConstructor(
                        params = [
                            KValueParam(NES("tag"), KTypeRef.STRING),
                            KValueParam(NES("count"), KTypeRef.INT, hasDefault = true),
                            KValueParam(NES("extra"), KTypeRef.BOOLEAN),
                        ],
                        location = KSourceLocation(NES("Point.kt"), 5),
                    ),
                ],
            ),
        )

        result.companionApplies().map { it.params.map { p -> p.name.toString() } } shouldEqual [["tag", "count"]]
    }
}
