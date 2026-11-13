package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")

/**
 * Pins the explicit precedence rule between `@Metadata`'s own sealed-subclass list and the JVM
 * `PermittedSubclasses` attribute: absent -> `@Metadata` wins unchanged; equal sets -> unchanged;
 * different -> refuse to seal, never pick a side.
 */
class PermittedSubclassesPrecedenceTest {
    private fun shapeWith(sealedSubclasses: List<KSealedSubclass>, permittedSubclasses: List<String>) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Shape"),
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
            sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Circle")))],
            permittedSubclasses = [],
        )
        SealedHierarchySynthesis.unrepresentableReason(decl).shouldBeNull()
    }

    @Test
    fun `agreeing sets in a different order -- null`() {
        val decl = shapeWith(
            sealedSubclasses = [
                KSealedSubclass(KTypeRef(PKG, NES("Circle"))),
                KSealedSubclass(KTypeRef(PKG, NES("Square"))),
            ],
            permittedSubclasses = ["kettle/sample/Square", "kettle/sample/Circle"],
        )
        SealedHierarchySynthesis.unrepresentableReason(decl).shouldBeNull()
    }

    @Test
    fun `agreeing sets with a nested child translated dot-to-dollar -- null`() {
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Tree"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Tree.Leaf")), isTopLevel = false),
                ],
                permittedSubclasses = [$$"kettle/sample/Tree$Leaf"],
            ),
            isAbstract = true,
        )
        SealedHierarchySynthesis.unrepresentableReason(decl, childIsEmittable = { true }).shouldBeNull()
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `@Metadata has an extra child not in PermittedSubclasses -- reason names PermittedSubclasses and the missing internal name`() {
        val decl = shapeWith(
            sealedSubclasses = [
                KSealedSubclass(KTypeRef(PKG, NES("Circle"))),
                KSealedSubclass(KTypeRef(PKG, NES("Square"))),
            ],
            permittedSubclasses = ["kettle/sample/Circle"],
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        reason.shouldNotBeNull()
        reason shouldContain "PermittedSubclasses"
        reason.shouldNotBeNull()
        reason shouldContain "kettle/sample/Square"
    }

    @Test
    fun `PermittedSubclasses has an extra unknown entry -- reason names it`() {
        val decl = shapeWith(
            sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Circle")))],
            permittedSubclasses = ["kettle/sample/Circle", "kettle/sample/Phantom"],
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        reason.shouldNotBeNull()
        reason shouldContain "kettle/sample/Phantom"
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `a non-emittable child AND a disagreement -- the pre-existing declared-inside-another-class-body reason wins, unchanged text`() {
        val decl = shapeWith(
            sealedSubclasses = [
                KSealedSubclass(KTypeRef(PKG, NES("Nested.Inner")), isTopLevel = false),
            ],
            permittedSubclasses = ["kettle/sample/Phantom"],
        )
        val reason = SealedHierarchySynthesis.unrepresentableReason(decl)
        reason shouldBe
            "its subclass(es) kettle.sample.Nested.Inner are declared inside another class body, which " +
            "Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 " +
            "exhaustiveness checking will not apply to it"
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `end to end -- a disagreeing sealed Shape maps to exactly one SEALED_HIERARCHY_NOT_EMITTABLE refusal and is emitted unsealed`() {
        val circle = KClassDecl(
            packageName = PKG,
            simpleName = NES("Circle"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, NES("Shape")),
        )
        val shape = shapeWith(
            sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Circle")))],
            permittedSubclasses = ["kettle/sample/Circle", "kettle/sample/Phantom"],
        ).copy(isAbstract = true)
        val module = KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = [shape, circle])])
        val result = module.mapped()

        val refusal = result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        refusal.declarationName shouldBe NES("kettle.sample.Shape")

        val shapeClassDef = result.units
            .first { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
        shapeClassDef.isSealed.shouldBeFalse()
    }
}
