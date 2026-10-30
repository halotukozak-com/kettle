package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.fx"

private val ANY_REF = KTypeRef("kotlin", "Any")
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")

/**
 * Unit-level contract for the dangling-reference root cause: a type reference to a structurally-refused
 * nested `enum class`/`object` must refuse the REFERENCING declaration too, not silently emit a dangling
 * TASTY reference to a type that was never written anywhere. This is a contract on the mapper's own
 * intermediate representation only; `ExposedCoreRealLibraryConsumerProofTest` proves the same shape against
 * a real library.
 *
 * This file is a parallel, independent fixture to [NestedClassMappingTest] -- it copies that file's own
 * `fileWith`/constant idiom rather than importing it, so the two stay independently readable.
 */
class NestedTypeReferenceRefusalAcceptanceTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    @Test
    fun `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped`() {
        val e =
            KClassDecl(packageName = PKG, simpleName = "E", shape = KEnumClass(entries = listOf(KEnumEntry(Name("A")))))
        val f = KFunctionDecl("f", INT_REF, valueParameters = listOf(KValueParam("e", KTypeRef(PKG, "Outer.E"))))
        val g = KFunctionDecl("g", INT_REF, valueParameters = listOf(KValueParam("x", STRING_REF)))
        val outer =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(e),
                functions = listOf(f, g),
            )

        val result = fileWith(outer).mapped()
        val classDef = result.units
            .single()
            .unit.classDef!!

        assertTrue(
            classDef.methods.none { it.name == "f" },
            "f still mapped with a dangling reference to the refused nested enum E: ${classDef.methods.map {
                it.name
            }}",
        )
        assertTrue(
            classDef.methods.any { it.name == "g" },
            "g (no reference to E) must stay mapped: ${classDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == "$PKG.Outer.f" },
            "expected a refusal entry for Outer.f, got: ${result.unsupported}",
        )
        // E's own refusal is unaffected and stays present -- a stable control.
        assertTrue(
            result.unsupported.any {
                it.declarationName == "$PKG.Outer.E" && it.construct == UnsupportedConstruct.NESTED_CLASS
            },
            "expected E's own NESTED_CLASS refusal to be unaffected, got: ${result.unsupported}",
        )
    }

    @Test
    fun `a representable ordinary nested-class reference still maps cleanly`() {
        val inner = KClassDecl(packageName = PKG, simpleName = "Inner", shape = KPlainClass(), superClass = ANY_REF)
        val h = KFunctionDecl("h", INT_REF, valueParameters = listOf(KValueParam("v", KTypeRef(PKG, "Outer2.Inner"))))
        val outer2 =
            KClassDecl(
                packageName = PKG,
                simpleName = "Outer2",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(inner),
                functions = listOf(h),
            )

        val result = fileWith(outer2).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertTrue(
            result.units
                .single()
                .unit.classDef!!
                .methods
                .any { it.name == "h" },
        )
    }

    /**
     * Generality probe (open question: does the eventual fix's registry need module-wide lifetime, or only
     * same-class lifetime?). It is unmeasured whether the DECLARATION-order dependency exercised here (the
     * enum-owner class `A` declared before the referencing class `B`) also holds in reverse; that reverse
     * case is explicitly out of scope for this phase's own measured shape (same-class only).
     */
    @Test
    fun `a refused nested enum referenced from a different class in the same module also refuses the referencing function`() {
        val e2 =
            KClassDecl(
                packageName = PKG,
                simpleName = "E2",
                shape = KEnumClass(entries = listOf(KEnumEntry(Name("A")))),
            )
        val a =
            KClassDecl(
                packageName = PKG,
                simpleName = "A",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(e2),
            )
        val crossFn = KFunctionDecl("uses", INT_REF, valueParameters = listOf(KValueParam("x", KTypeRef(PKG, "A.E2"))))
        val b =
            KClassDecl(
                packageName = PKG,
                simpleName = "B",
                shape = KPlainClass(),
                superClass = ANY_REF,
                functions = listOf(crossFn),
            )

        val result = fileWith(a, b).mapped()
        val bClassDef = result.units
            .single { it.unit.rootName == "B" }
            .unit.classDef!!

        assertTrue(
            bClassDef.methods.none { it.name == "uses" },
            "B.uses still mapped with a dangling reference to A's refused nested enum E2: " +
                "${bClassDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == "$PKG.B.uses" },
            "expected a refusal entry for B.uses, got: ${result.unsupported}",
        )
    }
}
