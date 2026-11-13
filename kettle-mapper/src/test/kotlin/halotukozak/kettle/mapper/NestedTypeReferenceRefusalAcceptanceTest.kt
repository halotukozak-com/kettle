package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.testing.shouldDeclareMethodNamed
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.fx")

/**
 * Unit-level contract for references to a nested `enum class`/`object`: a declaration naming one maps like
 * any other, because the nested type is hosted in the outer's companion and the reference resolves to it.
 * This is a contract on the mapper's own intermediate representation only.
 *
 * This file is a parallel, independent fixture to [NestedClassMappingTest] -- it keeps its own
 * package constant rather than importing it, so the two stay independently readable.
 */
class NestedTypeReferenceRefusalAcceptanceTest {
    @Test
    fun `a sibling function referencing a nested enum maps alongside an unrelated sibling function`() {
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
            .unit.classDef
            .shouldNotBeNull()

        classDef.methods shouldDeclareMethodNamed NES("f")
        classDef.methods shouldDeclareMethodNamed NES("g")
        result.unsupported.shouldBeEmpty()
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
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .shouldExist { it.name == NES("h") }
    }

    @Test
    fun `a nested enum referenced from a different class in the same module maps the referencing function`() {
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
            .unit.classDef
            .shouldNotBeNull()

        bClassDef.methods shouldDeclareMethodNamed NES("uses")
        result.unsupported.shouldBeEmpty()
    }

    @Test
    fun `a nested object whose own mapping is refused still refuses a function referencing it`() {
        val registry = KClassDecl(
            packageName = PKG,
            simpleName = NES("Registry"),
            shape = KObject(),
            superInterfaces = [KTypeRef(PKG, NES("Outer3.9Bad"))],
        )
        val use = KFunctionDecl(
            NES("use"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("r"), KTypeRef(PKG, NES("Outer3.Registry")))],
        )
        val outer3 = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer3"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [registry],
            functions = [use],
        )

        val result = fileWith(PKG, outer3).mapped()

        result.unsupported.shouldExist {
            it.declarationName == NES("$PKG.Outer3.use") &&
                it.construct == UnsupportedConstruct.NESTED_TYPE_REFERENCE
        }
    }
}
