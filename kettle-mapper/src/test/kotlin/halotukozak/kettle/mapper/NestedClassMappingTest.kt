package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.TypeArg
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val PKG = NES("arrow.core")

/**
 * Unit-level proof of the companion-object-member nested-class model: a public nested (non-`inner`)
 * class/interface becomes a member of the outer's companion
 * ([halotukozak.kettle.model.scala3.Scala3ObjectDef.nestedClasses]/`nestedObjects`), never a class-body-nested
 * [halotukozak.kettle.model.scala3.Scala3ClassDef].
 *
 * This proves the mapper's own behavior only — [NestedClassShapeAcceptanceTest][halotukozak.kettle.emitter.NestedClassShapeAcceptanceTest]
 * proves the resulting TASTY shape against real scalac, and `NestedSubtypeAcceptanceTest` proves the whole
 * pipeline from real Kotlin source.
 */
class NestedClassMappingTest {
    @Test
    fun `a nested public class becomes a companion nestedClasses entry`() {
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
        )
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(PKG, outer).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        // The placement assertion: Inner lives in the companion's nestedClasses, never as a
        // class-body-nested member of classDef itself.
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .shouldExist { it.simpleName == NES("Inner") }
        unit.classDef
            .shouldNotBeNull()
            .methods
            .filter { it.name.toString().contains("Inner") }
            .shouldBeEmpty()
        // No separate unit/tasty for Inner -- exactly one .tasty for the outer plus every nested class
        // and nested companion.
        result.units.filter { it.unit.rootName == NES("Inner") }.shouldBeEmpty()
        result.units shouldHaveSize 1
    }

    @Test
    fun `a nested data class keeps its case-class synthesis and gets its own companion`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = NES("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = NES("Either"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [left],
        )

        val result = fileWith(PKG, either).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        val nestedLeft = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Left") }
        nestedLeft.isCase.shouldBeTrue()
        nestedLeft.caseAccessors.shouldNotBeEmpty()
        nestedLeft.methods.shouldExist { it.name == NES("copy") }
        nestedLeft.methods.shouldExist { it.name == NES("productArity") }

        val nestedLeftCompanion = unit.objectDef
            .shouldNotBeNull()
            .nestedObjects
            .single { it.simpleName == NES("Left") }
        nestedLeftCompanion.methods.shouldExist { it.name == NES("apply") }
        nestedLeftCompanion.methods.shouldExist { it.name == NES("unapply") }
    }

    @Test
    fun `a non-generic nested data class companion carries the Mirror surface typed by the owner-qualified class`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = NES("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = NES("Either"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [left],
        )

        val result = fileWith(PKG, either).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        val companion = unit.objectDef
            .shouldNotBeNull()
            .nestedObjects
            .single { it.simpleName == NES("Left") }
        // The alias target must be owner-qualified, not a bare top-level `Left`, because the real class
        // is `Either$Left`.
        companion.traitParents shouldEqual listOf(Scala3TypeRef.MIRROR_PRODUCT)
        companion.typeAliases shouldEqual
            listOf(
                Scala3TypeAlias(
                    NES("MirroredMonoType"),
                    Scala3TypeRef(null, NES("Left"), owner = Scala3TypeRef(PKG, NES("Either"))),
                ),
            )
        companion.methods.shouldExist { it.name == NES("fromProduct") }
    }

    @Test
    fun `a companion is still routed to objectDef itself, not nestedClasses`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = NES("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            primaryConstructorVisibility = KVisibility.PRIVATE,
            secondaryConstructors = [KSecondaryConstructor(params = [])],
            nested = [companion],
        )

        val result = fileWith(PKG, widget).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        unit.objectDef.shouldNotBeNull().simpleName shouldEqual NES("Widget")
        // The companion's own members (none here) stay on objectDef itself; nestedClasses carries only the
        // member-less type handle that lets `Widget.Companion` resolve as a type.
        val handle = unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single()
        handle.simpleName shouldEqual NES("Companion")
        handle.methods.shouldBeEmpty()
        handle.values.shouldBeEmpty()
    }

    @Test
    fun `a nested class reference maps to an owner-qualified ref`() {
        val eitherLeft = KTypeRef(PKG, NES("Either.Left"))
        val fn = KFunctionDecl(NES("thing"), eitherLeft)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )

        val result = fileWith(PKG, decl).mapped()
        result.diagnostics.shouldBeEmpty()

        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("thing") }
        val ref = method.returnType
        ref.simpleName shouldEqual NES("Left")
        ref.packageName.shouldBeNull()
        val owner = ref.owner.shouldNotBeNull()
        owner.simpleName shouldEqual NES("Either")
        owner.packageName shouldEqual PKG
    }

    @Test
    fun `a sealed class with nested subclasses is now emitted SEALED with owner-qualified Child arguments`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = NES("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val right = KClassDecl(
            packageName = PKG,
            simpleName = NES("Right"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = NES("Either"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Either.Left")), isTopLevel = false),
                    KSealedSubclass(KTypeRef(PKG, NES("Either.Right")), isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [left, right],
        )

        val result = fileWith(PKG, either).mapped()
        result.diagnostics.shouldBeEmpty()

        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isSealed.shouldBeTrue()
        classDef.annotations shouldHaveSize 2
        classDef.annotations.forAll { annotation ->
            annotation.argument
                .shouldBeInstanceOf<TypeArg>()
                .type.isNested
                .shouldBeTrue()
        }
    }

    @Test
    fun `a sealed class with no Kotlin companion still gets one synthesized to host its nested subclasses`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = NES("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val outcome = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outcome"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Outcome.Left")), isTopLevel = false)],
            ),
            isAbstract = true,
            nested = [left],
        )

        val result = fileWith(PKG, outcome).mapped()
        result.diagnostics.shouldBeEmpty()

        val unit = result.units.single().unit
        unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .shouldExist { it.simpleName == NES("Left") }
        unit.classDef
            .shouldNotBeNull()
            .isSealed
            .shouldBeTrue()
    }

    @Test
    fun `a sealed class with an unmappable nested subclass is still emitted OPEN with a diagnostic`() {
        // A type parameter whose upper bound is a value class declaring its own type parameter is genuinely
        // unrepresentable.
        val unmappableBound = KTypeRef(
            NES("kettle.sample"),
            NES("Box"),
            isValueClass = true,
            typeArguments = [KTypeRef.INT],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val badLeft = KClassDecl(
            packageName = PKG,
            simpleName = NES("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.ANY)],
            typeParameters = [KTypeParam(NES("A"), upperBounds = [unmappableBound])],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = NES("Either"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, NES("Either.Left")), isTopLevel = false)],
            ),
            isAbstract = true,
            nested = [badLeft],
        )

        val result = fileWith(PKG, either).mapped()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isSealed.shouldBeFalse()
        classDef.annotations.shouldBeEmpty()
        result.diagnostics.shouldExist { it.contains("Either") }
    }

    @Test
    fun `a nested ENUM class is hosted in the outer's companion, not emitted as its own unit`() {
        val suit = KClassDecl(
            packageName = PKG,
            simpleName = NES("Suit"),
            shape = KEnumClass(entries = [KEnumEntry(NES("HEARTS"))]),
        )
        val card = KClassDecl(
            packageName = PKG,
            simpleName = NES("Card"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [suit],
        )

        val result = fileWith(PKG, card).mapped()

        result.units shouldHaveSize 1
        result.unsupported.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .nestedClasses
            .single { it.simpleName == NES("Suit") }
            .isEnum
            .shouldBeTrue()
        result.units.singleOrNull { it.unit.rootName == NES("Suit") }.shouldBeNull()
    }

    @Test
    fun `promoting an outer type parameter renames a bound nested 20000 deep on a 256 KiB stack`() {
        val outerParam = NES("T")
        val deepBound = (1..DEPTH).fold(KTypeRef.typeParameter(outerParam)) { argument, _ ->
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [argument])
        }
        val owner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(outerParam, upperBounds = [deepBound])],
        )
        val inner = KClassDecl(
            packageName = PKG,
            simpleName = NES("Inner"),
            shape = KPlainClass(isInner = true, isOuterGeneric = true),
            superClass = KTypeRef.ANY,
            typeParameters = [KTypeParam(outerParam)],
            primaryConstructorParams = [KValueParam(NES("outer"), KTypeRef(PKG, NES("Outer")))],
        )

        onSmallStack(STACK_BYTES) {
            val promoted = promoteOuterTypeParams(owner, inner).typeParameters.first()
            var node = promoted.upperBounds.single()
            var depth = 0
            while (node.typeArguments.isNotEmpty()) {
                node = node.typeArguments.single()
                depth++
            }
            depth shouldEqual DEPTH
            node.isTypeParameterRef.shouldBeTrue()
            node.simpleName.toString() shouldEqual "TOuter"
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
