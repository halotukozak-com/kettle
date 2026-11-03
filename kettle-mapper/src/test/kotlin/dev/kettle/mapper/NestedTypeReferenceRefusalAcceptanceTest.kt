package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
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

private val PKG = Name("kettle.fx")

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
        KModule([KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())])

    @Test
    fun `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped`() {
        val e =
            KClassDecl(packageName = PKG, simpleName = Name("E"), shape = KEnumClass(entries = [KEnumEntry(Name("A"))]))
        val f =
            KFunctionDecl(
                Name("f"),
                KTypeRef.INT,
                valueParameters = [KValueParam(Name("e"), KTypeRef(PKG, Name("Outer.E")))],
            )
        val g = KFunctionDecl(Name("g"), KTypeRef.INT, valueParameters = [KValueParam(Name("x"), KTypeRef.STRING)])
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [e],
            functions = [f, g],
        )

        val result = fileWith(outer).mapped()
        val classDef = result.units
            .single()
            .unit.classDef!!

        assertTrue(
            classDef.methods.none { it.name == Name("f") },
            "f still mapped with a dangling reference to the refused nested enum E: ${classDef.methods.map {
                it.name
            }}",
        )
        assertTrue(
            classDef.methods.any { it.name == Name("g") },
            "g (no reference to E) must stay mapped: ${classDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == Name("$PKG.Outer.f") },
            "expected a refusal entry for Outer.f, got: ${result.unsupported}",
        )
        // E's own refusal is unaffected and stays present -- a stable control.
        assertTrue(
            result.unsupported.any {
                it.declarationName == Name("$PKG.Outer.E") && it.construct == UnsupportedConstruct.NESTED_CLASS
            },
            "expected E's own NESTED_CLASS refusal to be unaffected, got: ${result.unsupported}",
        )
    }

    @Test
    fun `a representable ordinary nested-class reference still maps cleanly`() {
        val inner =
            KClassDecl(packageName = PKG, simpleName = Name("Inner"), shape = KPlainClass(), superClass = KTypeRef.ANY)
        val h =
            KFunctionDecl(
                Name("h"),
                KTypeRef.INT,
                valueParameters = [KValueParam(Name("v"), KTypeRef(PKG, Name("Outer2.Inner")))],
            )
        val outer2 = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer2"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
            functions = [h],
        )

        val result = fileWith(outer2).mapped()

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertTrue(
            result.units
                .single()
                .unit.classDef!!
                .methods
                .any { it.name == Name("h") },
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
        val e2 = KClassDecl(
            packageName = PKG,
            simpleName = Name("E2"),
            shape = KEnumClass(entries = [KEnumEntry(Name("A"))]),
        )
        val a = KClassDecl(
            packageName = PKG,
            simpleName = Name("A"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [e2],
        )
        val crossFn =
            KFunctionDecl(
                Name("uses"),
                KTypeRef.INT,
                valueParameters = [KValueParam(Name("x"), KTypeRef(PKG, Name("A.E2")))],
            )
        val b = KClassDecl(
            packageName = PKG,
            simpleName = Name("B"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [crossFn],
        )

        val result = fileWith(a, b).mapped()
        val bClassDef = result.units
            .single { it.unit.rootName == Name("B") }
            .unit.classDef!!

        assertTrue(
            bClassDef.methods.none { it.name == Name("uses") },
            "B.uses still mapped with a dangling reference to A's refused nested enum E2: " +
                "${bClassDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == Name("$PKG.B.uses") },
            "expected a refusal entry for B.uses, got: ${result.unsupported}",
        )
    }
}
