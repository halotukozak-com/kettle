package dev.kettle.model.scala3

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Scala3TreeTest {
    private val pkg = "kettle.emitted"

    private fun classDef(name: String) =
        Scala3ClassDef(
            packageName = pkg,
            simpleName = name,
            classParent = Scala3TypeRef.OBJECT,
        )

    private fun objectDef(name: String) =
        Scala3ObjectDef(
            packageName = pkg,
            simpleName = name,
        )

    // --- Scala3SourceUnit path derivation (Task 2 behavior bullet 1) ---

    @Test
    fun `tastyPath classPath and moduleClassPath for a companion pair`() {
        val unit = Scala3SourceUnit(pkg, "Pair", classDef("Pair"), objectDef("Pair"))
        assertEquals("kettle/emitted/Pair.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Pair.class", unit.classPath)
        assertEquals($$"kettle/emitted/Pair$.class", unit.moduleClassPath)
    }

    @Test
    fun `moduleClassPath is null without an objectDef and non-null with one`() {
        val classOnly = Scala3SourceUnit(pkg, "Solo", classDef("Solo"), null)
        assertNull(classOnly.moduleClassPath)

        val withObject = Scala3SourceUnit(pkg, "Solo2", classDef("Solo2"), objectDef("Solo2"))
        assertNotNull(withObject.moduleClassPath)
    }

    @Test
    fun `unit with neither classDef nor objectDef is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Empty", null, null)
        }
    }

    @Test
    fun `unit whose classDef rootName disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Foo", classDef("Bar"), null)
        }
    }

    @Test
    fun `unit whose objectDef package disagrees is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3SourceUnit(pkg, "Foo", null, objectDef("Foo").copy(packageName = "other.pkg"))
        }
    }

    // --- Scala3TypeParam defaults ---

    @Test
    fun `Scala3TypeParam defaults to Nothing-Any bounds`() {
        val param = Scala3TypeParam("T")
        assertEquals(Scala3TypeRef.NOTHING, param.lowerBound)
        assertEquals(Scala3TypeRef.ANY, param.upperBound)
        assertEquals(Scala3Variance.INVARIANT, param.variance)
    }

    // --- Scala3ClassDef trait/class invariant ---

    @Test
    fun `trait requires no classParent`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Tr",
                isTrait = true,
                classParent = Scala3TypeRef.OBJECT,
            )
        }
    }

    @Test
    fun `non-trait requires a non-null classParent`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3ClassDef(
                packageName = pkg,
                simpleName = "Cls",
                isTrait = false,
                classParent = null,
            )
        }
    }

    @Test
    fun `a valid trait has no classParent`() {
        val trait = Scala3ClassDef(packageName = pkg, simpleName = "Tr", isTrait = true, classParent = null)
        assertNull(trait.classParent)
    }

    @Test
    fun `a valid class has a classParent`() {
        val cls = classDef("Cls")
        assertNotNull(cls.classParent)
    }

    // --- Scala3TypeRef.dottedName ---

    @Test
    fun `dottedName for a packaged ref is java-lang-Object`() {
        assertEquals("java.lang.Object", Scala3TypeRef.OBJECT.dottedName)
    }

    @Test
    fun `dottedName for a type-parameter ref is the bare name`() {
        assertEquals("T", Scala3TypeRef.typeParam("T").dottedName)
    }

    // --- Scala3DefDef parameter clause distinction ---

    @Test
    fun `no parameter clause means hasParamClause is false`() {
        val defDef = Scala3DefDef(name = "name", returnType = Scala3TypeRef.OBJECT, hasParamClause = false)
        assertFalse(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `empty parameter clause means hasParamClause is true with no params`() {
        val defDef = Scala3DefDef(name = "greet", returnType = Scala3TypeRef.OBJECT, hasParamClause = true)
        assertTrue(defDef.hasParamClause)
        assertTrue(defDef.params.isEmpty())
    }

    @Test
    fun `params without hasParamClause is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            Scala3DefDef(
                name = "bad",
                returnType = Scala3TypeRef.OBJECT,
                params = listOf(Scala3Param("x", Scala3TypeRef.OBJECT)),
                hasParamClause = false,
            )
        }
    }

    // --- Scala3ObjectDef module names ---

    @Test
    fun `moduleValueName is the base name and moduleClassName has a dollar suffix`() {
        val obj = objectDef("Solo")
        assertEquals("Solo", obj.moduleValueName)
        assertEquals($$"Solo$", obj.moduleClassName)
    }

    // --- File layout table rows (interfaces section), one test per row ---

    @Test
    fun `layout row - class Foo yields Foo tasty and Foo class only`() {
        val unit = Scala3SourceUnit(pkg, "Foo", classDef("Foo"), null)
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertNull(unit.moduleClassPath)
    }

    @Test
    fun `layout row - object Foo yields Foo tasty plus Foo class and Foo dollar class`() {
        val unit = Scala3SourceUnit(pkg, "Foo", null, objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals($$"kettle/emitted/Foo$.class", unit.moduleClassPath)
    }

    @Test
    fun `layout row - class Foo plus object Foo share one tasty file`() {
        val unit = Scala3SourceUnit(pkg, "Foo", classDef("Foo"), objectDef("Foo"))
        assertEquals("kettle/emitted/Foo.tasty", unit.tastyPath)
        assertEquals("kettle/emitted/Foo.class", unit.classPath)
        assertEquals($$"kettle/emitted/Foo$.class", unit.moduleClassPath)
        assertTrue(unit.isCompanionPair)
    }

    @Test
    fun `layout row - top-level defs in Tops-kt yield Tops dollar package tasty`() {
        val facade = Scala3ObjectDef(packageName = pkg, simpleName = $$"Tops$package", isSynthetic = true)
        val unit = Scala3SourceUnit(pkg, $$"Tops$package", null, facade)
        assertEquals($$"kettle/emitted/Tops$package.tasty", unit.tastyPath)
        assertEquals($$"kettle/emitted/Tops$package$.class", unit.moduleClassPath)
    }
}
