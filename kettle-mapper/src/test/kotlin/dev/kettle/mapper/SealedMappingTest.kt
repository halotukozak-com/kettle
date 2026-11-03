package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.scala3.Scala3Annotation
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.TermPackageArg
import dev.kettle.model.scala3.TypeArg
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val PKG = Name("kettle.sample")

class SealedMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule([KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())])

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = fileWith(*classes).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    // --- sealed root/intermediate mapping ---

    @Test
    fun `sealed interface with class children maps to a sealed trait with one type-shaped Child per child`() {
        val circle = KClassDecl(
            packageName = PKG,
            simpleName = Name("Circle"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, Name("Shape"))],
        )
        val square = KClassDecl(
            packageName = PKG,
            simpleName = Name("Square"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, Name("Shape"))],
        )
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = Name("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [
                    KSealedSubclass(KTypeRef(PKG, Name("Circle"))),
                    KSealedSubclass(KTypeRef(PKG, Name("Square"))),
                ],
            ),
        )
        val result = fileWith(shape, circle, square).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == Name("Shape") }
            .unit.classDef!!
        assertTrue(classDef.isTrait)
        assertTrue(classDef.isSealed)
        assertEquals(listOf(Scala3TypeRef.OBJECT), classDef.traitParents)
        assertEquals(
            listOf(
                Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, Name("Circle")))),
                Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, Name("Square")))),
            ),
            classDef.annotations,
        )
    }

    @Test
    fun `sealed class with a class child maps to a sealed abstract class`() {
        val num =
            KClassDecl(
                packageName = PKG,
                simpleName = Name("Num"),
                shape = KPlainClass(),
                superClass = KTypeRef(PKG, Name("Expr")),
            )
        val expr = KClassDecl(
            packageName = PKG,
            simpleName = Name("Expr"),
            shape = KPlainClass(isSealed = true, sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Num")))]),
            isAbstract = true,
        )
        val result = fileWith(expr, num).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == Name("Expr") }
            .unit.classDef!!
        assertFalse(classDef.isTrait)
        assertEquals(Scala3TypeRef.OBJECT, classDef.classParent)
        assertTrue(classDef.isSealed)
        assertTrue(classDef.isAbstract)
        assertEquals(
            listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, Name("Num"))))),
            classDef.annotations,
        )
    }

    @Test
    fun `an object child produces a term-shaped Child, never a typeArgument`() {
        val loading = KClassDecl(
            packageName = PKG,
            simpleName = Name("Loading"),
            shape = KObject(),
            superInterfaces = [KTypeRef(PKG, Name("Result"))],
        )
        val result_ = KClassDecl(
            packageName = PKG,
            simpleName = Name("Result"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Loading")), isObject = true)],
            ),
        )
        val result = fileWith(result_, loading).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == Name("Result") }
            .unit.classDef!!
        val annotation = classDef.annotations.single()
        assertEquals(TermPackageArg(PKG, Name("Loading")), annotation.argument)
    }

    @Test
    fun `an intermediate sealed node gets its own Child list from the same code path`() {
        val leaf = KClassDecl(
            packageName = PKG,
            simpleName = Name("Leaf"),
            shape = KPlainClass(),
            superInterfaces = [KTypeRef(PKG, Name("Nested"))],
        )
        val nested = KClassDecl(
            packageName = PKG,
            simpleName = Name("Nested"),
            shape = KInterface(isSealed = true, sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Leaf")))]),
            superInterfaces = [KTypeRef(PKG, Name("Root"))],
        )
        val root = KClassDecl(
            packageName = PKG,
            simpleName = Name("Root"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Nested")))],
            ),
        )
        val result = fileWith(root, nested, leaf).mapped()
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val rootDef = result.units
            .first { it.unit.rootName == Name("Root") }
            .unit.classDef!!
        val nestedDef = result.units
            .first { it.unit.rootName == Name("Nested") }
            .unit.classDef!!
        assertTrue(rootDef.isSealed)
        assertEquals(
            listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, Name("Nested"))))),
            rootDef.annotations,
        )
        assertTrue(nestedDef.isSealed)
        assertEquals(
            listOf(Scala3Annotation(argument = TypeArg(Scala3TypeRef(PKG, Name("Leaf"))))),
            nestedDef.annotations,
        )
    }

    @Test
    fun `a sealed decl with no subclasses is unsealed with a no-subclasses diagnostic`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = Name("Shape"),
            shape = KInterface(isSealed = true, sealedSubclasses = []),
        )
        val result = fileWith(shape).mapped()
        val unit = result.units.single().unit
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
        assertTrue(result.diagnostics.any { it.contains("no subclasses") }, "diagnostics: ${result.diagnostics}")
    }

    @Test
    fun `a sealed decl with a non-top-level child is unsealed with an exhaustiveness diagnostic`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = Name("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Circle")), isTopLevel = false)],
            ),
        )
        val result = fileWith(shape).mapped()
        val unit = result.units.single().unit
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
        assertTrue(result.diagnostics.any { it.contains("exhaustiveness") }, "diagnostics: ${result.diagnostics}")
    }

    @Test
    fun `a non-sealed class maps exactly as before Phase 5`() {
        val plain = KClassDecl(packageName = PKG, simpleName = Name("Plain"), shape = KPlainClass())
        val unit = mapOne(plain)
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
    }

    @Test
    fun `abstract class is not sealed maps with isAbstract true, interface stays isAbstract false`() {
        val abstractThing =
            KClassDecl(packageName = PKG, simpleName = Name("AbstractThing"), shape = KPlainClass(), isAbstract = true)
        val abstractUnit = mapOne(abstractThing)
        assertFalse(abstractUnit.classDef!!.isTrait)
        assertTrue(abstractUnit.classDef!!.isAbstract)

        val plainInterface = KClassDecl(packageName = PKG, simpleName = Name("PlainInterface"), shape = KInterface())
        val interfaceUnit = mapOne(plainInterface)
        assertTrue(interfaceUnit.classDef!!.isTrait)
        assertFalse(interfaceUnit.classDef!!.isAbstract)
    }

    @Test
    fun `a sealed hierarchy is unsealed when a top-level child itself fails to map`() {
        // An ordinary applied type (List<Int>) and an ordinary dotted nested-class reference (Outer.Inner)
        // are both representable -- this fixture is top-level Circle failing to map for an unrelated
        // reason (a still-unrepresentable ctor param type), not a nested-position refusal; see the
        // "non-top-level child" test above for that.
        val nestedType = KTypeRef(PKG, Name("Outer.9Inner"))
        val badChild = KClassDecl(
            packageName = PKG,
            simpleName = Name("Circle"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [KValueParam(Name("things"), nestedType)],
        )
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = Name("Shape"),
            shape = KInterface(
                isSealed = true,
                sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Circle")))],
            ),
        )
        val result = fileWith(shape, badChild).mapped()
        val shapeUnit = result.units.first { it.unit.rootName == Name("Shape") }.unit
        assertFalse(shapeUnit.classDef!!.isSealed)
        assertTrue(shapeUnit.classDef!!.annotations.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("cannot itself be mapped") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `a sealed hierarchy is unsealed when a child is not found anywhere in this module`() {
        val shape = KClassDecl(
            packageName = PKG,
            simpleName = Name("Shape"),
            shape = KInterface(isSealed = true, sealedSubclasses = [KSealedSubclass(KTypeRef(PKG, Name("Ghost")))]),
        )
        val result = fileWith(shape).mapped()
        val unit = result.units.single().unit
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(
            result.diagnostics.any { it.contains("cannot itself be mapped") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    // --- object subtypes ---

    @Test
    fun `object extending a sealed interface keeps java lang Object as classParent`() {
        val resultIface = KClassDecl(packageName = PKG, simpleName = Name("Result"), shape = KInterface())
        val loading = KClassDecl(
            packageName = PKG,
            simpleName = Name("Loading"),
            shape = KObject(),
            superInterfaces = [KTypeRef(PKG, Name("Result"))],
        )
        val mapped = fileWith(resultIface, loading).mapped()
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val loadingUnit = mapped.units.first { it.unit.rootName == Name("Loading") }.unit
        assertEquals(Scala3TypeRef.OBJECT, loadingUnit.objectDef!!.classParent)
        assertEquals(listOf(Scala3TypeRef(PKG, Name("Result"))), loadingUnit.objectDef!!.traitParents)
    }

    @Test
    fun `object extending a sealed class keeps that class as its classParent`() {
        val expr = KClassDecl(packageName = PKG, simpleName = Name("Expr"), shape = KPlainClass())
        val zero =
            KClassDecl(
                packageName = PKG,
                simpleName = Name("Zero"),
                shape = KObject(),
                superClass = KTypeRef(PKG, Name("Expr")),
            )
        val mapped = fileWith(expr, zero).mapped()
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val zeroUnit = mapped.units.first { it.unit.rootName == Name("Zero") }.unit
        assertEquals(Scala3TypeRef(PKG, Name("Expr")), zeroUnit.objectDef!!.classParent)
        assertTrue(zeroUnit.objectDef!!.traitParents.isEmpty())
    }

    @Test
    fun `a plain object with no supertypes still maps classParent to java lang Object`() {
        val solo = KClassDecl(packageName = PKG, simpleName = Name("Solo"), shape = KObject())
        val unit = mapOne(solo)
        assertEquals(Scala3TypeRef.OBJECT, unit.objectDef!!.classParent)
    }

    @Test
    fun `a companion reads its own superClass, not its owner's`() {
        val companion =
            KClassDecl(packageName = PKG, simpleName = Name("Companion"), shape = KObject(isCompanion = true))
        val foo = KClassDecl(
            packageName = PKG,
            simpleName = Name("Foo"),
            shape = KPlainClass(),
            superClass = KTypeRef(PKG, Name("SomeBase")),
            nested = listOf(companion),
        )
        val mapped = fileWith(foo).mapped()
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val fooUnit = mapped.units.single().unit
        assertEquals(Scala3TypeRef(PKG, Name("SomeBase")), fooUnit.classDef!!.classParent)
        assertEquals(Scala3TypeRef.OBJECT, fooUnit.objectDef!!.classParent)
    }

    @Test
    fun `an object with an unrepresentable superClass produces a diagnostic and maps to null`() {
        // An ordinary applied type (List<Int>) and an ordinary dotted nested-class reference are both
        // representable -- use a nested reference with a non-identifier path segment instead, which stays
        // genuinely unrepresentable.
        val badSuper = KTypeRef(PKG, Name("Outer.9Inner"))
        val badObj =
            KClassDecl(packageName = PKG, simpleName = Name("BadObj"), shape = KObject(), superClass = badSuper)
        val result = fileWith(badObj).mapped()
        assertTrue(result.units.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }
}
