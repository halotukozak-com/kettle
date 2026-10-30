package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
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
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")

class SealedMappingTest {
    private fun fileWith(vararg classes: KClassDecl): KModule =
        KModule(listOf(KFileDecl(PKG, Name("Fixture.kt"), classes = classes.toList())))

    private fun mapModule(module: KModule) = module.mapped()

    private fun mapOne(vararg classes: KClassDecl): Scala3SourceUnit {
        val result = mapModule(fileWith(*classes))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        return result.units.single().unit
    }

    // --- sealed root/intermediate mapping ---

    @Test
    fun `sealed interface with class children maps to a sealed trait with one type-shaped Child per child`() {
        val circle =
            KClassDecl(
                packageName = PKG,
                simpleName = "Circle",
                shape = KPlainClass(),
                superInterfaces = listOf(KTypeRef(PKG, "Shape")),
            )
        val square =
            KClassDecl(
                packageName = PKG,
                simpleName = "Square",
                shape = KPlainClass(),
                superInterfaces = listOf(KTypeRef(PKG, "Shape")),
            )
        val shape =
            KClassDecl(
                packageName = PKG,
                simpleName = "Shape",
                shape = KInterface(
                    isSealed = true,
                    sealedSubclasses = listOf(
                        KSealedSubclass(KTypeRef(PKG, "Circle")),
                        KSealedSubclass(KTypeRef(PKG, "Square")),
                    ),
                ),
            )
        val result = mapModule(fileWith(shape, circle, square))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == "Shape" }
            .unit.classDef!!
        assertTrue(classDef.isTrait)
        assertTrue(classDef.isSealed)
        assertEquals(listOf(Scala3TypeRef.OBJECT), classDef.traitParents)
        assertEquals(
            listOf(
                Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = Scala3TypeRef(PKG, "Circle")),
                Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = Scala3TypeRef(PKG, "Square")),
            ),
            classDef.annotations,
        )
    }

    @Test
    fun `sealed class with a class child maps to a sealed abstract class`() {
        val num =
            KClassDecl(packageName = PKG, simpleName = "Num", shape = KPlainClass(), superClass = KTypeRef(PKG, "Expr"))
        val expr =
            KClassDecl(
                packageName = PKG,
                simpleName = "Expr",
                shape = KPlainClass(isSealed = true, sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Num")))),
                isAbstract = true,
            )
        val result = mapModule(fileWith(expr, num))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == "Expr" }
            .unit.classDef!!
        assertFalse(classDef.isTrait)
        assertEquals(Scala3TypeRef.OBJECT, classDef.classParent)
        assertTrue(classDef.isSealed)
        assertTrue(classDef.isAbstract)
        assertEquals(
            listOf(Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = Scala3TypeRef(PKG, "Num"))),
            classDef.annotations,
        )
    }

    @Test
    fun `an object child produces a term-shaped Child, never a typeArgument`() {
        val loading =
            KClassDecl(
                packageName = PKG,
                simpleName = "Loading",
                shape = KObject(),
                superInterfaces = listOf(KTypeRef(PKG, "Result")),
            )
        val result_ =
            KClassDecl(
                packageName = PKG,
                simpleName = "Result",
                shape = KInterface(
                    isSealed = true,
                    sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Loading"), isObject = true)),
                ),
            )
        val result = mapModule(fileWith(result_, loading))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val classDef = result.units
            .first { it.unit.rootName == "Result" }
            .unit.classDef!!
        val annotation = classDef.annotations.single()
        assertEquals(PKG, annotation.termArgumentPackage)
        assertEquals("Loading", annotation.termArgumentName)
        assertTrue(annotation.typeArgument == null)
    }

    @Test
    fun `an intermediate sealed node gets its own Child list from the same code path`() {
        val leaf =
            KClassDecl(
                packageName = PKG,
                simpleName = "Leaf",
                shape = KPlainClass(),
                superInterfaces = listOf(KTypeRef(PKG, "Nested")),
            )
        val nested =
            KClassDecl(
                packageName = PKG,
                simpleName = "Nested",
                shape = KInterface(isSealed = true, sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Leaf")))),
                superInterfaces = listOf(KTypeRef(PKG, "Root")),
            )
        val root =
            KClassDecl(
                packageName = PKG,
                simpleName = "Root",
                shape = KInterface(
                    isSealed = true,
                    sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Nested"))),
                ),
            )
        val result = mapModule(fileWith(root, nested, leaf))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val rootDef = result.units
            .first { it.unit.rootName == "Root" }
            .unit.classDef!!
        val nestedDef = result.units
            .first { it.unit.rootName == "Nested" }
            .unit.classDef!!
        assertTrue(rootDef.isSealed)
        assertEquals(
            listOf(Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = Scala3TypeRef(PKG, "Nested"))),
            rootDef.annotations,
        )
        assertTrue(nestedDef.isSealed)
        assertEquals(
            listOf(Scala3Annotation(Scala3TypeRef.CHILD_ANNOTATION, typeArgument = Scala3TypeRef(PKG, "Leaf"))),
            nestedDef.annotations,
        )
    }

    @Test
    fun `a sealed decl with no subclasses is unsealed with a no-subclasses diagnostic`() {
        val shape =
            KClassDecl(
                packageName = PKG,
                simpleName = "Shape",
                shape = KInterface(isSealed = true, sealedSubclasses = emptyList()),
            )
        val result = mapModule(fileWith(shape))
        val unit = result.units.single().unit
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
        assertTrue(result.diagnostics.any { it.contains("no subclasses") }, "diagnostics: ${result.diagnostics}")
    }

    @Test
    fun `a sealed decl with a non-top-level child is unsealed with an exhaustiveness diagnostic`() {
        val shape =
            KClassDecl(
                packageName = PKG,
                simpleName = "Shape",
                shape = KInterface(
                    isSealed = true,
                    sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Circle"), isTopLevel = false)),
                ),
            )
        val result = mapModule(fileWith(shape))
        val unit = result.units.single().unit
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
        assertTrue(result.diagnostics.any { it.contains("exhaustiveness") }, "diagnostics: ${result.diagnostics}")
    }

    @Test
    fun `a non-sealed class maps exactly as before Phase 5`() {
        val plain = KClassDecl(packageName = PKG, simpleName = "Plain", shape = KPlainClass())
        val unit = mapOne(plain)
        assertFalse(unit.classDef!!.isSealed)
        assertTrue(unit.classDef!!.annotations.isEmpty())
    }

    @Test
    fun `abstract class is not sealed maps with isAbstract true, interface stays isAbstract false`() {
        val abstractThing =
            KClassDecl(packageName = PKG, simpleName = "AbstractThing", shape = KPlainClass(), isAbstract = true)
        val abstractUnit = mapOne(abstractThing)
        assertFalse(abstractUnit.classDef!!.isTrait)
        assertTrue(abstractUnit.classDef!!.isAbstract)

        val plainInterface = KClassDecl(packageName = PKG, simpleName = "PlainInterface", shape = KInterface())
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
        val nestedType = KTypeRef(PKG, "Outer.9Inner")
        val badChild =
            KClassDecl(
                packageName = PKG,
                simpleName = "Circle",
                shape = KPlainClass(isData = true),
                primaryConstructorParams = listOf(KValueParam("things", nestedType)),
            )
        val shape =
            KClassDecl(
                packageName = PKG,
                simpleName = "Shape",
                shape = KInterface(
                    isSealed = true,
                    sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Circle"))),
                ),
            )
        val result = mapModule(fileWith(shape, badChild))
        val shapeUnit = result.units.first { it.unit.rootName == "Shape" }.unit
        assertFalse(shapeUnit.classDef!!.isSealed)
        assertTrue(shapeUnit.classDef!!.annotations.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("cannot itself be mapped") },
            "diagnostics: ${result.diagnostics}",
        )
    }

    @Test
    fun `a sealed hierarchy is unsealed when a child is not found anywhere in this module`() {
        val shape =
            KClassDecl(
                packageName = PKG,
                simpleName = "Shape",
                shape = KInterface(isSealed = true, sealedSubclasses = listOf(KSealedSubclass(KTypeRef(PKG, "Ghost")))),
            )
        val result = mapModule(fileWith(shape))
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
        val resultIface = KClassDecl(packageName = PKG, simpleName = "Result", shape = KInterface())
        val loading =
            KClassDecl(
                packageName = PKG,
                simpleName = "Loading",
                shape = KObject(),
                superInterfaces = listOf(KTypeRef(PKG, "Result")),
            )
        val mapped = mapModule(fileWith(resultIface, loading))
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val loadingUnit = mapped.units.first { it.unit.rootName == "Loading" }.unit
        assertEquals(Scala3TypeRef.OBJECT, loadingUnit.objectDef!!.classParent)
        assertEquals(listOf(Scala3TypeRef(PKG, "Result")), loadingUnit.objectDef!!.traitParents)
    }

    @Test
    fun `object extending a sealed class keeps that class as its classParent`() {
        val expr = KClassDecl(packageName = PKG, simpleName = "Expr", shape = KPlainClass())
        val zero =
            KClassDecl(packageName = PKG, simpleName = "Zero", shape = KObject(), superClass = KTypeRef(PKG, "Expr"))
        val mapped = mapModule(fileWith(expr, zero))
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val zeroUnit = mapped.units.first { it.unit.rootName == "Zero" }.unit
        assertEquals(Scala3TypeRef(PKG, "Expr"), zeroUnit.objectDef!!.classParent)
        assertTrue(zeroUnit.objectDef!!.traitParents.isEmpty())
    }

    @Test
    fun `a plain object with no supertypes still maps classParent to java lang Object`() {
        val solo = KClassDecl(packageName = PKG, simpleName = "Solo", shape = KObject())
        val unit = mapOne(solo)
        assertEquals(Scala3TypeRef.OBJECT, unit.objectDef!!.classParent)
    }

    @Test
    fun `a companion object reads its own superClass, not its owner's`() {
        val companion = KClassDecl(packageName = PKG, simpleName = "Companion", shape = KObject(isCompanion = true))
        val foo =
            KClassDecl(
                packageName = PKG,
                simpleName = "Foo",
                shape = KPlainClass(),
                superClass = KTypeRef(PKG, "SomeBase"),
                nested = listOf(companion),
            )
        val mapped = mapModule(fileWith(foo))
        assertTrue(mapped.diagnostics.isEmpty(), "unexpected diagnostics: " + mapped.diagnostics)
        val fooUnit = mapped.units.single().unit
        assertEquals(Scala3TypeRef(PKG, "SomeBase"), fooUnit.classDef!!.classParent)
        assertEquals(Scala3TypeRef.OBJECT, fooUnit.objectDef!!.classParent)
    }

    @Test
    fun `an object with an unrepresentable superClass produces a diagnostic and maps to null`() {
        // An ordinary applied type (List<Int>) and an ordinary dotted nested-class reference are both
        // representable -- use a nested reference with a non-identifier path segment instead, which stays
        // genuinely unrepresentable.
        val badSuper = KTypeRef(PKG, "Outer.9Inner")
        val badObj = KClassDecl(packageName = PKG, simpleName = "BadObj", shape = KObject(), superClass = badSuper)
        val result = mapModule(fileWith(badObj))
        assertTrue(result.units.isEmpty())
        assertTrue(
            result.diagnostics.any { it.contains("nested-class reference") },
            "diagnostics: ${result.diagnostics}",
        )
    }
}
