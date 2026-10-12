package dev.kettle.mapper

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "arrow.core"

private val ANY_REF = KTypeRef("kotlin", "Any")
private val STRING_REF = KTypeRef("kotlin", "String")

/**
 * Unit-level proof of the companion-object-member nested-class model: a public nested (non-`inner`)
 * class/interface becomes a member of the outer's companion object
 * ([dev.kettle.model.scala3.Scala3ObjectDef.nestedClasses]/`nestedObjects`), never a class-body-nested
 * [dev.kettle.model.scala3.Scala3ClassDef].
 *
 * This proves the mapper's own behavior only — [NestedClassShapeAcceptanceTest][dev.kettle.emitter.NestedClassShapeAcceptanceTest]
 * proves the resulting TASTY shape against real scalac, and `NestedSubtypeAcceptanceTest` proves the whole
 * pipeline from real Kotlin source.
 */
class NestedClassMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, "Fixture.kt", classes = classes.toList())))

    private fun mapModule(module: KModule) = module.map()

    @Test
    fun `a nested public class becomes a companion nestedClasses entry`() {
        val inner = KClassDecl(PKG, "Inner", KDeclKind.CLASS, superClass = ANY_REF)
        val outer = KClassDecl(PKG, "Outer", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(inner))

        val result = mapModule(fileWith(outer))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        // The placement assertion: Inner lives in the COMPANION OBJECT's nestedClasses, never as a
        // class-body-nested member of classDef itself.
        assertTrue(unit.objectDef!!.nestedClasses.any { it.simpleName == "Inner" })
        assertTrue(unit.classDef!!.methods.none { it.name.contains("Inner") })
        // No separate unit/tasty for Inner -- exactly one .tasty for the outer plus every nested class
        // and nested companion.
        assertTrue(result.units.none { it.unit.rootName == "Inner" })
        assertEquals(1, result.units.size)
    }

    @Test
    fun `a nested data class keeps its case-class synthesis and gets its own companion`() {
        val left = KClassDecl(
            PKG,
            "Left",
            KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("value", STRING_REF)),
        )
        val either = KClassDecl(PKG, "Either", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(left))

        val result = mapModule(fileWith(either))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        val nestedLeft = unit.objectDef!!.nestedClasses.single { it.simpleName == "Left" }
        assertTrue(nestedLeft.isCase)
        assertTrue(nestedLeft.caseAccessors.isNotEmpty())
        assertTrue(nestedLeft.methods.any { it.name == "copy" })
        assertTrue(nestedLeft.methods.any { it.name == "productArity" })

        val nestedLeftCompanion = unit.objectDef!!.nestedObjects.single { it.simpleName == "Left" }
        assertTrue(nestedLeftCompanion.methods.any { it.name == "apply" })
        assertTrue(nestedLeftCompanion.methods.any { it.name == "unapply" })
    }

    @Test
    fun `a companion is still routed to objectDef itself, not nestedClasses`() {
        val companion = KClassDecl(PKG, "Companion", KDeclKind.OBJECT, isCompanion = true)
        val widget = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(companion))

        val result = mapModule(fileWith(widget))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        assertEquals("Widget", unit.objectDef!!.simpleName)
        // The companion's own members (none here) stay on objectDef itself; nestedClasses carries only the
        // member-less type handle that lets `Widget.Companion` resolve as a type.
        val handle = unit.objectDef!!.nestedClasses.single()
        assertEquals("Companion", handle.simpleName)
        assertTrue(handle.methods.isEmpty())
        assertTrue(handle.values.isEmpty())
    }

    @Test
    fun `a nested class reference maps to an owner-qualified ref`() {
        val eitherLeft = KTypeRef(PKG, "Either.Left")
        val fn = KFunctionDecl("thing", eitherLeft)
        val decl = KClassDecl(PKG, "Widget", KDeclKind.CLASS, superClass = ANY_REF, functions = listOf(fn))

        val result = mapModule(fileWith(decl))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == "thing" }
        val ref = method.returnType
        assertEquals("Left", ref.simpleName)
        assertEquals("", ref.packageName)
        requireNotNull(ref.owner)
        assertEquals("Either", ref.owner!!.simpleName)
        assertEquals(PKG, ref.owner!!.packageName)
    }

    @Test
    fun `a sealed class with nested subclasses is now emitted SEALED with owner-qualified Child arguments`() {
        val left = KClassDecl(
            PKG,
            "Left",
            KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("value", STRING_REF)),
        )
        val right = KClassDecl(
            PKG,
            "Right",
            KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("value", STRING_REF)),
        )
        val either = KClassDecl(
            PKG,
            "Either",
            KDeclKind.CLASS,
            isSealed = true,
            isAbstract = true,
            nested = listOf(left, right),
            sealedSubclasses = listOf(
                KSealedSubclass(KTypeRef(PKG, "Either.Left"), isTopLevel = false),
                KSealedSubclass(KTypeRef(PKG, "Either.Right"), isTopLevel = false),
            ),
        )

        val result = mapModule(fileWith(either))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isSealed)
        assertEquals(2, classDef.annotations.size)
        classDef.annotations.forEach { annotation ->
            requireNotNull(annotation.typeArgument)
            assertTrue(annotation.typeArgument!!.isNested)
        }
    }

    @Test
    fun `a sealed class with no Kotlin companion still gets one synthesized to host its nested subclasses`() {
        val left = KClassDecl(
            PKG,
            "Left",
            KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("value", STRING_REF)),
        )
        val outcome = KClassDecl(
            PKG,
            "Outcome",
            KDeclKind.CLASS,
            isSealed = true,
            isAbstract = true,
            // deliberately no companion object among `nested`
            nested = listOf(left),
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Outcome.Left"), isTopLevel = false)),
        )

        val result = mapModule(fileWith(outcome))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val unit = result.units.single().unit
        requireNotNull(unit.objectDef)
        assertTrue(unit.objectDef!!.nestedClasses.any { it.simpleName == "Left" })
        assertTrue(unit.classDef!!.isSealed)
    }

    @Test
    fun `a sealed class with an unmappable nested subclass is still emitted OPEN with a diagnostic`() {
        // A type parameter with an applied (higher-kinded) upper bound is genuinely unrepresentable --
        // KTypeRef.typeParameter("A", ...) with typeArguments is refused by Scala3TypeMapping.
        val higherKindedBound =
            KTypeRef(packageName = "", simpleName = "F", typeArguments = listOf(ANY_REF), isTypeParameterRef = true)
        val badLeft = KClassDecl(
            PKG,
            "Left",
            KDeclKind.CLASS,
            isData = true,
            primaryConstructorParams = listOf(KValueParam("value", ANY_REF)),
            typeParameters = listOf(KTypeParam("A", upperBounds = listOf(higherKindedBound))),
        )
        val either = KClassDecl(
            PKG,
            "Either",
            KDeclKind.CLASS,
            isSealed = true,
            isAbstract = true,
            nested = listOf(badLeft),
            sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Either.Left"), isTopLevel = false)),
        )

        val result = mapModule(fileWith(either))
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
        val suit = KClassDecl(PKG, "Suit", KDeclKind.ENUM_CLASS, enumEntries = listOf(KEnumEntry("HEARTS")))
        val card = KClassDecl(PKG, "Card", KDeclKind.CLASS, superClass = ANY_REF, nested = listOf(suit))

        val result = mapModule(fileWith(card))

        assertEquals(1, result.units.size)
        assertTrue(
            result.units
                .single()
                .unit.objectDef == null ||
                result.units
                    .single()
                    .unit.objectDef!!
                    .nestedClasses
                    .none { it.simpleName == "Suit" },
        )
        assertEquals(UnsupportedConstruct.NESTED_CLASS, result.unsupported.single().construct)
        assertNull(result.units.singleOrNull { it.unit.rootName == "Suit" })
    }
}
