package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = Name("kettle.sample")
private val FUNCTION1_REF = KTypeRef(Name("kotlin"), Name("Function1"), typeArguments = [KTypeRef.STRING, KTypeRef.UNIT])

/**
 * Mapper-level coverage only: hand-built [KModule] fixtures run straight through [KotlinToScala3Mapper],
 * no TASTY bytes and no scalac. Pins the primary-constructor overload set the mapper produces
 * (trailing-suffix drops, a single non-trailing drop, the no-op class with no defaulted constructor
 * parameter), the mandatory erased-signature collision guard shared with default-argument overloads, and
 * the secondary-constructor refusal scoped exactly to a defaulted secondary constructor.
 */
class ConstructorDefaultMappingTest {
    private fun mapModule(decl: KClassDecl): MappedModule {
        val file = KFileDecl(PKG, Name("${decl.simpleName}.kt"), classes = [decl])
        return KModule([file]).mapped()
    }

    private fun MappedModule.classDef(): Scala3ClassDef = units.single().unit.classDef!!

    private fun MappedModule.ctorOverloads(): List<Scala3DefDef> = classDef().methods.filter {
        it.name ==
            Name("<init>")
    }

    @Test
    fun `a trailing defaulted primary-constructor parameter produces one reduced-arity init overload`() {
        // class Sized(val w: Int, val h: Int = 5)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Sized"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("w"), KTypeRef.INT),
                KValueParam(Name("h"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(
            listOf("w", "h"),
            result.classDef().ctorParams.map {
                it.name.toString()
            },
            "the primary constructor is UNCHANGED",
        )

        val overloads = result.ctorOverloads()
        assertEquals(1, overloads.size, "expected exactly one <init> overload, got: $overloads")
        assertEquals(listOf("w"), overloads.single().params.map { it.name.toString() })
        assertEquals(2, (overloads.single().synthesis as? Scala3DefaultForward)?.mask)
    }

    @Test
    fun `two trailing defaults produce two overloads`() {
        // class Two(val a: Int, val b: Int = 1, val c: Int = 2)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Two"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(Name("c"), KTypeRef.INT, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(
            listOf(["a", "b"], ["a"]),
            overloads.map { it.params.map { p -> p.name.toString() } },
        )
        assertEquals(listOf(4, 6), overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
    }

    @Test
    fun `a non-trailing defaulted constructor parameter produces its own single-drop overload`() {
        // class Middle(val a: Int, val b: Int = 1, val c: Int)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Middle"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(Name("c"), KTypeRef.INT),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(1, overloads.size, "expected exactly one <init> overload, got: $overloads")
        assertEquals(listOf("a", "c"), overloads.single().params.map { it.name.toString() })
        assertEquals(2, (overloads.single().synthesis as? Scala3DefaultForward)?.mask)
    }

    @Test
    fun `two non-trailing defaulted constructor parameters produce every non-empty subset`() {
        // b: Boolean, c: String, d: Double, e: Long -- four genuinely different JVM types, so no two
        // overloads can collide on erasure.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Multi"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(Name("c"), KTypeRef.STRING),
                KValueParam(Name("d"), KTypeRef.DOUBLE, hasDefault = true),
                KValueParam(Name("e"), KTypeRef.LONG),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(
            listOf(["a", "c", "d", "e"], ["a", "b", "c", "e"], ["a", "c", "e"]),
            overloads.map { it.params.map { p -> p.name.toString() } },
        )
        assertEquals(listOf(2, 8, 10), overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
        val dropBoth = overloads.single { it.params.map { p -> p.name.toString() } == ["a", "c", "e"] }
        assertEquals(
            listOf("b", "d"),
            (dropBoth.synthesis as? Scala3DefaultForward)?.droppedParams?.map { it.name.toString() },
        )
    }

    @Test
    fun `a non-trailing constructor default combines with a trailing-suffix drop`() {
        // b: Boolean is distinct from a: Int, c: String, and d: Double, so every drop combination erases
        // distinctly.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Tail"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.BOOLEAN, hasDefault = true),
                KValueParam(Name("c"), KTypeRef.STRING),
                KValueParam(Name("d"), KTypeRef.DOUBLE, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(
            listOf(["a", "b", "c"], ["a", "c", "d"], ["a", "c"]),
            overloads.map { it.params.map { p -> p.name.toString() } },
        )
        assertEquals(listOf(8, 2, 10), overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
    }

    @Test
    fun `a class with no defaulted constructor parameter produces NO init overload`() {
        // class Plain(val a: Int, val b: Int) -- the regression tripwire that guarantees every existing
        // emitted class is byte-identical.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Plain"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.INT),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertTrue(
            result.classDef().methods.none { it.name == Name("<init>") },
            "no <init> overload may be synthesized",
        )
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
            simpleName = Name("Clash"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("a"), KTypeRef.INT),
                KValueParam(Name("b"), KTypeRef.INT, hasDefault = true),
                KValueParam(Name("c"), KTypeRef.INT),
                KValueParam(Name("d"), KTypeRef.INT, hasDefault = true),
            ],
            location = KSourceLocation(Name("Clash.kt"), 3),
        )
        val result = mapModule(decl)

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Clash"), "render was: $rendered")
        assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), "render was: $rendered")

        val overloads = result.ctorOverloads()
        assertEquals(
            listOf(["a", "b", "c"], ["a", "c"]),
            overloads.map { it.params.map { p -> p.name.toString() } },
            "exactly the suffix sibling and the new non-colliding combo must survive the collision",
        )
        assertEquals(listOf(8, 10), overloads.map { (it.synthesis as? Scala3DefaultForward)?.mask })
    }

    @Test
    fun `a secondary constructor WITH a default is refused, one WITHOUT a default is silent`() {
        val withDefault = KClassDecl(
            packageName = PKG,
            simpleName = Name("Labeled"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("tag"), KTypeRef.STRING),
                KValueParam(Name("count"), KTypeRef.INT),
            ],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(Name("tag"), KTypeRef.STRING),
                        KValueParam(Name("count"), KTypeRef.INT, hasDefault = true),
                        KValueParam(Name("extra"), KTypeRef.BOOLEAN),
                    ],
                    location = KSourceLocation(Name("Labeled.kt"), 5),
                ),
            ],
        )
        val labeledResult = mapModule(withDefault)
        val refusal = labeledResult.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Labeled"), "render was: $rendered")
        assertTrue(rendered.contains("Labeled.kt:5"), "render was: $rendered")
        assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), "render was: $rendered")
        // The refusal is scoped to the secondary constructor only -- the module still compiles, and the
        // primary constructor's own overload set is untouched (Labeled's primary has no default at all).
        assertTrue(labeledResult.ctorOverloads().isEmpty())

        val withoutDefault = KClassDecl(
            packageName = PKG,
            simpleName = Name("Plain2"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(Name("tag"), KTypeRef.STRING)],
            secondaryConstructors = [
                KSecondaryConstructor(
                    params = [
                        KValueParam(Name("tag"), KTypeRef.STRING),
                        KValueParam(Name("extra"), KTypeRef.BOOLEAN),
                    ],
                    location = KSourceLocation(Name("Plain2.kt"), 5),
                ),
            ],
        )
        val plainResult = mapModule(withoutDefault)
        assertTrue(
            plainResult.unsupported.none { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT },
            "a secondary constructor without a default must keep today's silent, unrepresented behaviour: " +
                plainResult.diagnostics,
        )
    }

    @Test
    fun `a defaulted block constructor parameter gets no block-only init overload`() {
        // The trailing-block overload mechanism is function-path only; constructors keep today's set.
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Blocky"),
            shape = KPlainClass(),
            primaryConstructorParams = [
                KValueParam(Name("label"), KTypeRef.STRING, hasDefault = true),
                KValueParam(Name("init"), FUNCTION1_REF, hasDefault = true),
            ],
        )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertTrue(
            overloads.none { it.params.map { p -> p.name.toString() } == ["init"] },
            "no block-only init overload may be synthesized",
        )
        assertEquals(
            listOf(["label"], []),
            overloads.map { it.params.map { p -> p.name.toString() } },
        )
    }
}
