package dev.kettle.plugin

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVariance
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleCompilationResult
import dev.kettle.plugin.support.contextParametersFlagArgs
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Drives every assertion through [KettleCompilation.compile] so it runs against IR a **real** kotlinc
 * produced, never a hand-built fragment.
 */
//language=kotlin
private val STAR_SOURCE = """
    package starfix
    class Crate<out T>(val item: T)
    class Sink<in T> { fun accept(value: T): Int = 1 }
    class Shelf<T>(val item: T)
    class Labelled<out T : CharSequence>(val label: T)
    class StarProbe {
        fun crate(c: Crate<*>): Int = 1
        fun sink(s: Sink<*>): Int = 2
        fun shelf(s: Shelf<*>): Int = 3
        fun labelled(l: Labelled<*>): Int = 4
        fun list(xs: List<*>): Int = 5
    }
""".trimIndent()

class IrModuleExtractorTest {
    private fun extract(
        fileName: String,
        source: String,
        extraArgs: List<String> = []
    ): KFileDecl {
        val result = KettleCompilation.compile(fileName to source, extraArgs = extraArgs)
        check(result.success) { "compilation failed:\n" + result.messages }
        return result.extractedModules
            .single()
            .files
            .single { it.fileName == NES(fileName) }
    }

    @Test
    fun `a class in a package is extracted with its package, file name and kind`() {
        //language=kotlin
        val fooSource = """
            package a.b
            class Foo
        """.trimIndent()
        val file = extract("Foo.kt", fooSource)
        assertEquals(NES("a.b"), file.packageName)
        assertEquals(NES("Foo.kt"), file.fileName)
        val foo = file.classes.single()
        assertEquals(NES("Foo"), foo.simpleName)
        assertEquals(KDeclKind.CLASS, foo.kind)
        // Measured: a class with NO declared supertype gets an explicit `kotlin.Any` in IR.
        assertEquals(NES("kotlin.Any"), foo.superClass?.dottedName)
    }

    @Test
    fun `an interface is extracted as INTERFACE and a class implementing it lists it as a super-interface`() {
        val file = extract(
            "Bar.kt",
            //language=kotlin
            """
            package t
            interface Bar
            class Baz : Bar
            """.trimIndent(),
        )
        val bar = file.classes.single { it.simpleName == NES("Bar") }
        assertEquals(KDeclKind.INTERFACE, bar.kind)
        assertNull(bar.superClass)

        val baz = file.classes.single { it.simpleName == NES("Baz") }
        assertEquals(listOf(NES("Bar")), baz.superInterfaces.map { it.simpleName })
        // Measured: a class with an interface-only supertype list has no explicit `kotlin.Any` entry in
        // IR at all (it is implied transitively through Bar) — superClass is null, not a phantom Any.
        // A class declaring NO supertype at all (see the `class Foo` case above) is the one that gets an
        // explicit Any placeholder.
        assertNull(baz.superClass)
    }

    @Test
    fun `superClass and superInterfaces are partitioned correctly regardless of declaration order`() {
        // M1 declared FIRST so a wrong `superTypes[0]` assumption would fail this test (Pitfall C).
        val file = extract(
            "Sub.kt",
            //language=kotlin
            """
            package t
            interface M1
            open class Base
            class Sub : M1, Base()
            """.trimIndent(),
        )
        val sub = file.classes.single { it.simpleName == NES("Sub") }
        assertEquals(NES("Base"), sub.superClass?.simpleName)
        assertEquals(listOf(NES("M1")), sub.superInterfaces.map { it.simpleName })
    }

    @Test
    fun `declaration-site variance survives extraction for out, in and invariant type parameters`() {
        val file = extract(
            "Variance.kt",
            //language=kotlin
            """
            class Box<out A>
            class Sink<in A>
            class Inv<A>
            """.trimIndent(),
        )
        assertEquals(
            KVariance.OUT,
            file.classes
                .single { it.simpleName == NES("Box") }
                .typeParameters
                .single()
                .variance,
        )
        assertEquals(
            KVariance.IN,
            file.classes
                .single { it.simpleName == NES("Sink") }
                .typeParameters
                .single()
                .variance,
        )
        assertEquals(
            KVariance.INVARIANT,
            file.classes
                .single { it.simpleName == NES("Inv") }
                .typeParameters
                .single()
                .variance,
        )
    }

    private fun starProbeParamType(fn: String): KTypeRef {
        val file = extract("StarFix.kt", STAR_SOURCE)
        return file.classes
            .single { it.simpleName == NES("StarProbe") }
            .functions
            .single { it.name == NES(fn) }
            .valueParameters
            .single()
            .type
    }

    @Test
    fun `a star projection against an unbounded covariant parameter keeps its slot as kotlin Any on the IR path`() {
        val ref = starProbeParamType("crate")

        assertEquals(NES("Crate"), ref.simpleName)
        assertEquals(
            listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any"))),
            ref.typeArguments,
        )
    }

    @Test
    fun `a star projection against a contravariant parameter keeps its slot as kotlin Nothing on the IR path`() {
        val ref = starProbeParamType("sink")

        assertEquals(NES("Sink"), ref.simpleName)
        assertEquals(
            listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing"))),
            ref.typeArguments,
        )
    }

    @Test
    fun `a star projection against an invariant parameter is still dropped, no single type is sound for it on the IR path`() {
        val ref = starProbeParamType("shelf")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
    }

    @Test
    fun `a star projection against an explicitly bounded covariant parameter is still dropped on the IR path`() {
        val ref = starProbeParamType("labelled")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
    }

    @Test
    fun `a star projection on a kotlin stdlib type is still dropped on the IR path`() {
        val ref = starProbeParamType("list")

        assertEquals(emptyList<KTypeRef>(), ref.typeArguments)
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
        val file = extract(
            "Host.kt",
            //language=kotlin
            """
            class Host {
                companion object
            }
            """.trimIndent(),
        )
        val host = file.classes.single { it.simpleName == NES("Host") }
        val companion = host.companion
        assertTrue(companion != null, "expected a companion nested inside Host")
        assertEquals(KDeclKind.OBJECT, companion!!.kind)
        assertTrue(companion.isCompanion)
        assertTrue(host.nested.contains(companion))
    }

    @Test
    fun `FIDELITY-09 -- a companion's own function records the real dollar-joined internal name, not the outer's`() {
        // Before this fix, `classInternalName` was computed as if EVERY extracted class were top-level --
        // a companion's own function recorded jvmOwnerInternalName="kettle/sample/Companion" (missing the
        // `Point$` prefix kotlinc's real nested-class naming needs), a real, reproduced NoSuchMethodError
        // building examples/arrow-showcase end to end (2026-08-28).
        val file = extract(
            "Point.kt",
            //language=kotlin
            """
            package kettle.sample

            class Point {
                companion object {
                    fun origin(): Point = Point()
                }
            }
            """.trimIndent(),
        )
        val point = file.classes.single { it.simpleName == NES("Point") }
        val companion = requireNotNull(point.companion)
        val origin = companion.functions.single { it.name == NES("origin") }
        assertEquals(
            NES($$"kettle/sample/Point$Companion"),
            origin.jvmOwnerInternalName,
            "a companion's own function must record the real, nested, dollar-joined host name",
        )
    }

    @Test
    fun `top-level functions and properties are extracted directly and not nested in any class`() {
        val file = extract(
            "Tops.kt",
            //language=kotlin
            """
            fun topFun(x: Int): Int = x
            val topVal: Int = 2
            """.trimIndent(),
        )
        assertEquals(listOf(NES("topFun")), file.topLevelFunctions.map { it.name })
        assertEquals(listOf(NES("topVal")), file.topLevelProperties.map { it.name })
        assertTrue(file.hasTopLevelDeclarations)
        assertTrue(
            file.classes.none { it.simpleName.toString().endsWith("Kt") },
            "no facade class may appear at this point in the pipeline; classes were: " +
                file.classes.map { it.simpleName },
        )
    }

    @Test
    fun `a member function only sees Regular parameters, and an extension receiver is now populated instead of skipped`() {
        // IrParameterKind.ExtensionReceiver is now represented via KFunctionDecl.extensionReceiver instead
        // of being routed into skippedParameterKinds -- see the dedicated `extension functions` section
        // below for the full behavior matrix.
        val file = extract(
            "Ext.kt",
            //language=kotlin
            """
            class Widget {
                fun member(a: Int, b: Int): Int = a + b
            }
            fun Int.ext(): Int = this
            """.trimIndent(),
        )
        val member = file.classes
            .single()
            .functions
            .single { it.name == NES("member") }
        assertEquals(listOf(NES("a"), NES("b")), member.valueParameters.map { it.name })
        assertTrue(member.skippedParameterKinds.isEmpty())
        assertTrue(!member.isOutOfScope)

        val ext = file.topLevelFunctions.single { it.name == NES("ext") }
        assertTrue(ext.skippedParameterKinds.isEmpty())
        assertTrue(!ext.isOutOfScope)
        assertTrue(ext.valueParameters.isEmpty())
        assertTrue(ext.isExtension)
        assertEquals(NES("kotlin.Int"), ext.extensionReceiver?.type?.dottedName)
    }

    @Test
    fun `a zero-parameter function still has a parameter clause, and var vs val controls isMutable`() {
        val file = extract(
            "Greet.kt",
            //language=kotlin
            """
            class Person {
                var mutableName: String = "a"
                val fixedName: String = "b"
                fun greet(): String = "hi"
            }
            """.trimIndent(),
        )
        val person = file.classes.single()
        val greet = person.functions.single { it.name == NES("greet") }
        assertTrue(greet.hasParameterClause)
        assertTrue(greet.valueParameters.isEmpty())

        assertTrue(person.properties.single { it.name == NES("mutableName") }.isMutable)
        assertTrue(!person.properties.single { it.name == NES("fixedName") }.isMutable)
    }

    @Test
    fun `a nested non-companion class is attached to its owner, not to the file`() {
        val file = extract(
            "Outer.kt",
            //language=kotlin
            """
            class Outer {
                class Inner
            }
            """.trimIndent(),
        )
        assertTrue(file.classes.none { it.simpleName == NES("Inner") })
        val outer = file.classes.single { it.simpleName == NES("Outer") }
        assertEquals(listOf(NES("Inner")), outer.nested.map { it.simpleName })
        assertTrue(!outer.nested.single().isCompanion)
    }

    @Test
    fun `generic classes carry declaration-site type parameters through to KTypeRef type-parameter refs`() {
        val file = extract(
            "Generic.kt",
            //language=kotlin
            """
            class Wrapper<T>(val value: T)
            """.trimIndent(),
        )
        val wrapper = file.classes.single()
        assertEquals(NES("T"), wrapper.typeParameters.single().name)
        val valueProp = wrapper.properties.single { it.name == NES("value") }
        assertTrue(valueProp.type.isTypeParameterRef)
        assertEquals(NES("T"), valueProp.type.simpleName)
    }

    @Test
    fun `a data class extracts isData true and ordered primary-constructor params`() {
        val file = extract("Point.kt", "package kettle.sample\ndata class Point(val x: Int, val y: Int)")
        val point = file.classes.single()
        assertTrue(point.isData)
        assertEquals(
            listOf(
                NES("x") to NES("kotlin.Int"),
                NES("y") to NES("kotlin.Int"),
            ),
            point.primaryConstructorParams.map { it.name to it.type.dottedName },
        )
    }

    @Test
    fun `a data class's synthesized equals, hashCode, toString, copy and componentN never reach functions`() {
        val file = extract("Point.kt", "package kettle.sample\ndata class Point(val x: Int, val y: Int)")
        val point = file.classes.single()
        val functionNames = point.functions.map { it.name.toString() }
        for (synthesized in ["equals", "hashCode", "toString", "copy", "component1", "component2"]) {
            assertFalse(
                functionNames.contains(synthesized),
                "expected $synthesized to be excluded from functions, but functions were: $functionNames",
            )
        }
    }

    @Test
    fun `a user-authored toString override on a data class is preserved while the other synthesized members are still excluded`() {
        val file = extract(
            "Named.kt",
            //language=kotlin
            """
            package kettle.sample
            data class Named(val n: String) {
                override fun toString(): String = n
            }
            """.trimIndent(),
        )
        val named = file.classes.single()
        val functionNames = named.functions.map { it.name.toString() }
        assertTrue(
            functionNames.contains("toString"),
            "expected user-authored toString to be preserved: $functionNames",
        )
        for (synthesized in ["equals", "hashCode", "copy", "component1"]) {
            assertFalse(
                functionNames.contains(synthesized),
                "expected $synthesized to still be excluded from functions, but functions were: $functionNames",
            )
        }
    }

    @Test
    fun `a non-data class still has its primary-constructor params extracted, needed by Phase 5's sealed subtypes`() {
        val file = extract("Plain.kt", "package kettle.sample\nclass Plain(val x: Int)")
        val plain = file.classes.single()
        assertFalse(plain.isData)
        assertEquals(
            [NES("x") to NES("kotlin.Int")],
            plain.primaryConstructorParams.map { it.name to it.type.dottedName },
        )
    }

    @Test
    fun `a plain enum class extracts ENUM_CLASS with ordinal-ordered entries and no body overrides, and does not throw`() {
        val file = extract("Color.kt", "package kettle.sample\nenum class Color { RED, GREEN, BLUE }")
        val color = file.classes.single()
        assertEquals(KDeclKind.ENUM_CLASS, color.kind)
        assertEquals(
            listOf(
                NES("RED"),
                NES("GREEN"),
                NES("BLUE"),
            ),
            color.enumEntries.map {
                it.name
            },
        )
        assertTrue(color.enumEntries.all { !it.hasBodyOverride })
    }

    @Test
    fun `an enum class with a constructor extracts entries, primaryConstructorParams and a matching property`() {
        val file = extract(
            "Color.kt",
            //language=kotlin
            """
            package kettle.sample
            enum class Color(val rgb: Int) { RED(0xFF0000), GREEN(0x00FF00) }
            """.trimIndent(),
        )
        val color = file.classes.single()
        assertEquals(2, color.enumEntries.size)
        assertEquals(
            listOf(NES("rgb") to NES("kotlin.Int")),
            color.primaryConstructorParams.map { it.name to it.type.dottedName },
        )
        assertTrue(color.properties.any { it.name == NES("rgb") })
    }

    @Test
    fun `an enum with per-entry anonymous bodies marks hasBodyOverride true and does not surface the entry classes as nested`() {
        val file = extract(
            "State.kt",
            //language=kotlin
            """
            package kettle.sample
            enum class State {
                WAITING { override fun signal(): State = TALKING },
                TALKING { override fun signal(): State = WAITING };
                abstract fun signal(): State
            }
            """.trimIndent(),
        )
        val state = file.classes.single()
        assertEquals(listOf(NES("WAITING"), NES("TALKING")), state.enumEntries.map { it.name })
        assertTrue(state.enumEntries.all { it.hasBodyOverride })
        assertTrue(
            state.nested.isEmpty(),
            "anonymous per-entry body classes must not surface as nested classes, got: " +
                state.nested.map { it.simpleName },
        )
    }

    @Test
    fun `a bare enum class has no values, valueOf or entries in functions -- Kotlin's own enum statics are excluded`() {
        val file = extract("Color.kt", "package kettle.sample\nenum class Color { RED }")
        val color = file.classes.single()
        val functionNames = color.functions.map { it.name.toString() }
        for (synthetic in listOf("values", "valueOf", "entries")) {
            assertFalse(
                functionNames.contains(synthetic),
                "expected $synthetic to be excluded from functions, but functions were: $functionNames",
            )
        }
    }

    @Test
    fun `a bare enum class has no entries property -- entries is a synthesized property, not a function`() {
        // Regression guard: entries is a PROPERTY (`val entries: EnumEntries<T>`), not a function, so the
        // values/valueOf/entries function-only filter above did not exclude it -- it leaked into
        // color.properties, and the mapper has no representation for `kotlin.enums.EnumEntries`, so every
        // real Kotlin enum reported a spurious diagnostic.
        val file = extract("Color.kt", "package kettle.sample\nenum class Color { RED }")
        val color = file.classes.single()
        val propertyNames = color.properties.map { it.name }
        assertFalse(
            propertyNames.contains(NES("entries")),
            "expected entries to be excluded from properties, but properties were: $propertyNames",
        )
    }

    @Test
    fun `an annotation class is still out of Phase 4 scope, but is now SKIPPED rather than aborting the whole file`() {
        // Real Arrow source (`arrow.core.PotentiallyUnsafeNonEmptyOperation`, reached transitively from
        // Either/Ior's own NonEmptyList-returning members) is the first fixture that ever exercised this
        // construct. A hard throw here aborted extraction of every OTHER declaration in the SAME file too —
        // inconsistent with this project's own "skip with warning, not abort the module" design.
        // `Marker` is now silently absent from `classes` (a diagnosable message is a separate, narrower fix
        // than this extraction-level one), while `Kept` — a sibling declaration in the SAME file — proves
        // the rest of the file still extracts normally.
        val file = extract(
            "Marker.kt",
            "package kettle.sample\nannotation class Marker\nclass Kept",
        )
        val classNames = file.classes.map { it.simpleName }
        assertFalse(classNames.contains(NES("Marker")), "expected Marker to be skipped, got: $classNames")
        assertTrue(classNames.contains(NES("Kept")), "expected Kept to still be extracted, got: $classNames")
    }

    // --- Sealed hierarchies ---

    private fun allClasses(compileResult: KettleCompilationResult): List<KClassDecl> =
        compileResult.extractedModules.single().files.flatMap {
            it.classes
        }

    @Test
    fun `sealed interface subclasses declared in different files are discovered complete regardless of visit order`() {
        val result = KettleCompilation.compile(
            "Shape.kt" to "package kettle.sample\n\nsealed interface Shape\n",
            "Circle.kt" to "package kettle.sample\n\ndata class Circle(val radius: Double) : Shape\n",
            "Square.kt" to "package kettle.sample\n\ndata class Square(val side: Double) : Shape\n",
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val shape = allClasses(result).single { it.simpleName == NES("Shape") }
        assertTrue(shape.isSealed)
        assertEquals(
            setOf(NES("kettle.sample.Circle"), NES("kettle.sample.Square")),
            shape.sealedSubclasses.map { it.type.dottedName }.toSet(),
        )
    }

    @Test
    fun `sealed subclass discovery does not depend on file visit order`() {
        val result = KettleCompilation.compile(
            "Circle.kt" to "package kettle.sample\n\ndata class Circle(val radius: Double) : Shape\n",
            "Square.kt" to "package kettle.sample\n\ndata class Square(val side: Double) : Shape\n",
            "Shape.kt" to "package kettle.sample\n\nsealed interface Shape\n",
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val shape = allClasses(result).single { it.simpleName == NES("Shape") }
        assertTrue(shape.isSealed)
        assertEquals(
            setOf(NES("kettle.sample.Circle"), NES("kettle.sample.Square")),
            shape.sealedSubclasses.map { it.type.dottedName }.toSet(),
        )
    }

    @Test
    fun `a sealed class root whose subclasses live in other files extracts isSealed and isAbstract true`() {
        val result = KettleCompilation.compile(
            "Expr.kt" to "package kettle.sample\n\nsealed class Expr\n",
            "Lit.kt" to "package kettle.sample\n\nclass Lit(val value: Int) : Expr()\n",
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val expr = allClasses(result).single { it.simpleName == NES("Expr") }
        assertTrue(expr.isSealed)
        assertTrue(expr.isAbstract)
        assertEquals(
            setOf(NES("kettle.sample.Lit")),
            expr.sealedSubclasses.map { it.type.dottedName }.toSet(),
        )
    }

    @Test
    fun `a two-level sealed hierarchy reports direct children only at every level`() {
        val result = KettleCompilation.compile(
            "Nested.kt" to "package kettle.sample\n\nsealed interface Nested\n",
            "NestedChild.kt" to "package kettle.sample\n\nsealed interface NestedChild : Nested\n",
            "NestedLeaf.kt" to "package kettle.sample\n\ndata class NestedLeaf(val v: Int) : NestedChild\n",
            "OtherChild.kt" to "package kettle.sample\n\ndata class OtherChild(val v: Int) : Nested\n",
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val classes = allClasses(result)
        val nested = classes.single { it.simpleName == NES("Nested") }
        val nestedChild = classes.single { it.simpleName == NES("NestedChild") }
        assertEquals(
            setOf(NES("kettle.sample.NestedChild"), NES("kettle.sample.OtherChild")),
            nested.sealedSubclasses.map { it.type.dottedName }.toSet(),
        )
        assertEquals(
            setOf(NES("kettle.sample.NestedLeaf")),
            nestedChild.sealedSubclasses.map { it.type.dottedName }.toSet(),
        )
        assertTrue(
            nested.sealedSubclasses.none { it.type.dottedName == NES("kettle.sample.NestedLeaf") },
            "NestedLeaf must never appear under Nested, its grandparent",
        )
    }

    @Test
    fun `an object sealed subclass is reported isObject true and a data class subclass isObject false`() {
        val result = KettleCompilation.compile(
            "Result.kt" to "package kettle.sample\n\nsealed interface Result\n",
            "Loading.kt" to "package kettle.sample\n\nobject Loading : Result\n",
            "Loaded.kt" to "package kettle.sample\n\ndata class Loaded(val value: Int) : Result\n",
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val resultDecl = allClasses(result).single { it.simpleName == NES("Result") }
        val loading = resultDecl.sealedSubclasses.single { it.type.simpleName == NES("Loading") }
        val loaded = resultDecl.sealedSubclasses.single { it.type.simpleName == NES("Loaded") }
        assertTrue(loading.isObject)
        assertFalse(loaded.isObject)
    }

    @Test
    fun `a sealed subclass declared inside the parent's own body is reported isTopLevel false`() {
        val result = KettleCompilation.compile(
            "Wrapper.kt" to
                //language=kotlin
                """
                package kettle.sample

                sealed interface Wrapper {
                    class Inner : Wrapper
                }
                """.trimIndent(),
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val wrapper = allClasses(result).single { it.simpleName == NES("Wrapper") }
        val inner = wrapper.sealedSubclasses.single {
            it.type.simpleName
                .toString()
                .endsWith("Inner")
        }
        assertFalse(inner.isTopLevel)
    }

    @Test
    fun `a non-sealed class still yields isSealed false and an empty sealedSubclasses`() {
        val file = extract("Plain2.kt", "package kettle.sample\nclass Plain2(val x: Int)")
        val plain = file.classes.single()
        assertFalse(plain.isSealed)
        assertTrue(plain.sealedSubclasses.isEmpty())
    }

    // --- Extension functions ---

    private val legalIdentifier = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    //language=kotlin
    private val extensionFixture = """
        package kettle.sample

        class Box(val value: Int)

        fun Box.double(): Int = value * 2
        fun Box.plus(n: Int): Int = value + n
        fun Box.shadow(self: Int): Int = value + self
        fun plain(b: Box): Int = b.value

        object Helpers { fun Box.tripled(): Int = value * 3 }
        class Holder(val prefix: String) { fun Box.described(): String = prefix + value }
    """.trimIndent()

    @Test
    fun `a zero-arg extension function extracts a populated extensionReceiver with no valueParameters and no skipped kinds`() {
        val file = extract("Ext2.kt", extensionFixture)
        val double = file.topLevelFunctions.single { it.name == NES("double") }
        assertTrue(double.extensionReceiver != null)
        assertEquals(NES("kettle.sample.Box"), double.extensionReceiver?.type?.dottedName)
        assertTrue(double.valueParameters.isEmpty())
        assertTrue(double.skippedParameterKinds.isEmpty())
        assertTrue(double.isExtension)
        assertFalse(double.isOutOfScope)
    }

    @Test
    fun `an extension function with its own value parameters keeps both the receiver and the regular parameter`() {
        val file = extract("Ext2.kt", extensionFixture)
        val plus = file.topLevelFunctions.single { it.name == NES("plus") }
        assertTrue(plus.extensionReceiver != null)
        assertEquals(NES("kettle.sample.Box"), plus.extensionReceiver?.type?.dottedName)
        assertEquals(listOf(NES("n")), plus.valueParameters.map { it.name })
    }

    @Test
    fun `a non-extension function has no extensionReceiver and isExtension is false`() {
        val file = extract("Ext2.kt", extensionFixture)
        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        assertTrue(plain.extensionReceiver == null)
        assertFalse(plain.isExtension)
    }

    @Test
    fun `the receiver's emitted name is always a legal Scala identifier`() {
        val file = extract("Ext2.kt", extensionFixture)
        for (fn in file.topLevelFunctions.filter { it.isExtension }) {
            val name = fn.extensionReceiver!!.name.toString()
            assertTrue(legalIdentifier.matches(name), "receiver name '$name' on ${fn.name} is not a legal identifier")
        }
    }

    @Test
    fun `a receiver-name collision with an own parameter is avoided, so construction never throws`() {
        val file = extract("Ext2.kt", extensionFixture)
        val shadow = file.topLevelFunctions.single { it.name == NES("shadow") }
        val receiverName = shadow.extensionReceiver!!.name
        assertTrue(shadow.valueParameters.none { it.name == receiverName })
        assertEquals(listOf(NES("self")), shadow.valueParameters.map { it.name })
    }

    @Test
    fun `an object-member extension function extracts identically to the top-level case`() {
        val file = extract("Ext2.kt", extensionFixture)
        val tripled = file.classes
            .single { it.simpleName == NES("Helpers") }
            .functions
            .single { it.name == NES("tripled") }
        assertTrue(tripled.extensionReceiver != null)
        assertEquals(NES("kettle.sample.Box"), tripled.extensionReceiver?.type?.dottedName)
        assertTrue(tripled.skippedParameterKinds.isEmpty())
        assertFalse(tripled.isOutOfScope)
    }

    @Test
    fun `a class-member extension function extracts identically to the top-level case -- the dispatch receiver stays unrepresented`() {
        val file = extract("Ext2.kt", extensionFixture)
        val described = file.classes
            .single { it.simpleName == NES("Holder") }
            .functions
            .single { it.name == NES("described") }
        assertTrue(described.extensionReceiver != null)
        assertEquals(NES("kettle.sample.Box"), described.extensionReceiver?.type?.dottedName)
        assertTrue(described.skippedParameterKinds.isEmpty())
        assertFalse(described.isOutOfScope)
    }

    /**
     * The extractor no longer produces this shape for `Context` parameters — they are represented via
     * [dev.kettle.model.intermediate.KFunctionDecl.contextParameters] (see the `--- Context parameters ---`
     * tests below). `skippedParameterKinds` is retained on the model as a general escape hatch for a future
     * unrepresentable parameter kind; this test now covers only that retained, hand-built-only shape.
     */
    @Test
    fun `a hand-built declaration with a skipped parameter kind still forces isOutOfScope`() {
        val fn = dev.kettle.model.intermediate.KFunctionDecl(
            name = NES("withCtx"),
            returnType = dev.kettle.model.intermediate
                .KTypeRef(packageName = NES("kotlin"), simpleName = NES("Int")),
            skippedParameterKinds = ["SomeFutureUnrepresentableKind"],
        )
        assertTrue(fn.isOutOfScope)
        assertTrue(fn.extensionReceiver == null)
    }

    // --- Context parameters ---

    //language=kotlin
    private val CONTEXT_SOURCE = """
        package kettle.sample

        interface Logger { fun log(message: String) }

        class Box(val value: Int)

        context(logger: Logger)
        fun greet(name: String): String { logger.log(name); return "hello " + name }

        context(logger: Logger, extra: String)
        fun greetTwo(name: String): String { logger.log(extra); return "hi " + name }

        context(logger: Logger)
        fun noOwnParams(): String { logger.log("bare"); return "bare" }

        context(logger: Logger)
        fun Box.described(): String { logger.log("d"); return "box:" + value }

        fun plain(logger: Logger, name: String): String { logger.log(name); return name }

        class Holder {
            context(logger: Logger)
            val summary: String get() { logger.log("s"); return "s" }
        }
    """.trimIndent()

    @Test
    fun `a real Kotlin context parameter extracts into contextParameters with the real IR name, in scope`() {
        val file = extract("Context1.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val greet = file.topLevelFunctions.single { it.name == NES("greet") }
        assertEquals(listOf(NES("logger")), greet.contextParameters.map { it.name })
        assertEquals(
            NES("kettle.sample.Logger"),
            greet.contextParameters
                .single()
                .type.dottedName,
        )
        assertEquals(listOf(NES("name")), greet.valueParameters.map { it.name })
        assertTrue(greet.extensionReceiver == null)
        assertTrue(greet.skippedParameterKinds.isEmpty())
        assertFalse(greet.isOutOfScope)
    }

    @Test
    fun `two context parameters extract in Kotlin source order`() {
        val file = extract("Context2.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val greetTwo = file.topLevelFunctions.single { it.name == NES("greetTwo") }
        assertEquals(
            listOf(NES("logger"), NES("extra")),
            greetTwo.contextParameters.map { it.name },
        )
    }

    @Test
    fun `a context parameter and an extension receiver both extract, without misclassification`() {
        val file = extract("Context3.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val described = file.topLevelFunctions.single { it.name == NES("described") }
        assertEquals(listOf(NES("logger")), described.contextParameters.map { it.name })
        assertTrue(described.extensionReceiver != null)
        assertEquals(NES("kettle.sample.Box"), described.extensionReceiver?.type?.dottedName)
        assertTrue(described.valueParameters.isEmpty())
    }

    @Test
    fun `a context parameter with no own value parameters still extracts with hasParameterClause true`() {
        val file = extract("Context4.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val noOwnParams = file.topLevelFunctions.single { it.name == NES("noOwnParams") }
        assertEquals(listOf(NES("logger")), noOwnParams.contextParameters.map { it.name })
        assertTrue(noOwnParams.valueParameters.isEmpty())
        assertTrue(noOwnParams.hasParameterClause)
    }

    @Test
    fun `a plain function with a same-typed leading parameter extracts zero context parameters -- negative control`() {
        val file = extract("Context5.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        assertTrue(plain.contextParameters.isEmpty())
        assertEquals(listOf(NES("logger"), NES("name")), plain.valueParameters.map { it.name })
    }

    @Test
    fun `a property whose getter carries a context parameter is skipped, not emitted with the wrong arity`() {
        val file = extract("Context6.kt", CONTEXT_SOURCE, contextParametersFlagArgs())
        val holder = file.classes.single { it.simpleName == NES("Holder") }
        assertTrue(holder.properties.none { it.name == NES("summary") })
    }

    // --- Extraction-layer regression pin ---

    /**
     * Pins the extraction-layer half of the extension-receiver wiring so a future silent revert
     * (ExtensionReceiver routed back into skippedParameterKinds) fails loudly and locally rather than
     * surfacing three modules downstream. The MAPPER still drops this function with a diagnostic at this
     * point, so `KettleEmittedOutput.kettleWarnings` is deliberately NOT asserted here -- a clean,
     * warning-free real-pipeline run is asserted elsewhere.
     */
    // --- jvmFacadeInternalName / jvmOwnerInternalName, verified against frozen facts ---

    @Test
    fun `a plain file's jvmFacadeInternalName matches the measured PLAIN_FACADE_CLASS_NAME`() {
        val file = extract(
            "Tops.kt",
            //language=kotlin
            $$"""
            package kettle.sample

            fun greet(name: String): String = "hi $name"
            """.trimIndent(),
        )
        assertEquals(NES(FacadeJvmGroundTruthTest.PLAIN_FACADE_CLASS_NAME), file.jvmFacadeInternalName)
        assertEquals(
            NES(FacadeJvmGroundTruthTest.PLAIN_FACADE_CLASS_NAME),
            file.topLevelFunctions
                .single {
                    it.name == NES("greet")
                }.jvmOwnerInternalName,
        )
    }

    @Test
    fun `an at-file JvmName-renamed file's jvmFacadeInternalName matches the measured JVMNAME_FACADE_CLASS_NAME`() {
        val file = extract(
            "Tops.kt",
            //language=kotlin
            $$"""
            @file:JvmName("Custom")

            package kettle.sample

            import kotlin.jvm.JvmName

            fun greet(name: String): String = "hi $name"
            """.trimIndent(),
        )
        assertEquals(NES(FacadeJvmGroundTruthTest.JVMNAME_FACADE_CLASS_NAME), file.jvmFacadeInternalName)
    }

    @Test
    fun `a JvmMultifileClass file's jvmFacadeInternalName matches the measured MULTIFILE_FACADE_CLASS_NAME`() {
        val result = KettleCompilation.compile(
            "EitherA.kt" to
                //language=kotlin
                """
                @file:JvmMultifileClass
                @file:JvmName("EitherKt")

                package kettle.sample

                import kotlin.jvm.JvmMultifileClass
                import kotlin.jvm.JvmName

                fun alpha(): String = "a"
                """.trimIndent(),
            "EitherB.kt" to
                //language=kotlin
                """
                @file:JvmMultifileClass
                @file:JvmName("EitherKt")

                package kettle.sample

                import kotlin.jvm.JvmMultifileClass
                import kotlin.jvm.JvmName

                fun beta(): String = "b"
                """.trimIndent(),
        )
        check(result.success) { "compilation failed:\n" + result.messages }
        val files = result.extractedModules.single().files
        val alphaFile = files.single { it.fileName == NES("EitherA.kt") }
        val betaFile = files.single { it.fileName == NES("EitherB.kt") }
        assertEquals(NES(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME), alphaFile.jvmFacadeInternalName)
        assertEquals(NES(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME), betaFile.jvmFacadeInternalName)
        assertEquals(
            NES(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME),
            alphaFile.topLevelFunctions.single { it.name == NES("alpha") }.jvmOwnerInternalName,
        )
    }

    @Test
    fun `a file with no top-level functions or properties has a null jvmFacadeInternalName`() {
        val file = extract("Foo.kt", "package a.b\nclass Foo")
        assertNull(file.jvmFacadeInternalName)
    }

    @Test
    fun `a class member's jvmOwnerInternalName is the owning class's own internal name`() {
        val file = extract(
            "Solo.kt",
            //language=kotlin
            """
            package kettle.sample

            object Solo {
                fun hi(): String = "hi"
            }
            """.trimIndent(),
        )
        val solo = file.classes.single { it.simpleName == NES("Solo") }
        assertEquals(
            NES("kettle/sample/Solo"),
            solo.functions.single { it.name == NES("hi") }.jvmOwnerInternalName,
        )
    }

    @Test
    fun `an extension function no longer reports ExtensionReceiver as a skipped parameter kind`() {
        val file = extract(
            "Ext3.kt",
            //language=kotlin
            """
            package kettle.sample

            class Box(val value: Int)
            fun Box.double(): Int = value * 2
            """.trimIndent(),
        )
        val fn = file.topLevelFunctions.single()
        assertTrue(fn.isExtension)
        assertEquals(emptyList<String>(), fn.skippedParameterKinds)
        assertFalse(fn.isOutOfScope)
        assertEquals(NES("kettle.sample.Box"), fn.extensionReceiver?.type?.dottedName)
        assertTrue(legalIdentifier.matches(fn.extensionReceiver!!.name.toString()))
    }
}
