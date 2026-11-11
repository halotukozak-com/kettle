package dev.kettle.mapper

import dev.kettle.mapper.support.fileWith
import dev.kettle.mapper.testing.shouldDeclareMethodNamed
import dev.kettle.mapper.testing.shouldHaveNoMethodNamed
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.fx")

/**
 * Unit-level contract for the dangling-reference root cause: a type reference to a structurally-refused
 * nested `enum class`/`object` must refuse the REFERENCING declaration too, not silently emit a dangling
 * TASTY reference to a type that was never written anywhere. This is a contract on the mapper's own
 * intermediate representation only; `ExposedCoreRealLibraryConsumerProofTest` proves the same shape against
 * a real library.
 *
 * This file is a parallel, independent fixture to [NestedClassMappingTest] -- it keeps its own
 * package constant rather than importing it, so the two stay independently readable.
 */
class NestedTypeReferenceRefusalAcceptanceTest {
    @Test
    fun `a sibling function referencing a refused nested enum is refused whole, while an unrelated sibling function stays mapped`() {
        val e = KClassDecl(
            packageName = PKG,
            simpleName = NES("E"),
            shape = KEnumClass(entries = [KEnumEntry(NES("A"))]),
        )
        val f = KFunctionDecl(
            NES("f"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("e"), KTypeRef(PKG, NES("Outer.E")))],
        )
        val g = KFunctionDecl(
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

        val result = fileWith(PKG, outer).mapped()
        val classDef = result.units
            .single()
            .unit.classDef.shouldNotBeNull()

        classDef.methods shouldHaveNoMethodNamed NES("f")
        classDef.methods shouldDeclareMethodNamed NES("g")
        result.unsupported.shouldExist { it.declarationName == NES("$PKG.Outer.f") }
        // E's own refusal is unaffected and stays present -- a stable control.
        result.unsupported.shouldExist {
            it.declarationName == NES("$PKG.Outer.E") &&
                it.construct == UnsupportedConstruct.NESTED_CLASS
        }
    }

    @Test
    fun `a representable ordinary nested-class reference still maps cleanly`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val h = KFunctionDecl(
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

        val result = fileWith(PKG, outer2).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef.shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("h") }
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
        val crossFn = KFunctionDecl(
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

        val result = fileWith(PKG, a, b).mapped()
        val bClassDef = result.units
            .single { it.unit.rootName == NES("B") }
            .unit.classDef.shouldNotBeNull()

        bClassDef.methods shouldHaveNoMethodNamed NES("uses")
        result.unsupported.shouldExist { it.declarationName == NES("$PKG.B.uses") }
    }
}
