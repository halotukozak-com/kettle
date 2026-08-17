package dev.kettle.plugin

import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KVariance
import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Drives every assertion through [KettleCompilation.compile] so it runs against IR a **real** kotlinc
 * produced, never a hand-built fragment (03-04 Task 2).
 */
class IrModuleExtractorTest {
    private fun extract(
        fileName: String,
        source: String,
    ): KFileDecl {
        val result = KettleCompilation.compile(fileName to source)
        check(result.success) { "compilation failed:\n" + result.messages }
        return result.extractedModules
            .single()
            .files
            .single { it.fileName == fileName }
    }

    @Test
    fun `a class in a package is extracted with its package, file name and kind`() {
        val file = extract("Foo.kt", "package a.b\nclass Foo")
        assertEquals("a.b", file.packageName)
        assertEquals("Foo.kt", file.fileName)
        val foo = file.classes.single()
        assertEquals("Foo", foo.simpleName)
        assertEquals(KDeclKind.CLASS, foo.kind)
        // Measured: a class with NO declared supertype gets an explicit `kotlin.Any` in IR.
        assertEquals("kotlin.Any", foo.superClass?.dottedName)
    }

    @Test
    fun `an interface is extracted as INTERFACE and a class implementing it lists it as a super-interface`() {
        val file =
            extract(
                "Bar.kt",
                """
                package t
                interface Bar
                class Baz : Bar
                """.trimIndent(),
            )
        val bar = file.classes.single { it.simpleName == "Bar" }
        assertEquals(KDeclKind.INTERFACE, bar.kind)
        assertNull(bar.superClass)

        val baz = file.classes.single { it.simpleName == "Baz" }
        assertEquals(listOf("Bar"), baz.superInterfaces.map { it.simpleName })
        // Measured: a class with an interface-only supertype list has no explicit `kotlin.Any` entry in
        // IR at all (it is implied transitively through Bar) — superClass is null, not a phantom Any.
        // A class declaring NO supertype at all (see the `class Foo` case above) is the one that gets an
        // explicit Any placeholder.
        assertNull(baz.superClass)
    }

    @Test
    fun `superClass and superInterfaces are partitioned correctly regardless of declaration order`() {
        // M1 declared FIRST so a wrong `superTypes[0]` assumption would fail this test (Pitfall C).
        val file =
            extract(
                "Sub.kt",
                """
                package t
                interface M1
                open class Base
                class Sub : M1, Base()
                """.trimIndent(),
            )
        val sub = file.classes.single { it.simpleName == "Sub" }
        assertEquals("Base", sub.superClass?.simpleName)
        assertEquals(listOf("M1"), sub.superInterfaces.map { it.simpleName })
    }

    @Test
    fun `declaration-site variance survives extraction for out, in and invariant type parameters`() {
        val file =
            extract(
                "Variance.kt",
                """
                class Box<out A>
                class Sink<in A>
                class Inv<A>
                """.trimIndent(),
            )
        assertEquals(
            KVariance.OUT,
            file.classes
                .single { it.simpleName == "Box" }
                .typeParameters
                .single()
                .variance,
        )
        assertEquals(
            KVariance.IN,
            file.classes
                .single { it.simpleName == "Sink" }
                .typeParameters
                .single()
                .variance,
        )
        assertEquals(
            KVariance.INVARIANT,
            file.classes
                .single { it.simpleName == "Inv" }
                .typeParameters
                .single()
                .variance,
        )
    }

    @Test
    fun `a plain object is OBJECT and not a companion`() {
        val file = extract("Solo.kt", "object Solo")
        val solo = file.classes.single()
        assertEquals(KDeclKind.OBJECT, solo.kind)
        assertEquals(false, solo.isCompanion)
    }

    @Test
    fun `a companion object is nested, OBJECT-kinded and marked companion, reachable via KClassDecl-companion`() {
        val file =
            extract(
                "Host.kt",
                """
                class Host {
                    companion object
                }
                """.trimIndent(),
            )
        val host = file.classes.single { it.simpleName == "Host" }
        val companion = host.companion
        assertTrue(companion != null, "expected a companion nested inside Host")
        assertEquals(KDeclKind.OBJECT, companion!!.kind)
        assertTrue(companion.isCompanion)
        assertTrue(host.nested.contains(companion))
    }

    @Test
    fun `top-level functions and properties are extracted directly and not nested in any class`() {
        val file =
            extract(
                "Tops.kt",
                """
                fun topFun(x: Int): Int = x
                val topVal: Int = 2
                """.trimIndent(),
            )
        assertEquals(listOf("topFun"), file.topLevelFunctions.map { it.name })
        assertEquals(listOf("topVal"), file.topLevelProperties.map { it.name })
        assertTrue(file.hasTopLevelDeclarations)
        assertTrue(
            file.classes.none { it.simpleName.endsWith("Kt") },
            "no facade class may appear at this point in the pipeline; classes were: " +
                file.classes.map { it.simpleName },
        )
    }

    @Test
    fun `a member function only sees Regular parameters, and an extension receiver is recorded as skipped`() {
        val file =
            extract(
                "Ext.kt",
                """
                class Widget {
                    fun member(a: Int, b: Int): Int = a + b
                }
                fun Int.ext(): Int = this
                """.trimIndent(),
            )
        val member =
            file.classes
                .single()
                .functions
                .single { it.name == "member" }
        assertEquals(listOf("a", "b"), member.valueParameters.map { it.name })
        assertTrue(member.skippedParameterKinds.isEmpty())
        assertTrue(!member.isOutOfScope)

        val ext = file.topLevelFunctions.single { it.name == "ext" }
        assertEquals(listOf("ExtensionReceiver"), ext.skippedParameterKinds)
        assertTrue(ext.isOutOfScope)
        assertTrue(ext.valueParameters.isEmpty())
    }

    @Test
    fun `a zero-parameter function still has a parameter clause, and var vs val controls isMutable`() {
        val file =
            extract(
                "Greet.kt",
                """
                class Person {
                    var mutableName: String = "a"
                    val fixedName: String = "b"
                    fun greet(): String = "hi"
                }
                """.trimIndent(),
            )
        val person = file.classes.single()
        val greet = person.functions.single { it.name == "greet" }
        assertTrue(greet.hasParameterClause)
        assertTrue(greet.valueParameters.isEmpty())

        assertTrue(person.properties.single { it.name == "mutableName" }.isMutable)
        assertTrue(!person.properties.single { it.name == "fixedName" }.isMutable)
    }

    @Test
    fun `a nested non-companion class is attached to its owner, not to the file`() {
        val file =
            extract(
                "Outer.kt",
                """
                class Outer {
                    class Inner
                }
                """.trimIndent(),
            )
        assertTrue(file.classes.none { it.simpleName == "Inner" })
        val outer = file.classes.single { it.simpleName == "Outer" }
        assertEquals(listOf("Inner"), outer.nested.map { it.simpleName })
        assertTrue(!outer.nested.single().isCompanion)
    }

    @Test
    fun `generic classes carry declaration-site type parameters through to KTypeRef type-parameter refs`() {
        val file =
            extract(
                "Generic.kt",
                """
                class Wrapper<T>(val value: T)
                """.trimIndent(),
            )
        val wrapper = file.classes.single()
        assertEquals("T", wrapper.typeParameters.single().name)
        val valueProp = wrapper.properties.single { it.name == "value" }
        assertTrue(valueProp.type.isTypeParameterRef)
        assertEquals("T", valueProp.type.simpleName)
    }
}
