package dev.kettle.mapper

// DEFARG-03, aux ctor route: methods-list; secondary ctor scope: refuse (14-DEFARG-VERDICT.md)

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSecondaryConstructor
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")

/**
 * DEFARG-03 coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes and no scalac. Pins the primary-constructor overload set the
 * mapper produces (trailing-suffix drops, a single non-trailing drop, the no-op class with no defaulted
 * constructor parameter), the mandatory erased-signature collision guard reused from DEFARG-02, and the
 * secondary-constructor refusal scoped exactly to a defaulted secondary constructor
 * (`14-DEFARG-VERDICT.md`'s `secondary ctor scope: refuse`).
 */
class ConstructorDefaultMappingTest {
    private fun mapModule(decl: KClassDecl): MappedModule {
        val file = KFileDecl(PKG, "${decl.simpleName}.kt", classes = listOf(decl))
        return KotlinToScala3Mapper().map(KModule(listOf(file)))
    }

    private fun MappedModule.classDef(): Scala3ClassDef = units.single().unit.classDef!!

    private fun MappedModule.ctorOverloads(): List<Scala3DefDef> = classDef().methods.filter { it.name == "<init>" }

    @Test
    fun `a trailing defaulted primary-constructor parameter produces one reduced-arity init overload`() {
        // class Sized(val w: Int, val h: Int = 5)
        val decl =
            KClassDecl(
                PKG,
                "Sized",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("w", INT_REF),
                        KValueParam("h", INT_REF, hasDefault = true),
                    ),
            )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertEquals(
            listOf("w", "h"),
            result.classDef().ctorParams.map {
                it.name
            },
            "the primary constructor is UNCHANGED",
        )

        val overloads = result.ctorOverloads()
        assertEquals(1, overloads.size, "expected exactly one <init> overload, got: $overloads")
        assertEquals(listOf("w"), overloads.single().params.map { it.name })
        assertEquals(2, overloads.single().defaultForward?.mask)
    }

    @Test
    fun `two trailing defaults produce two overloads`() {
        // class Two(val a: Int, val b: Int = 1, val c: Int = 2)
        val decl =
            KClassDecl(
                PKG,
                "Two",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("a", INT_REF),
                        KValueParam("b", INT_REF, hasDefault = true),
                        KValueParam("c", INT_REF, hasDefault = true),
                    ),
            )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(
            listOf(listOf("a", "b"), listOf("a")),
            overloads.map { it.params.map { p -> p.name } },
        )
        assertEquals(listOf(4, 6), overloads.map { it.defaultForward?.mask })
    }

    @Test
    fun `a non-trailing defaulted constructor parameter produces its own single-drop overload`() {
        // class Middle(val a: Int, val b: Int = 1, val c: Int)
        val decl =
            KClassDecl(
                PKG,
                "Middle",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("a", INT_REF),
                        KValueParam("b", INT_REF, hasDefault = true),
                        KValueParam("c", INT_REF),
                    ),
            )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val overloads = result.ctorOverloads()
        assertEquals(1, overloads.size, "expected exactly one <init> overload, got: $overloads")
        assertEquals(listOf("a", "c"), overloads.single().params.map { it.name })
        assertEquals(2, overloads.single().defaultForward?.mask)
    }

    @Test
    fun `a class with no defaulted constructor parameter produces NO init overload`() {
        // class Plain(val a: Int, val b: Int) -- the regression tripwire that guarantees every existing
        // emitted class is byte-identical.
        val decl =
            KClassDecl(
                PKG,
                "Plain",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("a", INT_REF),
                        KValueParam("b", INT_REF),
                    ),
            )
        val result = mapModule(decl)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertTrue(result.classDef().methods.none { it.name == "<init>" }, "no <init> overload may be synthesized")
    }

    @Test
    fun `a colliding constructor overload is refused with a located DEFAULT_ARGUMENT diagnostic`() {
        // class Clash(val a: Int, val b: Int = 1, val c: Int, val d: Int = 2): drop-d yields (III) and
        // drop-b yields (III) too -- first-seen (drop-d, from the trailing run) wins.
        val decl =
            KClassDecl(
                PKG,
                "Clash",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("a", INT_REF),
                        KValueParam("b", INT_REF, hasDefault = true),
                        KValueParam("c", INT_REF),
                        KValueParam("d", INT_REF, hasDefault = true),
                    ),
                location = KSourceLocation("Clash.kt", 3),
            )
        val result = mapModule(decl)

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT }
        val rendered = refusal.render()
        assertTrue(rendered.contains("kettle.sample.Clash"), "render was: $rendered")
        assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), "render was: $rendered")

        val overloads = result.ctorOverloads()
        assertEquals(1, overloads.size, "exactly one <init> overload must survive the collision, got: $overloads")
        assertEquals(listOf("a", "b", "c"), overloads.single().params.map { it.name })
        assertEquals(8, overloads.single().defaultForward?.mask)
    }

    @Test
    fun `a secondary constructor WITH a default is refused, one WITHOUT a default is silent`() {
        val withDefault =
            KClassDecl(
                PKG,
                "Labeled",
                KDeclKind.CLASS,
                primaryConstructorParams =
                    listOf(
                        KValueParam("tag", KTypeRef("kotlin", "String")),
                        KValueParam("count", INT_REF),
                    ),
                secondaryConstructors =
                    listOf(
                        KSecondaryConstructor(
                            params =
                                listOf(
                                    KValueParam("tag", KTypeRef("kotlin", "String")),
                                    KValueParam("count", INT_REF, hasDefault = true),
                                    KValueParam("extra", KTypeRef("kotlin", "Boolean")),
                                ),
                            location = KSourceLocation("Labeled.kt", 5),
                        ),
                    ),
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

        val withoutDefault =
            KClassDecl(
                PKG,
                "Plain2",
                KDeclKind.CLASS,
                primaryConstructorParams = listOf(KValueParam("tag", KTypeRef("kotlin", "String"))),
                secondaryConstructors =
                    listOf(
                        KSecondaryConstructor(
                            params =
                                listOf(
                                    KValueParam("tag", KTypeRef("kotlin", "String")),
                                    KValueParam("extra", KTypeRef("kotlin", "Boolean")),
                                ),
                            location = KSourceLocation("Plain2.kt", 5),
                        ),
                    ),
            )
        val plainResult = mapModule(withoutDefault)
        assertTrue(
            plainResult.unsupported.none { it.construct == UnsupportedConstruct.DEFAULT_ARGUMENT },
            "a secondary constructor without a default must keep today's silent, unrepresented behaviour: " +
                plainResult.diagnostics,
        )
    }
}
