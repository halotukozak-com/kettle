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
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.fx")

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
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    @Test
    fun `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped`() {
        val e =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("E"),
                shape = KEnumClass(entries = [KEnumEntry(NES("A"))]),
            )
        val f =
            KFunctionDecl(
                NES("f"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("e"), KTypeRef(PKG, NES("Outer.E")))],
            )
        val g =
            KFunctionDecl(
                NES("g"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("x"), KTypeRef.STRING)],
            )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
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
            classDef.methods.none { it.name == NES("f") },
            "f still mapped with a dangling reference to the refused nested enum E: ${classDef.methods.map {
                it.name
            }}",
        )
        assertTrue(
            classDef.methods.any { it.name == NES("g") },
            "g (no reference to E) must stay mapped: ${classDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == NES("$PKG.Outer.f") },
            "expected a refusal entry for Outer.f, got: ${result.unsupported}",
        )
        // E's own refusal is unaffected and stays present -- a stable control.
        assertTrue(
            result.unsupported.any {
                it.declarationName == NES("$PKG.Outer.E") &&
                    it.construct == UnsupportedConstruct.NESTED_CLASS
            },
            "expected E's own NESTED_CLASS refusal to be unaffected, got: ${result.unsupported}",
        )
    }

    @Test
    fun `a representable ordinary nested-class reference still maps cleanly`() {
        val inner =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Inner"),
                shape = KPlainClass(),
                superClass = KTypeRef.ANY,
            )
        val h =
            KFunctionDecl(
                NES("h"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("v"), KTypeRef(PKG, NES("Outer2.Inner")))],
            )
        val outer2 = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer2"),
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
                .any { it.name == NES("h") },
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
            simpleName = NES("E2"),
            shape = KEnumClass(entries = [KEnumEntry(NES("A"))]),
        )
        val a = KClassDecl(
            packageName = PKG,
            simpleName = NES("A"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [e2],
        )
        val crossFn =
            KFunctionDecl(
                NES("uses"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("x"), KTypeRef(PKG, NES("A.E2")))],
            )
        val b = KClassDecl(
            packageName = PKG,
            simpleName = NES("B"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [crossFn],
        )

        val result = fileWith(a, b).mapped()
        val bClassDef = result.units
            .single { it.unit.rootName == NES("B") }
            .unit.classDef!!

        assertTrue(
            bClassDef.methods.none { it.name == NES("uses") },
            "B.uses still mapped with a dangling reference to A's refused nested enum E2: " +
                "${bClassDef.methods.map { it.name }}",
        )
        assertTrue(
            result.unsupported.any { it.declarationName == NES("$PKG.B.uses") },
            "expected a refusal entry for B.uses, got: ${result.unsupported}",
        )
    }
}
