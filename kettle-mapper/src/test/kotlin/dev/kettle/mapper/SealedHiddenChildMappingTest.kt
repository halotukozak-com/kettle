package dev.kettle.mapper

import dev.kettle.mapper.support.fileWith
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KClassShape
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TypeArg
import dev.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val SHAPE_REF = KTypeRef(PKG, NES("Shape"))

/**
 * A sealed type whose implementor is not public keeps `sealed`: the hidden implementor is hosted as a
 * private class in the sealed type's companion, so a Scala client sees the exhaustivity warning scalac gives
 * natively and cannot name the hidden class.
 */
class SealedHiddenChildMappingTest {
    private fun publicChild(name: String = "Circle") = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(),
        superInterfaces = [SHAPE_REF],
    )

    private fun hiddenChild(
        visibility: KVisibility = KVisibility.INTERNAL,
        name: String = "Hidden",
        shape: KClassShape = KPlainClass(),
    ) = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = shape,
        superInterfaces = [SHAPE_REF],
        visibility = visibility,
    )

    private fun sealedShape(
        vararg children: KSealedSubclass,
        permitted: List<String> = [],
    ) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Shape"),
        shape = KInterface(isSealed = true, sealedSubclasses = children.toList(), permittedSubclasses = permitted),
    )

    private fun child(name: String) = KSealedSubclass(KTypeRef(PKG, NES(name)))

    @Test
    fun `an internal class child keeps the interface sealed and is hosted privately in the companion`() {
        val result = fileWith(
            PKG,
            sealedShape(child("Circle"), child("Hidden")),
            publicChild(),
            hiddenChild(KVisibility.INTERNAL),
        ).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        val shape = unit.classDef.shouldNotBeNull()
        shape.isSealed.shouldBeTrue()
        val hostedRef = Scala3TypeRef(null, NES("Hidden"), owner = Scala3TypeRef(PKG, NES("Shape")))
        shape.annotations shouldContain Scala3Annotation(argument = TypeArg(hostedRef))
        shape.annotations shouldContain Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, NES("Circle"))))

        val hidden = unit.objectDef.shouldNotBeNull().nestedClasses.single()
        hidden.simpleName shouldBe NES("Hidden")
        hidden.isPrivate.shouldBeTrue()
        hidden.owner shouldBe Scala3TypeRef(PKG, NES("Shape"))
        hidden.traitParents shouldContain Scala3TypeRef(PKG, NES("Shape"))
        hidden.methods.shouldBeEmpty()
        hidden.values.shouldBeEmpty()
    }

    @Test
    fun `a private top-level class child is hosted the same way`() {
        val result = fileWith(
            PKG,
            sealedShape(child("Hidden")),
            hiddenChild(KVisibility.PRIVATE),
        ).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        unit.classDef.shouldNotBeNull().isSealed.shouldBeTrue()
        unit.objectDef.shouldNotBeNull().nestedClasses.map { it.simpleName } shouldContainExactly [NES("Hidden")]
    }

    @Test
    fun `the hidden class is the only unit it contributes, no top-level unit is emitted for it`() {
        val result = fileWith(PKG, sealedShape(child("Hidden")), hiddenChild()).mapped()
        result.units.map { it.unit.rootName } shouldContainExactly [NES("Shape")]
    }

    @Test
    fun `a private nested class child keeps the parent sealed`() {
        val nestedHidden = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, NES("Tree")),
            visibility = KVisibility.PRIVATE,
        )
        val tree = KClassDecl(
            packageName = PKG,
            simpleName = NES("Tree"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Tree.Hidden")), isTopLevel = false)],
            ),
            isAbstract = true,
            nested = [nestedHidden],
        )
        val result = fileWith(PKG, tree).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single().unit
        unit.classDef.shouldNotBeNull().isSealed.shouldBeTrue()
        unit.objectDef.shouldNotBeNull().nestedClasses.map { it.simpleName } shouldContainExactly [NES("Hidden")]
    }

    @Test
    fun `the hosted hidden class is private`() {
        val result = fileWith(PKG, sealedShape(child("Hidden")), hiddenChild(KVisibility.PRIVATE)).mapped()
        val unit = result.units.single().unit
        unit.objectDef.shouldNotBeNull().nestedClasses.single().isPrivate.shouldBeTrue()
    }

    @Test
    fun `a generic hidden child keeps its type parameter`() {
        val genericShape = KClassDecl(
            packageName = PKG,
            simpleName = NES("Shape"),
            typeParameters = [KTypeParam(NES("T"))],
            shape = KInterface(isSealed = true, sealedSubclasses = [child("Hidden")]),
        )
        val genericHidden = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            typeParameters = [KTypeParam(NES("T"))],
            superInterfaces = [SHAPE_REF.copy(typeArguments = [KTypeRef.typeParameter(NES("T"))])],
            visibility = KVisibility.INTERNAL,
        )
        val result = fileWith(PKG, genericShape, genericHidden).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        unit.classDef.shouldNotBeNull().isSealed.shouldBeTrue()
        unit.objectDef.shouldNotBeNull().nestedClasses.single().typeParams shouldHaveSize 1
    }

    // --- controls: shapes that still refuse ---

    @Test
    fun `a hidden object child keeps the refusal`() {
        val hiddenObject = hiddenChild(shape = KObject()).copy(superInterfaces = [SHAPE_REF])
        val result = fileWith(
            PKG,
            sealedShape(KSealedSubclass(KTypeRef(PKG, NES("Hidden")), isObject = true)),
            hiddenObject,
        ).mapped()

        result.unsupported.map { it.construct } shouldContain UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        result.units
            .single { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
    }

    @Test
    fun `a hidden child that is itself sealed keeps the refusal`() {
        val hiddenSealed = hiddenChild(shape = KInterface(isSealed = true, sealedSubclasses = []))
        val result = fileWith(PKG, sealedShape(child("Hidden")), hiddenSealed).mapped()

        result.unsupported.map { it.construct } shouldContain UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        result.units
            .single { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
    }

    @Test
    fun `a hidden child with an unrepresentable supertype keeps the refusal`() {
        val badHidden = KClassDecl(
            packageName = PKG,
            simpleName = NES("Hidden"),
            shape = KPlainClass(),
            superInterfaces = [SHAPE_REF, KTypeRef(PKG, NES("Outer.9Inner"))],
            visibility = KVisibility.INTERNAL,
        )
        val result = fileWith(PKG, sealedShape(child("Hidden")), badHidden).mapped()

        result.unsupported.map { it.construct } shouldContain UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
        result.units
            .single { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
    }

    @Test
    fun `a metadata versus PermittedSubclasses disagreement still refuses with a hidden child present`() {
        val result = fileWith(
            PKG,
            sealedShape(child("Circle"), child("Hidden"), permitted = ["kettle/sample/Circle"]),
            publicChild(),
            hiddenChild(),
        ).mapped()

        val refusal = result.unsupported.single { it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE }
        refusal.reason.toString() shouldContain "PermittedSubclasses"
        result.units
            .single { it.unit.rootName == NES("Shape") }
            .unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeFalse()
    }

    @Test
    fun `a hidden child that is absent from the module keeps the refusal`() {
        val result = fileWith(PKG, sealedShape(child("Ghost"))).mapped()
        result.unsupported.map { it.construct } shouldContain UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
    }
}
