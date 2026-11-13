package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.ib")

/**
 * A nested `CLASS`/`INTERFACE` declared Kotlin-`internal` is still JVM-public bytecode -- Kotlin's
 * `internal` modifier mangles MEMBER names, it never touches the type itself. When a public sibling class
 * implements such a nested interface, Kettle must map the interface like any other nested type instead of
 * silently excluding it from companion `nestedClasses` candidacy and leaving the sibling's own
 * superinterface reference dangling.
 */
class InternalNestedInterfaceAcceptanceTest {
    private fun deriveOpModule(): MappedModule {
        val opBoolean = KClassDecl(
            packageName = PKG,
            simpleName = NES("OpBoolean"),
            shape = KInterface(),
            visibility = KVisibility.INTERNAL,
        )
        val nullMarker = KClassDecl(
            packageName = PKG,
            simpleName = NES("NullMarker"),
            shape = KObject(),
            visibility = KVisibility.INTERNAL,
        )
        val op = KClassDecl(
            packageName = PKG,
            simpleName = NES("Op"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [opBoolean, nullMarker],
        )
        val comparisonOp = KClassDecl(
            packageName = PKG,
            simpleName = NES("ComparisonOp"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            superInterfaces = [KTypeRef(PKG, NES("Op.OpBoolean"))],
        )
        return fileWith(PKG, op, comparisonOp).mapped()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `an internal-visibility nested interface implemented by a public sibling class is excluded from mapping, leaving the sibling's superinterface reference dangling`() {
        val result = deriveOpModule()

        val opUnit = result.units.single { it.unit.rootName == NES("Op") }.unit
        opUnit.objectDef
            ?.nestedClasses
            .orEmpty()
            .shouldExist { it.simpleName == NES("OpBoolean") }

        val comparisonOpClassDef = result.units
            .single { it.unit.rootName == NES("ComparisonOp") }
            .unit.classDef
            .shouldNotBeNull()
        comparisonOpClassDef.traitParents.shouldExist { it.simpleName == NES("OpBoolean") }
    }

    @Test
    fun `an internal-visibility nested object stays excluded`() {
        val result = deriveOpModule()

        val opUnit = result.units.single { it.unit.rootName == NES("Op") }.unit
        opUnit.objectDef
            ?.nestedClasses
            .orEmpty()
            .filter { it.simpleName == NES("NullMarker") }
            .shouldBeEmpty()
        opUnit.objectDef
            ?.nestedObjects
            .orEmpty()
            .filter { it.simpleName == NES("NullMarker") }
            .shouldBeEmpty()
    }

    @Test
    fun `a public nested interface is unaffected`() {
        val publicIface = KClassDecl(
            packageName = PKG,
            simpleName = NES("PublicMarker"),
            shape = KInterface(),
            visibility = KVisibility.PUBLIC,
        )
        val owner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Owner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = listOf(publicIface),
        )
        val sibling = KClassDecl(
            packageName = PKG,
            simpleName = NES("Sibling"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            superInterfaces = listOf(KTypeRef(PKG, NES("Owner.PublicMarker"))),
        )

        val result = fileWith(PKG, owner, sibling).mapped()
        result.diagnostics.shouldBeEmpty()
        result.units
            .single { it.unit.rootName == NES("Owner") }
            .unit.objectDef
            ?.nestedClasses
            .orEmpty()
            .shouldExist { it.simpleName == NES("PublicMarker") }
    }
}
