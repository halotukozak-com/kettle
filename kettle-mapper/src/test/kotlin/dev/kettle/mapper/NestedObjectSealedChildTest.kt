package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.TermOwnerArg
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.dataobj")

/**
 * Mapper-level proof that the "a nested object is not representable" exclusion is narrowed by exactly one
 * case — a nested `object`/`data object` that is a declared sealed-hierarchy child of the class it is
 * declared in — and that every other nested object shape (a non-sealed owner, a sealed owner that does
 * not declare it as a subclass, and a nested `enum class`) keeps the pre-existing `NESTED_CLASS` refusal,
 * unchanged.
 *
 * This proves the mapper's own behavior only — `kettle-tasty-emitter`'s `DataObjectFixtureTest` proves the
 * resulting TASTY shape and real-JVM execution.
 */
class NestedObjectSealedChildTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, NES("Fixture.kt"), classes = classes.toList())])

    private fun sealedBody2(memIsData: Boolean = false): KClassDecl {
        val mem = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mem"),
            shape = KObject(isData = memIsData),
            superClass = KTypeRef(PKG, NES("Body2")),
        )
        val str = KClassDecl(
            packageName = PKG,
            simpleName = NES("Str"),
            shape = KObject(isData = memIsData),
            superClass = KTypeRef(PKG, NES("Body2")),
        )
        return KClassDecl(
            packageName = PKG,
            simpleName = NES("Body2"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Mem")), isObject = true, isTopLevel = false),
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Str")), isObject = true, isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [mem, str],
        )
    }

    @Test
    fun `a nested object sealed child is routed into the parent's companion with a bare name and owner-qualified JVM facade`() {
        val result = fileWith(sealedBody2(memIsData = false)).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef
        requireNotNull(objectDef)
        val mem = objectDef.nestedObjects.single { it.simpleName == NES("Mem") }
        val str = objectDef.nestedObjects.single { it.simpleName == NES("Str") }
        assertFalse(mem.simpleName.toString().contains('.'), "simpleName must be bare, got ${mem.simpleName}")
        assertEquals(NES("Body2"), mem.classParent.simpleName)
        assertEquals(NES("kettle/dataobj/Body2\$Mem"), mem.jvmFacadeInternalName)
        assertEquals(NES("kettle/dataobj/Body2\$Str"), str.jvmFacadeInternalName)
    }

    @Test
    fun `a nested data object sealed child is routed identically to a plain nested object sealed child`() {
        val result = fileWith(sealedBody2(memIsData = true)).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val objectDef = result.units
            .single()
            .unit.objectDef
        requireNotNull(objectDef)
        val mem = objectDef.nestedObjects.single { it.simpleName == NES("Mem") }
        assertEquals(NES("kettle/dataobj/Body2\$Mem"), mem.jvmFacadeInternalName)
        assertEquals(NES("Body2"), mem.classParent.simpleName)
    }

    @Test
    fun `the sealed parent's Child annotations are owner-qualified TERM arguments with bare names`() {
        val result = fileWith(sealedBody2()).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isSealed, "hierarchy should stay sealed")
        assertEquals(2, classDef.annotations.size)
        classDef.annotations.forEach { annotation ->
            val argument = annotation.argument
            require(argument is TermOwnerArg) { "expected an owner-qualified TERM argument, got $annotation" }
            assertTrue(argument.name == NES("Mem") || argument.name == NES("Str"))
            assertFalse(argument.name.toString().contains('.'))
        }
    }

    @Test
    fun `no NESTED_CLASS or SEALED_HIERARCHY_NOT_EMITTABLE diagnostic is produced for the sealed-child module`() {
        val result = fileWith(sealedBody2()).mapped()
        assertTrue(
            result.unsupported.none {
                it.construct == UnsupportedConstruct.NESTED_CLASS ||
                    it.construct == UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE
            },
            "unexpected unsupported entries: ${result.unsupported}",
        )
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isSealed)
    }

    @Test
    fun `a nested object inside a NON-sealed class is still refused NESTED_CLASS with the existing message`() {
        val inner = KClassDecl(packageName = PKG, simpleName = NES("Inner"), shape = KObject())
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(),
            superClass = KTypeRef.ANY,
            nested = [inner],
        )

        val result = fileWith(outer).mapped()

        val entry = result.unsupported.single { it.construct == UnsupportedConstruct.NESTED_CLASS }
        assertTrue(
            entry.reason.contains("not representable"),
            "expected the pre-existing NESTED_CLASS message, got: ${entry.reason}",
        )
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedObjects.none { it.simpleName == NES("Inner") })
    }

    @Test
    fun `a nested object inside a sealed class that is NOT in sealedSubclasses is still refused NESTED_CLASS`() {
        val mem =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Mem"),
                shape = KObject(),
                superClass = KTypeRef(PKG, NES("Body2")),
            )
        val notAChild = KClassDecl(packageName = PKG, simpleName = NES("Extra"), shape = KObject())
        val body2 = KClassDecl(
            packageName = PKG,
            simpleName = NES("Body2"),
            shape = KPlainClass(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, NES("Body2.Mem")), isObject = true, isTopLevel = false),
                ],
            ),
            isAbstract = true,
            nested = [mem, notAChild],
        )

        val result = fileWith(body2).mapped()

        val entry = result.unsupported.single { it.construct == UnsupportedConstruct.NESTED_CLASS }
        assertTrue(
            entry.declarationName.toString().endsWith("Extra"),
            "expected the refusal to name Extra, got: ${entry.declarationName}",
        )
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .nestedObjects
                .none { it.simpleName == NES("Extra") },
        )
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .nestedObjects
                .any { it.simpleName == NES("Mem") },
        )
    }

    @Test
    fun `a nested enum class is still refused NESTED_CLASS`() {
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

        val result = fileWith(card).mapped()

        assertEquals(UnsupportedConstruct.NESTED_CLASS, result.unsupported.single().construct)
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef == null || objectDef.nestedObjects.none { it.simpleName == NES("Suit") })
    }

    @Test
    fun `a nested sealed-child object never carries apply, unapply, copy, or componentN`() {
        val result = fileWith(sealedBody2(memIsData = true)).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")

        val mem = result.units
            .single()
            .unit.objectDef!!
            .nestedObjects
            .single { it.simpleName == NES("Mem") }
        val names = mem.methods.map { it.name }
        assertTrue(
            names.none {
                it == NES("apply") || it == NES("unapply") || it == NES("copy") ||
                    it.startsWith("_")
            },
            "unexpected synthesized members: $names",
        )
    }
}
