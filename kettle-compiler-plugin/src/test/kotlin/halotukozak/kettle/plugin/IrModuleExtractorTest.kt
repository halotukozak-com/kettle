package halotukozak.kettle.plugin

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.KettleCompilationResult
import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.collections.shouldNotContainAnyOf
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test

/*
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
        fun keys(m: Map<String, *>): Int = 6
        fun values(m: MutableMap<*, String>): Int = 7
        fun entries(m: Map<*, *>): Int = 8
    }
""".trimIndent()

class IrModuleExtractorTest {
    private fun extract(
        fileName: String,
        source: String,
        extraArgs: List<String> = [],
    ): KFileDecl {
        val result = KettleCompilation.compile(fileName to source, extraArgs = extraArgs)
        result.shouldCompile()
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
        file.packageName shouldEqual NES("a.b")
        file.fileName shouldEqual NES("Foo.kt")
        val foo = file.classes.single()
        foo.simpleName shouldEqual NES("Foo")
        foo.kind shouldEqual KDeclKind.CLASS
        // Measured: a class with NO declared supertype gets an explicit `kotlin.Any` in IR.
        foo.superClass?.dottedName shouldEqual NES("kotlin.Any")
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
        bar.kind shouldEqual KDeclKind.INTERFACE
        bar.superClass.shouldBeNull()

        val baz = file.classes.single { it.simpleName == NES("Baz") }
        baz.superInterfaces.map { it.simpleName } shouldEqual listOf(NES("Bar"))
        // Measured: a class with an interface-only supertype list has no explicit `kotlin.Any` entry in
        // IR at all (it is implied transitively through Bar) — superClass is null, not a phantom Any.
        // A class declaring NO supertype at all (see the `class Foo` case above) is the one that gets an
        // explicit Any placeholder.
        baz.superClass.shouldBeNull()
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
        sub.superClass?.simpleName shouldEqual NES("Base")
        sub.superInterfaces.map { it.simpleName } shouldEqual listOf(NES("M1"))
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
        file.classes
            .single { it.simpleName == NES("Box") }
            .typeParameters
            .single()
            .variance shouldEqual KVariance.OUT
        file.classes
            .single { it.simpleName == NES("Sink") }
            .typeParameters
            .single()
            .variance shouldEqual KVariance.IN
        file.classes
            .single { it.simpleName == NES("Inv") }
            .typeParameters
            .single()
            .variance shouldEqual
            KVariance.INVARIANT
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

        ref.simpleName shouldEqual NES("Crate")
        ref.typeArguments shouldEqual listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Any")))
    }

    @Test
    fun `a star projection against a contravariant parameter keeps its slot as kotlin Nothing on the IR path`() {
        val ref = starProbeParamType("sink")

        ref.simpleName shouldEqual NES("Sink")
        ref.typeArguments shouldEqual listOf(KTypeRef(packageName = NES("kotlin"), simpleName = NES("Nothing")))
    }

    @Test
    fun `a star projection against an invariant parameter keeps its slot as a wildcard on the IR path`() {
        val ref = starProbeParamType("shelf")

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection against an explicitly bounded covariant parameter keeps its slot as a wildcard on the IR path`() {
        val ref = starProbeParamType("labelled")

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection against a java class keeps its slot as a wildcard on the IR path`() {
        val file = extract("JavaStar.kt", "class JavaStar { fun call(c: java.util.concurrent.Callable<*>): Int = 1 }")
        val ref = file.classes
            .single { it.simpleName == NES("JavaStar") }
            .functions
            .single { it.name == NES("call") }
            .valueParameters
            .single()
            .type

        ref.typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION)
    }

    @Test
    fun `a star projection on a kotlin stdlib type is still dropped on the IR path`() {
        val ref = starProbeParamType("list")

        ref.typeArguments.shouldBeEmpty()
    }

    @Test
    fun `a star next to a concrete argument of a kotlin stdlib type keeps its slot as a wildcard on the IR path`() {
        starProbeParamType("keys").typeArguments shouldEqual listOf(KTypeRef.STRING, KTypeRef.STAR_PROJECTION)
        starProbeParamType("values").typeArguments shouldEqual listOf(KTypeRef.STAR_PROJECTION, KTypeRef.STRING)
    }

    @Test
    fun `a kotlin stdlib type whose every argument is a star drops them all on the IR path`() {
        starProbeParamType("entries").typeArguments.shouldBeEmpty()
    }

    @Test
    fun `a plain object is OBJECT and not a companion`() {
        val file = extract("Solo.kt", "object Solo")
        val solo = file.classes.single()
        solo.kind shouldEqual KDeclKind.OBJECT
        solo.isCompanion.shouldBeFalse()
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
        val companion = host.companion.shouldNotBeNull()
        companion.kind shouldEqual KDeclKind.OBJECT
        companion.isCompanion.shouldBeTrue()
        host.nested shouldContain companion
    }

    @Test
    fun `a companion's own function records the real dollar-joined internal name, not the outer's`() {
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
        val companion = point.companion.shouldNotBeNull()
        val origin = companion.functions.single { it.name == NES("origin") }
        origin.jvmOwnerInternalName shouldEqual JvmInternalName($$"kettle/sample/Point$Companion")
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
        file.topLevelFunctions.map { it.name } shouldEqual listOf(NES("topFun"))
        file.topLevelProperties.map { it.name } shouldEqual listOf(NES("topVal"))
        file.hasTopLevelDeclarations.shouldBeTrue()
        file.classes.filter { it.simpleName.toString().endsWith("Kt") }.shouldBeEmpty()
    }

    @Test
    fun `a member function only sees Regular parameters, and an extension receiver is now populated instead of skipped`() {
        // IrParameterKind.ExtensionReceiver is represented via KFunctionDecl.extensionReceiver -- see the
        // dedicated `extension functions` section below for the full behavior matrix.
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
        member.valueParameters.map { it.name } shouldEqual listOf(NES("a"), NES("b"))

        val ext = file.topLevelFunctions.single { it.name == NES("ext") }
        ext.valueParameters.shouldBeEmpty()
        ext.isExtension.shouldBeTrue()
        ext.extensionReceiver?.type?.dottedName shouldEqual NES("kotlin.Int")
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
        greet.hasParameterClause.shouldBeTrue()
        greet.valueParameters.shouldBeEmpty()

        person.properties
            .single { it.name == NES("mutableName") }
            .isMutable
            .shouldBeTrue()
        person.properties
            .single { it.name == NES("fixedName") }
            .isMutable
            .shouldBeFalse()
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
        file.classes.filter { it.simpleName == NES("Inner") }.shouldBeEmpty()
        val outer = file.classes.single { it.simpleName == NES("Outer") }
        outer.nested.map { it.simpleName } shouldEqual listOf(NES("Inner"))
        outer.nested
            .single()
            .isCompanion
            .shouldBeFalse()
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
        wrapper.typeParameters.single().name shouldEqual NES("T")
        val valueProp = wrapper.properties.single { it.name == NES("value") }
        valueProp.type.isTypeParameterRef.shouldBeTrue()
        valueProp.type.simpleName shouldEqual NES("T")
    }

    @Test
    fun `a data class extracts isData true and ordered primary-constructor params`() {
        val file = extract("Point.kt", "package kettle.sample\ndata class Point(val x: Int, val y: Int)")
        val point = file.classes.single()
        point.isData.shouldBeTrue()
        point.primaryConstructorParams.map { it.name to it.type.dottedName } shouldEqual
            listOf(NES("x") to NES("kotlin.Int"), NES("y") to NES("kotlin.Int"))
    }

    @Test
    fun `a data class's synthesized equals, hashCode, toString, copy and componentN never reach functions`() {
        val file = extract("Point.kt", "package kettle.sample\ndata class Point(val x: Int, val y: Int)")
        val point = file.classes.single()
        val functionNames = point.functions.map { it.name.toString() }
        functionNames shouldNotContainAnyOf listOf("equals", "hashCode", "toString", "copy", "component1", "component2")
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
        functionNames shouldContain "toString"
        functionNames shouldNotContainAnyOf listOf("equals", "hashCode", "copy", "component1")
    }

    @Test
    fun `a non-data class still has its primary-constructor params extracted, needed by sealed subtypes`() {
        val file = extract("Plain.kt", "package kettle.sample\nclass Plain(val x: Int)")
        val plain = file.classes.single()
        plain.isData.shouldBeFalse()
        plain.primaryConstructorParams.map { it.name to it.type.dottedName } shouldEqual [NES("x") to NES("kotlin.Int")]
    }

    @Test
    fun `a plain enum class extracts ENUM_CLASS with ordinal-ordered entries and no body overrides, and does not throw`() {
        val file = extract("Color.kt", "package kettle.sample\nenum class Color { RED, GREEN, BLUE }")
        val color = file.classes.single()
        color.kind shouldEqual KDeclKind.ENUM_CLASS
        color.enumEntries.map { it.name } shouldEqual listOf(NES("RED"), NES("GREEN"), NES("BLUE"))
        color.enumEntries.forAll { it.hasBodyOverride.shouldBeFalse() }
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
        color.enumEntries shouldHaveSize 2
        color.primaryConstructorParams.map { it.name to it.type.dottedName } shouldEqual
            listOf(NES("rgb") to NES("kotlin.Int"))
        color.properties.shouldExist { it.name == NES("rgb") }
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
        state.enumEntries.map { it.name } shouldEqual listOf(NES("WAITING"), NES("TALKING"))
        state.enumEntries.forAll { it.hasBodyOverride.shouldBeTrue() }
        state.nested.shouldBeEmpty()
    }

    @Test
    fun `a bare enum class has no values, valueOf or entries in functions -- Kotlin's own enum statics are excluded`() {
        val file = extract("Color.kt", "package kettle.sample\nenum class Color { RED }")
        val color = file.classes.single()
        val functionNames = color.functions.map { it.name.toString() }
        functionNames shouldNotContainAnyOf listOf("values", "valueOf", "entries")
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
        propertyNames shouldNotContain NES("entries")
    }

    @Test
    fun `an annotation class is still out of scope, but is now SKIPPED rather than aborting the whole file`() {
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
        classNames shouldNotContain NES("Marker")
        classNames shouldContain NES("Kept")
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
        result.shouldCompile()
        val shape = allClasses(result).single { it.simpleName == NES("Shape") }
        shape.isSealed.shouldBeTrue()
        shape.sealedSubclasses.map { it.type.dottedName }.toSet() shouldEqual
            setOf(NES("kettle.sample.Circle"), NES("kettle.sample.Square"))
    }

    @Test
    fun `sealed subclass discovery does not depend on file visit order`() {
        val result = KettleCompilation.compile(
            "Circle.kt" to "package kettle.sample\n\ndata class Circle(val radius: Double) : Shape\n",
            "Square.kt" to "package kettle.sample\n\ndata class Square(val side: Double) : Shape\n",
            "Shape.kt" to "package kettle.sample\n\nsealed interface Shape\n",
        )
        result.shouldCompile()
        val shape = allClasses(result).single { it.simpleName == NES("Shape") }
        shape.isSealed.shouldBeTrue()
        shape.sealedSubclasses.map { it.type.dottedName }.toSet() shouldEqual
            setOf(NES("kettle.sample.Circle"), NES("kettle.sample.Square"))
    }

    @Test
    fun `a sealed class root whose subclasses live in other files extracts isSealed and isAbstract true`() {
        val result = KettleCompilation.compile(
            "Expr.kt" to "package kettle.sample\n\nsealed class Expr\n",
            "Lit.kt" to "package kettle.sample\n\nclass Lit(val value: Int) : Expr()\n",
        )
        result.shouldCompile()
        val expr = allClasses(result).single { it.simpleName == NES("Expr") }
        expr.isSealed.shouldBeTrue()
        expr.isAbstract.shouldBeTrue()
        expr.sealedSubclasses.map { it.type.dottedName }.toSet() shouldEqual setOf(NES("kettle.sample.Lit"))
    }

    @Test
    fun `a two-level sealed hierarchy reports direct children only at every level`() {
        val result = KettleCompilation.compile(
            "Nested.kt" to "package kettle.sample\n\nsealed interface Nested\n",
            "NestedChild.kt" to "package kettle.sample\n\nsealed interface NestedChild : Nested\n",
            "NestedLeaf.kt" to "package kettle.sample\n\ndata class NestedLeaf(val v: Int) : NestedChild\n",
            "OtherChild.kt" to "package kettle.sample\n\ndata class OtherChild(val v: Int) : Nested\n",
        )
        result.shouldCompile()
        val classes = allClasses(result)
        val nested = classes.single { it.simpleName == NES("Nested") }
        val nestedChild = classes.single { it.simpleName == NES("NestedChild") }
        nested.sealedSubclasses.map { it.type.dottedName }.toSet() shouldEqual
            setOf(NES("kettle.sample.NestedChild"), NES("kettle.sample.OtherChild"))
        nestedChild.sealedSubclasses.map { it.type.dottedName }.toSet() shouldEqual
            setOf(NES("kettle.sample.NestedLeaf"))
        nested.sealedSubclasses.filter { it.type.dottedName == NES("kettle.sample.NestedLeaf") }.shouldBeEmpty()
    }

    @Test
    fun `an object sealed subclass is reported isObject true and a data class subclass isObject false`() {
        val result = KettleCompilation.compile(
            "Result.kt" to "package kettle.sample\n\nsealed interface Result\n",
            "Loading.kt" to "package kettle.sample\n\nobject Loading : Result\n",
            "Loaded.kt" to "package kettle.sample\n\ndata class Loaded(val value: Int) : Result\n",
        )
        result.shouldCompile()
        val resultDecl = allClasses(result).single { it.simpleName == NES("Result") }
        val loading = resultDecl.sealedSubclasses.single { it.type.simpleName == NES("Loading") }
        val loaded = resultDecl.sealedSubclasses.single { it.type.simpleName == NES("Loaded") }
        loading.isObject.shouldBeTrue()
        loaded.isObject.shouldBeFalse()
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
        result.shouldCompile()
        val wrapper = allClasses(result).single { it.simpleName == NES("Wrapper") }
        val inner = wrapper.sealedSubclasses.single {
            it.type.simpleName
                .toString()
                .endsWith("Inner")
        }
        inner.isTopLevel.shouldBeFalse()
    }

    @Test
    fun `a non-sealed class still yields isSealed false and an empty sealedSubclasses`() {
        val file = extract("Plain2.kt", "package kettle.sample\nclass Plain2(val x: Int)")
        val plain = file.classes.single()
        plain.isSealed.shouldBeFalse()
        plain.sealedSubclasses.shouldBeEmpty()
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
        double.extensionReceiver.shouldNotBeNull()
        double.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
        double.valueParameters.shouldBeEmpty()
        double.isExtension.shouldBeTrue()
    }

    @Test
    fun `an extension function with its own value parameters keeps both the receiver and the regular parameter`() {
        val file = extract("Ext2.kt", extensionFixture)
        val plus = file.topLevelFunctions.single { it.name == NES("plus") }
        plus.extensionReceiver.shouldNotBeNull()
        plus.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
        plus.valueParameters.map { it.name } shouldEqual listOf(NES("n"))
    }

    @Test
    fun `a non-extension function has no extensionReceiver and isExtension is false`() {
        val file = extract("Ext2.kt", extensionFixture)
        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        plain.extensionReceiver.shouldBeNull()
        plain.isExtension.shouldBeFalse()
    }

    @Test
    fun `the receiver's emitted name is always a legal Scala identifier`() {
        val file = extract("Ext2.kt", extensionFixture)
        file.topLevelFunctions.filter { it.isExtension }.forAll { fn ->
            fn.extensionReceiver
                .shouldNotBeNull()
                .name
                .toString() shouldMatch legalIdentifier
        }
    }

    @Test
    fun `a receiver-name collision with an own parameter is avoided, so construction never throws`() {
        val file = extract("Ext2.kt", extensionFixture)
        val shadow = file.topLevelFunctions.single { it.name == NES("shadow") }
        val receiverName = shadow.extensionReceiver.shouldNotBeNull().name
        shadow.valueParameters.filter { it.name == receiverName }.shouldBeEmpty()
        shadow.valueParameters.map { it.name } shouldEqual listOf(NES("self"))
    }

    @Test
    fun `an object-member extension function extracts identically to the top-level case`() {
        val file = extract("Ext2.kt", extensionFixture)
        val tripled = file.classes
            .single { it.simpleName == NES("Helpers") }
            .functions
            .single { it.name == NES("tripled") }
        tripled.extensionReceiver.shouldNotBeNull()
        tripled.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
    }

    @Test
    fun `a class-member extension function extracts identically to the top-level case -- the dispatch receiver stays unrepresented`() {
        val file = extract("Ext2.kt", extensionFixture)
        val described = file.classes
            .single { it.simpleName == NES("Holder") }
            .functions
            .single { it.name == NES("described") }
        described.extensionReceiver.shouldNotBeNull()
        described.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
    }

    // --- Context parameters ---

    //language=kotlin
    private val contextSource = """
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
        val file = extract("Context1.kt", contextSource, contextParametersFlagArgs())
        val greet = file.topLevelFunctions.single { it.name == NES("greet") }
        greet.contextParameters.map { it.name } shouldEqual listOf(NES("logger"))
        greet.contextParameters
            .single()
            .type.dottedName shouldEqual NES("kettle.sample.Logger")
        greet.valueParameters.map { it.name } shouldEqual listOf(NES("name"))
        greet.extensionReceiver.shouldBeNull()
    }

    @Test
    fun `two context parameters extract in Kotlin source order`() {
        val file = extract("Context2.kt", contextSource, contextParametersFlagArgs())
        val greetTwo = file.topLevelFunctions.single { it.name == NES("greetTwo") }
        greetTwo.contextParameters.map { it.name } shouldEqual listOf(NES("logger"), NES("extra"))
    }

    @Test
    fun `a context parameter and an extension receiver both extract, without misclassification`() {
        val file = extract("Context3.kt", contextSource, contextParametersFlagArgs())
        val described = file.topLevelFunctions.single { it.name == NES("described") }
        described.contextParameters.map { it.name } shouldEqual listOf(NES("logger"))
        described.extensionReceiver.shouldNotBeNull()
        described.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
        described.valueParameters.shouldBeEmpty()
    }

    @Test
    fun `a context parameter with no own value parameters still extracts with hasParameterClause true`() {
        val file = extract("Context4.kt", contextSource, contextParametersFlagArgs())
        val noOwnParams = file.topLevelFunctions.single { it.name == NES("noOwnParams") }
        noOwnParams.contextParameters.map { it.name } shouldEqual listOf(NES("logger"))
        noOwnParams.valueParameters.shouldBeEmpty()
        noOwnParams.hasParameterClause.shouldBeTrue()
    }

    @Test
    fun `a plain function with a same-typed leading parameter extracts zero context parameters -- negative control`() {
        val file = extract("Context5.kt", contextSource, contextParametersFlagArgs())
        val plain = file.topLevelFunctions.single { it.name == NES("plain") }
        plain.contextParameters.shouldBeEmpty()
        plain.valueParameters.map { it.name } shouldEqual listOf(NES("logger"), NES("name"))
    }

    @Test
    fun `a property whose getter carries a context parameter is skipped, not emitted with the wrong arity`() {
        val file = extract("Context6.kt", contextSource, contextParametersFlagArgs())
        val holder = file.classes.single { it.simpleName == NES("Holder") }
        holder.properties.filter { it.name == NES("summary") }.shouldBeEmpty()
    }

    // --- Extraction-layer regression pin ---

    /*
     * Pins the extraction-layer half of the extension-receiver wiring so a future silent revert
     * (ExtensionReceiver dropped from the extracted declaration again) fails loudly and locally rather than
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
        file.jvmFacadeInternalName shouldEqual JvmInternalName(FacadeJvmGroundTruthTest.PLAIN_FACADE_CLASS_NAME)
        file.topLevelFunctions.single { it.name == NES("greet") }.jvmOwnerInternalName shouldEqual
            JvmInternalName(FacadeJvmGroundTruthTest.PLAIN_FACADE_CLASS_NAME)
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
        file.jvmFacadeInternalName shouldEqual JvmInternalName(FacadeJvmGroundTruthTest.JVMNAME_FACADE_CLASS_NAME)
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
        result.shouldCompile()
        val files = result.extractedModules.single().files
        val alphaFile = files.single { it.fileName == NES("EitherA.kt") }
        val betaFile = files.single { it.fileName == NES("EitherB.kt") }
        alphaFile.jvmFacadeInternalName shouldEqual
            JvmInternalName(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME)
        betaFile.jvmFacadeInternalName shouldEqual JvmInternalName(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME)
        alphaFile.topLevelFunctions.single { it.name == NES("alpha") }.jvmOwnerInternalName shouldEqual
            JvmInternalName(FacadeJvmGroundTruthTest.MULTIFILE_FACADE_CLASS_NAME)
    }

    @Test
    fun `a file with no top-level functions or properties has a null jvmFacadeInternalName`() {
        val file = extract("Foo.kt", "package a.b\nclass Foo")
        file.jvmFacadeInternalName.shouldBeNull()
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
        solo.functions.single { it.name == NES("hi") }.jvmOwnerInternalName shouldEqual
            JvmInternalName("kettle/sample/Solo")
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
        fn.isExtension.shouldBeTrue()
        fn.extensionReceiver?.type?.dottedName shouldEqual NES("kettle.sample.Box")
        fn.extensionReceiver
            .shouldNotBeNull()
            .name
            .toString() shouldMatch legalIdentifier
    }

    @Test
    fun `a reference to a Kotlin object is flagged as an object, a companion, a class and an interface are not`() {
        val file = extract(
            "Probe.kt",
            //language=kotlin
            """
            package objprobe
            object Registry
            class Outer { object Inner; companion object Companion }
            class Plain
            interface Greeter
            fun Registry.describe(): String = "x"
            fun use(r: Registry, i: Outer.Inner, c: Outer.Companion, p: Plain, g: Greeter): String = "x"
            """.trimIndent(),
        )
        val use = file.topLevelFunctions.single { it.name == NES("use") }
        val (registry, inner, companion, plain, greeter) = use.valueParameters.map { it.type }

        registry.isObject.shouldBeTrue()
        inner.isObject.shouldBeTrue()
        companion.isObject.shouldBeFalse()
        plain.isObject.shouldBeFalse()
        greeter.isObject.shouldBeFalse()
        file.topLevelFunctions
            .single { it.name == NES("describe") }
            .extensionReceiver
            .shouldNotBeNull()
            .type
            .isObject
            .shouldBeTrue()
    }

    @Test
    fun `a class in the default package is referenced as an empty-package type from a parameter, return type and parent`() {
        val file = extract(
            "Plain.kt",
            //language=kotlin
            """
            open class Base
            class Plain(val base: Base) : Base() {
                fun echo(other: Plain): Plain = other
            }
            """.trimIndent(),
        )
        val base = KTypeRef(packageName = null, simpleName = NES("Base"), inEmptyPackage = true)
        val plain = KTypeRef(packageName = null, simpleName = NES("Plain"), inEmptyPackage = true)
        val decl = file.classes.single { it.simpleName == NES("Plain") }
        val echo = decl.functions.single { it.name == NES("echo") }

        file.packageName.shouldBeNull()
        decl.superClass shouldEqual base
        decl.primaryConstructorParams.single().type shouldEqual base
        echo.valueParameters.single().type shouldEqual plain
        echo.returnType shouldEqual plain
    }
}
