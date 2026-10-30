package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"

/**
 * Pins the explicit precedence rule between `@Metadata`'s own sealed-subclass list and the JVM
 * `PermittedSubclasses` attribute: absent -> `@Metadata` wins unchanged; equal sets -> unchanged;
 * different -> refuse to seal, never pick a side.
 */
class PermittedSubclassesPrecedenceTest {
    private fun shapeWith(sealedSubclasses: List<KSealedSubclass>, permittedSubclasses: List<String>,) = KClassDecl(
        packageName = PKG,
        simpleName = "Shape",
        shape = KPlainClass(
            isSealed = true,
            sealedSubclasses = sealedSubclasses,
            permittedSubclasses = permittedSubclasses,
        ),
        isAbstract = true,
    )

    @Test
    fun `absent PermittedSubclasses -- unrepresentableReason is null for a valid hierarchy, unchanged`() {
        val decl = shapeWith(
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Circle"))),
            permittedSubclasses = emptyList(),
        )
        assertNull(SealedHierarchySynthesis.unrepresentableReason(decl))
    }

    @Test
    fun `agreeing sets in a different order -- null`() {
        val decl = shapeWith(
            sealedSubclasses = listOf(
                KSealedSubclass(KTypeRef(PKG, "Circle")),
                KSealedSubclass(KTypeRef(PKG, "Square")),
            ),
            permittedSubclasses = listOf("kettle/sample/Square", "kettle/sample/Circle"),
        )
        assertNull(SealedHierarchySynthesis.unrepresentableReason(decl))
    }

    @Test
    fun `agreeing sets with a nested child translated dot-to-dollar -- null`() {
        val decl =
            KClassDecl(
                packageName = PKG,
                simpleName = "Tree",
                shape = KPlainClass(
                    isSealed = true,
                    sealedSubclasses = listOf(
                        KSealedSubclass(KTypeRef(PKG, "Tree.Leaf"), isTopLevel = false),
                    ),
                    permittedSubclasses = listOf("kettle/sample/Tree\$Leaf"),
                ),
                isAbstract = true,
            )
        assertNull(SealedHierarchySynthesis.unrepresentableReason(decl, childIsEmittable = { true }))
    }

    @Test
    fun `@Metadata has an extra child not in PermittedSubclasses -- reason names PermittedSubclasses and the missing internal name`() {
        val decl = shapeWith(
            sealedSubclasses = listOf(
                KSealedSubclass(KTypeRef(PKG, "Circle")),
                KSealedSubclass(KTypeRef(PKG, "Square")),
            ),
            permittedSubclasses = listOf("kettle/sample/Circle"),
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        assertTrue(reason != null && reason.contains("PermittedSubclasses"), "got: $reason")
        assertTrue(reason != null && reason.contains("kettle/sample/Square"), "got: $reason")
    }

    @Test
    fun `PermittedSubclasses has an extra unknown entry -- reason names it`() {
        val decl = shapeWith(
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Circle"))),
            permittedSubclasses = listOf("kettle/sample/Circle", "kettle/sample/Phantom"),
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        assertTrue(reason != null && reason.contains("kettle/sample/Phantom"), "got: $reason")
    }

    @Test
    fun `a non-emittable child AND a disagreement -- the pre-existing declared-inside-another-class-body reason wins, unchanged text`() {
        val decl = shapeWith(
            sealedSubclasses = listOf(
                KSealedSubclass(KTypeRef(PKG, "Nested.Inner"), isTopLevel = false),
            ),
            permittedSubclasses = listOf("kettle/sample/Phantom"),
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        assertEquals(
            "its subclass(es) kettle.sample.Nested.Inner are declared inside another class body, which " +
                "Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 " +
                "exhaustiveness checking will not apply to it",
            reason,
        )
    }

    @Test
    fun `end to end -- a disagreeing sealed Shape maps to exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal and is emitted unsealed`() {
        val circle =
            KClassDecl(
                packageName = PKG,
                simpleName = "Circle",
                shape = KPlainClass(),
                superClass = KTypeRef(PKG, "Shape"),
            )
        val shape = shapeWith(
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Circle"))),
            permittedSubclasses = listOf("kettle/sample/Circle", "kettle/sample/Phantom"),
        ).copy(isAbstract = true)
        val module = KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = listOf(shape, circle))))
        val result = module.mapped()

        val refusals = result.unsupported.filter { it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE }
        assertEquals(1, refusals.size, "expected exactly one refusal, got: ${result.unsupported}")
        assertEquals("kettle.sample.Shape", refusals.single().declarationName)

        val shapeClassDef = result.units
            .first { it.unit.rootName == "Shape" }
            .unit.classDef!!
        assertFalse(shapeClassDef.isSealed)
    }
}
