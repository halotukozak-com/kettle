package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3Annotation
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.TermOwnerArg
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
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

    private fun sealedShape(vararg children: KSealedSubclass, permitted: List<String> = [],) = KClassDecl(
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

        val hidden = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single()
        hidden.simpleName shouldEqual NES("Hidden")
        hidden.isPrivate.shouldBeTrue()
        hidden.owner shouldEqual Scala3TypeRef(PKG, NES("Shape"))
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
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeTrue()
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .map { it.simpleName } shouldContainExactly [NES("Hidden")]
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
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeTrue()
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .map { it.simpleName } shouldContainExactly [NES("Hidden")]
    }

    @Test
    fun `the hosted hidden class is private`() {
        val result = fileWith(PKG, sealedShape(child("Hidden")), hiddenChild(KVisibility.PRIVATE)).mapped()
        val unit = result.units.single().unit
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single()
            .isPrivate
            .shouldBeTrue()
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
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeTrue()
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single()
            .typeParams shouldHaveSize 1
    }

    // --- hidden object, enum and sealed intermediate children ---

    private val shapeOwner = Scala3TypeRef(PKG, NES("Shape"))

    @IgnorableReturnValue
    private fun sealedShapeOf(unit: Scala3SourceUnit) =
        unit.classDef.shouldNotBeNull().also { it.isSealed.shouldBeTrue() }

    @Test
    fun `a hidden object child keeps the interface sealed and is hosted as a private object`() {
        val hiddenObject = hiddenChild(shape = KObject())
        val result = fileWith(
            PKG,
            sealedShape(child("Circle"), KSealedSubclass(KTypeRef(PKG, NES("Hidden")), isObject = true)),
            publicChild(),
            hiddenObject,
        ).mapped()

        result.unsupported.shouldBeEmpty()
        result.units.map { it.unit.rootName } shouldContainExactlyInAnyOrder [NES("Circle"), NES("Shape")]
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        val shape = sealedShapeOf(unit)
        shape.annotations shouldContain Scala3Annotation(argument = TermOwnerArg(shapeOwner, NES("Hidden")))
        val companion = unit.objectDef.shouldNotBeNull()
        companion.nestedClasses.shouldBeEmpty()
        val hidden = companion.nestedObjects.single()
        hidden.simpleName shouldEqual NES("Hidden")
        hidden.isPrivate.shouldBeTrue()
        hidden.traitParents shouldContain shapeOwner
        hidden.methods.shouldBeEmpty()
        hidden.values.shouldBeEmpty()
    }

    @Test
    fun `a hidden data object child is hosted the same way`() {
        val result = fileWith(
            PKG,
            sealedShape(KSealedSubclass(KTypeRef(PKG, NES("Hidden")), isObject = true)),
            hiddenChild(KVisibility.INTERNAL, shape = KObject(isData = true)),
        ).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        sealedShapeOf(unit)
        unit.objectDef
            .shouldNotBeNull()
            .nestedObjects
            .single()
            .isPrivate
            .shouldBeTrue()
    }

    @Test
    fun `a private nested object child is hosted under its own name`() {
        val nestedObject = KClassDecl(
            packageName = PKG,
            simpleName = NES("Empty"),
            shape = KObject(),
            superClass = KTypeRef(PKG, NES("Tree")),
            visibility = KVisibility.PRIVATE,
        )
        val tree = KClassDecl(
            packageName = PKG,
            simpleName = NES("Tree"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Tree.Empty")), isObject = true, isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [nestedObject],
        )
        val result = fileWith(PKG, tree).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single().unit
        val companion = unit.objectDef.shouldNotBeNull()
        sealedShapeOf(unit).annotations shouldContain
            Scala3Annotation(argument = TermOwnerArg(Scala3TypeRef(PKG, NES("Tree")), NES("Empty")))
        companion.nestedObjects
            .single()
            .isPrivate
            .shouldBeTrue()
    }

    @Test
    fun `a hidden enum child is hosted as a private enum root with a private companion`() {
        val hiddenEnum = hiddenChild(shape = KEnumClass(entries = [KEnumEntry(NES("A")), KEnumEntry(NES("B"))]))
        val result = fileWith(PKG, sealedShape(child("Circle"), child("Hidden")), publicChild(), hiddenEnum).mapped()

        result.unsupported.shouldBeEmpty()
        result.units.map { it.unit.rootName } shouldContainExactlyInAnyOrder [NES("Circle"), NES("Shape")]
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        val hostedRef = Scala3TypeRef(null, NES("Hidden"), owner = shapeOwner)
        sealedShapeOf(unit).annotations shouldContain Scala3Annotation(argument = TypeArg(hostedRef))
        val companion = unit.objectDef.shouldNotBeNull()
        val root = companion.nestedClasses.single()
        root.isEnum.shouldBeTrue()
        root.isPrivate.shouldBeTrue()
        root.owner shouldEqual shapeOwner
        val enumCompanion = companion.nestedObjects.single { it.simpleName == NES("Hidden") }
        enumCompanion.isPrivate.shouldBeTrue()
        enumCompanion.enumCases.map { it.name } shouldContainExactly [NES("A"), NES("B")]
    }

    @Test
    fun `a hidden sealed child keeps the parent sealed and hosts its own hidden children`() {
        val midRef = KTypeRef(PKG, NES("Mid"))
        val mid = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mid"),
            shape = KPlainClass(isSealed = true, sealedSubclasses = [child("SubA"), child("SubB")]),
            isAbstract = true,
            superInterfaces = [SHAPE_REF],
            visibility = KVisibility.INTERNAL,
        )

        fun sub(name: String) = KClassDecl(
            packageName = PKG,
            simpleName = NES(name),
            shape = KPlainClass(),
            superClass = midRef,
            visibility = KVisibility.INTERNAL,
        )
        val shape = sealedShape(child("Circle"), child("Mid"))
        val result = fileWith(PKG, shape, publicChild(), mid, sub("SubA"), sub("SubB")).mapped()

        result.unsupported.shouldBeEmpty()
        result.units.map { it.unit.rootName } shouldContainExactlyInAnyOrder [NES("Circle"), NES("Shape")]
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        val midHosted = Scala3TypeRef(null, NES("Mid"), owner = shapeOwner)
        sealedShapeOf(unit).annotations shouldContain Scala3Annotation(argument = TypeArg(midHosted))
        val companion = unit.objectDef.shouldNotBeNull()
        val hostedMid = companion.nestedClasses.single()
        hostedMid.isPrivate.shouldBeTrue()
        hostedMid.isSealed.shouldBeTrue()
        hostedMid.traitParents shouldContain shapeOwner
        val midCompanion = companion.nestedObjects.single { it.simpleName == NES("Mid") }
        midCompanion.isPrivate.shouldBeTrue()
        midCompanion.nestedClasses.map { it.simpleName } shouldContainExactly [NES("SubA"), NES("SubB")]
        val subA = midCompanion.nestedClasses.first()
        subA.isPrivate.shouldBeTrue()
        subA.classParent shouldEqual midHosted
        val subOwner = Scala3TypeRef(null, NES("Mid"), owner = shapeOwner)
        hostedMid.annotations shouldContain
            Scala3Annotation(argument = TypeArg(Scala3TypeRef(null, NES("SubA"), owner = subOwner)))
    }

    // --- controls: shapes that still refuse ---

    @Test
    fun `a hidden object child with an unrepresentable supertype keeps the refusal`() {
        val badObject = hiddenChild(shape = KObject()).copy(
            superInterfaces = [SHAPE_REF, KTypeRef(PKG, NES("Outer.9Inner"))],
        )
        val result = fileWith(
            PKG,
            sealedShape(KSealedSubclass(KTypeRef(PKG, NES("Hidden")), isObject = true)),
            badObject,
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
    fun `a hidden sealed child whose own child is unrepresentable keeps the refusal`() {
        val mid = hiddenChild(shape = KPlainClass(isSealed = true, sealedSubclasses = [child("Ghost")]))
        val result = fileWith(PKG, sealedShape(child("Hidden")), mid).mapped()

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

    @Test
    fun `a hidden child of a nested sealed interface is hosted in the nested interface's companion`() {
        val nestedRef = KTypeRef(PKG, NES("Builder.WithDate"))
        val hidden = KClassDecl(
            packageName = PKG,
            simpleName = NES("AbstractWithDate"),
            shape = KInterface(),
            superInterfaces = [nestedRef],
            visibility = KVisibility.INTERNAL,
        )
        val withDate = KClassDecl(
            packageName = PKG,
            simpleName = NES("WithDate"),
            shape = KInterface(isSealed = true, sealedSubclasses = [child("AbstractWithDate")]),
        )
        val builder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Builder"),
            shape = KInterface(isSealed = true, sealedSubclasses = [KSealedSubclass(nestedRef, isTopLevel = false)]),
            nested = [withDate],
        )

        val result = fileWith(PKG, builder, hidden).mapped()

        result.unsupported.shouldBeEmpty()
        val objectDef = result.units
            .single { it.unit.rootName == NES("Builder") }
            .unit.objectDef
            .shouldNotBeNull()
        objectDef.nestedClasses
            .single { it.simpleName == NES("WithDate") }
            .isSealed
            .shouldBeTrue()
        val hosted = objectDef.nestedObjects
            .single { it.simpleName == NES("WithDate") }
            .nestedClasses
            .single()
        hosted.simpleName shouldEqual NES("AbstractWithDate")
        hosted.isPrivate.shouldBeTrue()
    }

    @Test
    fun `a child nested in a non-public class is hosted privately in the sealed type's companion`() {
        val format = KClassDecl(
            packageName = PKG,
            simpleName = NES("Format"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            visibility = KVisibility.INTERNAL,
            nested = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Impl"),
                    shape = KPlainClass(),
                    superInterfaces = [SHAPE_REF],
                ),
            ],
        )
        val shape = sealedShape(KSealedSubclass(KTypeRef(PKG, NES("Format.Impl")), isTopLevel = false))

        val result = fileWith(PKG, shape, format).mapped()

        result.unsupported.shouldBeEmpty()
        val unit = result.units.single { it.unit.rootName == NES("Shape") }.unit
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeTrue()
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .map { it.simpleName } shouldContainExactly [NES("Impl")]
    }
}
