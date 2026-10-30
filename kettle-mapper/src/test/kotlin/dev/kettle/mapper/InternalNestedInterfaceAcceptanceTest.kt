package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.ib"

private val ANY_REF = KTypeRef("kotlin", "Any")

private fun fileWith(vararg classes: KClassDecl): KModule =
    KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

/**
 * A nested `CLASS`/`INTERFACE` declared Kotlin-`internal` is still JVM-public bytecode -- Kotlin's
 * `internal` modifier mangles MEMBER names, it never touches the type itself. When a public sibling class
 * implements such a nested interface, Kettle must map the interface like any other nested type instead of
 * silently excluding it from companion `nestedClasses` candidacy and leaving the sibling's own
 * superinterface reference dangling.
 */
class InternalNestedInterfaceAcceptanceTest {
    private fun deriveOpModule(): dev.kettle.mapper.MappedModule {
        val opBoolean =
            KClassDecl(
                packageName = PKG,
                simpleName = "OpBoolean",
                shape = KInterface(),
                visibility = KVisibility.INTERNAL,
            )
        val nullMarker =
            KClassDecl(
                packageName = PKG,
                simpleName = "NullMarker",
                shape = KObject(),
                visibility = KVisibility.INTERNAL,
            )
        val op =
            KClassDecl(
                packageName = PKG,
                simpleName = "Op",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(opBoolean, nullMarker),
            )
        val comparisonOp =
            KClassDecl(
                packageName = PKG,
                simpleName = "ComparisonOp",
                shape = KPlainClass(),
                superClass = ANY_REF,
                superInterfaces = listOf(KTypeRef(PKG, "Op.OpBoolean")),
            )
        return fileWith(op, comparisonOp).mapped()
    }

    @Test
    fun `an internal-visibility nested interface implemented by a public sibling class is excluded from mapping, leaving the sibling's superinterface reference dangling`() {
        val result = deriveOpModule()

        val opUnit = result.units.single { it.unit.rootName == "Op" }.unit
        assertTrue(
            opUnit.objectDef?.nestedClasses?.any { it.simpleName == "OpBoolean" } == true,
            "OpBoolean never became a companion nestedClasses entry on Op: " +
                "${opUnit.objectDef?.nestedClasses?.map { it.simpleName }}",
        )

        val comparisonOpClassDef = result.units
            .single { it.unit.rootName == "ComparisonOp" }
            .unit.classDef!!
        assertTrue(
            comparisonOpClassDef.traitParents.any { it.simpleName == "OpBoolean" },
            "expected ComparisonOp's traitParents to reference OpBoolean (this half already holds on the " +
                "unmodified tree -- the bug is that OpBoolean's OWN declaration above is what's missing): " +
                "${comparisonOpClassDef.traitParents}",
        )
    }

    @Test
    fun `an internal-visibility nested object stays excluded`() {
        val result = deriveOpModule()

        val opUnit = result.units.single { it.unit.rootName == "Op" }.unit
        assertTrue(
            opUnit.objectDef?.nestedClasses?.none { it.simpleName == "NullMarker" } != false &&
                opUnit.objectDef?.nestedObjects?.none { it.simpleName == "NullMarker" } != false,
            "an internal-visibility nested OBJECT must stay excluded: ${opUnit.objectDef}",
        )
    }

    @Test
    fun `a public nested interface is unaffected`() {
        val publicIface =
            KClassDecl(
                packageName = PKG,
                simpleName = "PublicMarker",
                shape = KInterface(),
                visibility = KVisibility.PUBLIC,
            )
        val owner =
            KClassDecl(
                packageName = PKG,
                simpleName = "Owner",
                shape = KPlainClass(),
                superClass = ANY_REF,
                nested = listOf(publicIface),
            )
        val sibling =
            KClassDecl(
                packageName = PKG,
                simpleName = "Sibling",
                shape = KPlainClass(),
                superClass = ANY_REF,
                superInterfaces = listOf(KTypeRef(PKG, "Owner.PublicMarker")),
            )

        val result = fileWith(owner, sibling).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        assertTrue(
            result.units
                .single { it.unit.rootName == "Owner" }
                .unit.objectDef
                ?.nestedClasses
                ?.any { it.simpleName == "PublicMarker" } == true,
        )
    }
}
