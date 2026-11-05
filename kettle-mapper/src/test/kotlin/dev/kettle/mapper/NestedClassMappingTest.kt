package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TypeArg
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = Name("arrow.core")

/**
 * Unit-level proof of the companion-object-member nested-class model: a public nested (non-`inner`)
 * class/interface becomes a member of the outer's companion
 * ([dev.kettle.model.scala3.Scala3ObjectDef.nestedClasses]/`nestedObjects`), never a class-body-nested
 * [dev.kettle.model.scala3.Scala3ClassDef].
 *
 * This proves the mapper's own behavior only — [NestedClassShapeAcceptanceTest][dev.kettle.emitter.NestedClassShapeAcceptanceTest]
 * proves the resulting TASTY shape against real scalac, and `NestedSubtypeAcceptanceTest` proves the whole
 * pipeline from real Kotlin source.
 */
class NestedClassMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())])

    @Test
    fun `a nested public class becomes a companion nestedClasses entry`() {
        val inner =
            KClassDecl(packageName = PKG, simpleName = Name("Inner"), shape = KPlainClass(), superClass = KTypeRef.ANY)
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(outer).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        // The placement assertion: Inner lives in the companion's nestedClasses, never as a
        // class-body-nested member of classDef itself.
        assertTrue(unit.objectDef!!.nestedClasses.any { it.simpleName == Name("Inner") })
        assertTrue(unit.classDef!!.methods.none { it.name.toString().contains("Inner") })
        // No separate unit/tasty for Inner -- exactly one .tasty for the outer plus every nested class
        // and nested companion.
        assertTrue(result.units.none { it.unit.rootName == Name("Inner") })
        assertEquals(1, result.units.size)
    }

    @Test
    fun `a nested data class keeps its case-class synthesis and gets its own companion`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = Name("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = Name("Either"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [left],
        )

        val result = fileWith(either).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        val nestedLeft = unit.objectDef!!.nestedClasses.single { it.simpleName == Name("Left") }
        assertTrue(nestedLeft.isCase)
        assertTrue(nestedLeft.caseAccessors.isNotEmpty())
        assertTrue(nestedLeft.methods.any { it.name == Name("copy") })
        assertTrue(nestedLeft.methods.any { it.name == Name("productArity") })

        val nestedLeftCompanion = unit.objectDef!!.nestedObjects.single { it.simpleName == Name("Left") }
        assertTrue(nestedLeftCompanion.methods.any { it.name == Name("apply") })
        assertTrue(nestedLeftCompanion.methods.any { it.name == Name("unapply") })
    }

    @Test
    fun `a non-generic nested data class companion carries the Mirror surface typed by the owner-qualified class`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = Name("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = Name("Either"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [left],
        )

        val result = fileWith(either).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        val companion = unit.objectDef!!.nestedObjects.single { it.simpleName == Name("Left") }
        // The alias target must be owner-qualified, not a bare top-level `Left`, because the real class
        // is `Either$Left`.
        assertEquals(listOf(Scala3TypeRef.MIRROR_PRODUCT), companion.traitParents)
        assertEquals(
            listOf(
                Scala3TypeAlias(
                    Name("MirroredMonoType"),
                    Scala3TypeRef(null, Name("Left"), owner = Scala3TypeRef(PKG, Name("Either"))),
                ),
            ),
            companion.typeAliases,
        )
        assertTrue(companion.methods.any { it.name == Name("fromProduct") })
    }

    @Test
    fun `a companion is still routed to objectDef itself, not nestedClasses`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = Name("Companion"), shape = KObject(isCompanion = true))
        val widget = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [companion],
        )

        val result = fileWith(widget).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        assertEquals(Name("Widget"), unit.objectDef!!.simpleName)
        // The companion's own members (none here) stay on objectDef itself; nestedClasses carries only the
        // member-less type handle that lets `Widget.Companion` resolve as a type.
        val handle = unit.objectDef!!.nestedClasses.single()
        assertEquals(Name("Companion"), handle.simpleName)
        assertTrue(handle.methods.isEmpty())
        assertTrue(handle.values.isEmpty())
    }

    @Test
    fun `a nested class reference maps to an owner-qualified ref`() {
        val eitherLeft = KTypeRef(PKG, Name("Either.Left"))
        val fn = KFunctionDecl(Name("thing"), eitherLeft)
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = Name("Widget"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            functions = [fn],
        )

        val result = fileWith(decl).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == Name("thing") }
        val ref = method.returnType
        assertEquals(Name("Left"), ref.simpleName)
        assertNull(ref.packageName)
        requireNotNull(ref.owner)
        assertEquals(Name("Either"), ref.owner!!.simpleName)
        assertEquals(PKG, ref.owner!!.packageName)
    }

    @Test
    fun `a sealed class with nested subclasses is now emitted SEALED with owner-qualified Child arguments`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = Name("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.STRING)],
        )
        val right = KClassDecl(
            packageName = PKG,
            simpleName = Name("Right"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.STRING)],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = Name("Either"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, Name("Either.Left")), isTopLevel = false),
                    KSealedSubclass(KTypeRef(PKG, Name("Either.Right")), isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [left, right],
        )

        val result = fileWith(either).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isSealed)
        assertEquals(2, classDef.annotations.size)
        classDef.annotations.forEach { annotation ->
            val argument = annotation.argument
            require(argument is TypeArg)
            assertTrue(argument.type.isNested)
        }
    }

    @Test
    fun `a sealed class with no Kotlin companion still gets one synthesized to host its nested subclasses`() {
        val left = KClassDecl(
            packageName = PKG,
            simpleName = Name("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.STRING)],
        )
        val outcome = KClassDecl(
            packageName = PKG,
            simpleName = Name("Outcome"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Outcome.Left")), isTopLevel = false)],
            ),
            isAbstract = true,
            nested = [left],
        )

        val result = fileWith(outcome).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        requireNotNull(unit.objectDef)
        assertTrue(unit.objectDef!!.nestedClasses.any { it.simpleName == Name("Left") })
        assertTrue(unit.classDef!!.isSealed)
    }

    @Test
    fun `a sealed class with an unmappable nested subclass is still emitted OPEN with a diagnostic`() {
        // A type parameter with an applied (higher-kinded) upper bound is genuinely unrepresentable --
        // KTypeRef.typeParameter("A", ...) with typeArguments is refused by Scala3TypeMapping.
        val higherKindedBound =
            KTypeRef(
                packageName = null,
                simpleName = Name("F"),
                typeArguments = [KTypeRef.ANY],
                isTypeParameterRef = true,
            )
        val badLeft = KClassDecl(
            packageName = PKG,
            simpleName = Name("Left"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("value"), KTypeRef.ANY)],
            typeParameters = [KTypeParam(Name("A"), upperBounds = [higherKindedBound])],
        )
        val either = KClassDecl(
            packageName = PKG,
            simpleName = Name("Either"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Either.Left")), isTopLevel = false)],
            ),
            isAbstract = true,
            nested = [badLeft],
        )

        val result = fileWith(either).mapped()
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertFalse(classDef.isSealed)
        assertTrue(classDef.annotations.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("Either") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `a nested ENUM class is still refused with a registry diagnostic`() {
        val suit = KClassDecl(
            packageName = PKG,
            simpleName = Name("Suit"),
            shape = KEnumClass(entries = [KEnumEntry(Name("HEARTS"))]),
        )
        val card = KClassDecl(
            packageName = PKG,
            simpleName = Name("Card"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [suit],
        )

        val result = fileWith(card).mapped()

        assertEquals(1, result.units.size)
        assertTrue(
            result.units
                .single()
                .unit.objectDef == null ||
                result.units
                    .single()
                    .unit.objectDef!!
                    .nestedClasses
                    .none { it.simpleName == Name("Suit") },
        )
        assertEquals(UnsupportedConstruct.NESTED_CLASS, result.unsupported.single().construct)
        assertNull(result.units.singleOrNull { it.unit.rootName == Name("Suit") })
    }
}
