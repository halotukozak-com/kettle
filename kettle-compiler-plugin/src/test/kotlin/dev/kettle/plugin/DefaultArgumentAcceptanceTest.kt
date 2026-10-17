package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Default-argument support, tested end to end: real kotlinc 2.4.0 -> real Kettle plugin -> real scalac ->
 * real JVM (not just typechecked).
 *
 * Scope, matching `KotlinToScala3Mapper.mapFunction`'s own KDoc: for a Kotlin function/method whose LAST K
 * value parameters (a strict trailing run, K >= 1) all carry a Kotlin default, Kettle emits K additional
 * real, executable Scala-callable overloads alongside the unchanged full-arity method -- each one loads the
 * supplied leading parameters, pushes a dummy for each dropped trailing parameter, computes kotlinc's own
 * `<name>$default` mask, and `INVOKESTATIC`s it ([DefaultArgumentGroundTruthTest] freezes that ABI).
 * Any non-empty subset of the non-trailing defaulted parameters may be omitted per call, by position or by
 * name (`middleDefault(1, 3)` / `middleDefault(a = 1, c = 3)`, or several at once, optionally together with
 * a trailing-suffix drop), with every omitted parameter holding kotlinc's real default. A defaulted
 * parameter inside the trailing run is covered by the trailing-run overloads and gets no extra single-drop
 * sibling of its own; an erased-signature collision is refused with a located diagnostic (see
 * [DefaultArgumentCollisionAcceptanceTest]). Each omission shape is an ordinary synthesized overload
 * forwarding through kotlinc's own `$default` bounce -- no real default-getter translator is needed.
 * Constructors are covered by `ConstructorDefaultAcceptanceTest` and `copy()` by
 * `CopyPartialApplicationAcceptanceTest`; abstract members are out of scope here.
 */
class DefaultArgumentAcceptanceTest {
    private companion object {
        // A String-parameter Kotlin function's real body carries a kotlinc-inserted
        // Intrinsics.checkNotNullParameter call -- this test's fixture (unlike NamedArgumentAcceptanceTest's
        // all-Int-parameter one) needs kotlin-stdlib on the EXECUTION classpath too, exactly like
        // ContextParameterAcceptanceTest's own kotlinStdlibJar idiom.
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            fun greet(name: String, greeting: String = "hello"): String = greeting + ", " + name

            fun sum3(a: Int, b: Int = 10, c: Int = 100): Int = a + b + c

            class Box(val width: Int, val height: Int) {
                fun resize(newWidth: Int, newHeight: Int = 5): Int = newWidth + newHeight
            }

            fun middleDefault(a: Int, b: Int = 1, c: Int): Int = a + b + c

            fun tag(prefix: String, sep: String = "-", suffix: String): String = prefix + sep + suffix
            """

        // A SEPARATE fixture on purpose: run()'s no-skips assertion is checked against the whole fixture
        // source, so mixing these into FIXTURE_SOURCE would turn every existing test RED too. Mixed JVM
        // types on the kept/dropped parameters are deliberate -- a same-typed permutation is invisible at
        // the descriptor level.
        //language=kotlin
        const val MIXED_FIXTURE_SOURCE = """
            package kettle.sample

            fun labelled(label: String = "L", f: (Int) -> Int): String = label + ":" + f(2)

            fun scaled(f: (Int) -> Int = { it * 10 }, x: Int): Int = f(x)

            fun describe(count: Int, sep: String = "/", render: (Int) -> String): String = render(count) + sep + count

            class Tagger(val base: String) {
                fun tagWith(prefix: String = "p", n: Int): String = prefix + base + n
            }
            """

        // ANOTHER separate fixture, for the same reason as MIXED_FIXTURE_SOURCE: multi-parameter subset
        // omission needs its own kept/dropped parameters with distinct JVM types on every position
        // involved, so a permuted descriptor or a dummy landing in the wrong slot would be visible.
        //language=kotlin
        const val MULTI_DROP_FIXTURE_SOURCE = """
            package kettle.sample

            fun multi(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long): String =
                a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()

            fun multiTail(a: Int, b: Boolean = true, c: String, d: Double = 2.5): String =
                a.toString() + "," + b.toString() + "," + c + "," + d.toString()

            fun triple(a: Int, b: Boolean = true, c: String, d: Double = 2.5, e: Long, f: Char = 'z', g: Short): String =
                a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString() + "," + f.toString() + "," + g.toString()

            class Formatter(val base: String) {
                fun fmt(x: Int, sep: Char = '/', y: String, pad: Long = 7L, z: Double): String =
                    base + x.toString() + sep.toString() + y + pad.toString() + z.toString()
            }
            """
    }

    private fun fixture(tmp: Path, source: String = FIXTURE_SOURCE) =
        KettleEmittedClasspath.from(tmp, "Defaults.kt" to source.trimIndent())

    private fun compileConsumer(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        classesDir: Path,
    ): ScalaCompileResult {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        fixtureSource: String = FIXTURE_SOURCE,
    ): Any? {
        val out = fixture(tmp, fixtureSource)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        // facadeForwarders' `methodForwarders` loop used to walk every objectDef.methods entry, including a
        // default-forward overload's own SYNTHETIC reduced-arity def (e.g. greet(String), alongside the real
        // greet(String,String)) -- producing a spurious "expected DefaultsKt.greet(String)..., but that host
        // declares under 'greet': [...]" runtime-backing skip for every top-level defaulted function, even
        // though the correct forwarder (built separately, from `defaultForwarders`) was still emitted and
        // the fixture still executed correctly either way. Asserting on
        // `out.attribution.runtimeBacking.skipped`, not just `out.kettleWarnings`, catches that class of bug.
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled = ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.defaults.$name",
            "run",
        )
    }

    @Test
    fun `a top-level function with one trailing default parameter is callable without it`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "OneDefaultOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.greet

            object OneDefaultOmitted:
              def run: String = greet("bob")
            """.trimIndent(),
        )
        assertEquals(
            "hello, bob",
            result,
            "expected greet(\"bob\") to use the real Kotlin default \"hello\"; got: $result",
        )
    }

    @Test
    fun `the same function called with the argument explicitly still works unchanged -- regression`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "OneDefaultExplicit",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.greet

            object OneDefaultExplicit:
              def run: String = greet("bob", "hi")
            """.trimIndent(),
        )
        assertEquals(
            "hi, bob",
            result,
            "expected greet(\"bob\", \"hi\") to use the explicit value unchanged; got: $result",
        )
    }

    @Test
    fun `a function with two trailing defaults is callable with zero, one, and two of them supplied`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "TwoDefaults",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.sum3

            object TwoDefaults:
              def run: String =
                val zero = sum3(1)
                val one = sum3(1, 2)
                val two = sum3(1, 2, 3)
                zero.toString + "," + one.toString + "," + two.toString
            """.trimIndent(),
        )
        assertEquals(
            "111,103,6",
            result,
            "expected sum3(1)=1+10+100=111, sum3(1,2)=1+2+100=103, sum3(1,2,3)=6; got: $result",
        )
    }

    @Test
    fun `an instance method with a trailing default parameter is callable on a real instance without it`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "InstanceOneDefault",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.Box

            object InstanceOneDefault:
              def run: Int =
                val b = new Box(2, 3)
                b.resize(7)
            """.trimIndent(),
        )
        assertEquals(12, result, "expected resize(7) = 7 + real default 5 = 12; got: $result")
    }

    @Test
    fun `constructor properties and a defaulted member method on the SAME class both work together -- sidecar-collision bug fixed 2026-08-29`(
        @TempDir tmp: Path,
    ) {
        // Box's PLAIN_ACCESSORS spec (width/height) and its DEFAULT_FORWARD spec (resize's reduced-arity
        // overload) share the same rootInternalName ("kettle/sample/Box") -- Scala3TastyEmitter.writeTo once
        // named every sidecar solely after its rootInternalName, so only the last-written spec's sidecar
        // survived on disk and RuntimeBackingPass never saw the other (`resize(int)` present,
        // `width()`/`height()` entirely absent). The earlier "instance method with a trailing default" test
        // only ever called `resize`, never `width`/`height`, so it missed this; this test calls all three
        // together on the same instance.
        val result = run(
            tmp,
            "AccessorsAndDefaultTogether",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.Box

            object AccessorsAndDefaultTogether:
              def run: String =
                val b = new Box(2, 3)
                val resized = b.resize(7)
                b.width.toString + "," + b.height.toString + "," + resized.toString
            """.trimIndent(),
        )
        assertEquals(
            "2,3,12",
            result,
            "expected width=2, height=3 (PLAIN_ACCESSORS) and resize(7)=7+5=12 (DEFAULT_FORWARD) all " +
                "working together on the same real Box instance; got: $result",
        )
    }

    /**
     * The full-arity call for a function with a non-trailing default is unchanged. This used to also assert
     * that `middleDefault(1, 3)` was rejected by scalac; that negative case is deliberately replaced by the
     * positive positional/named tests below now that non-trailing omission is supported.
     */
    @Test
    fun `a full-arity call with a non-trailing default still works unchanged -- regression`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val fullArityCompiled = compileConsumer(
            tmp,
            "MiddleDefaultFullArity",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.middleDefault

            object MiddleDefaultFullArity:
              def run: Int = middleDefault(1, 2, 3)
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(
            fullArityCompiled.success,
            "the full-arity call must still work unchanged:\n" + fullArityCompiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(tmp.resolve("MiddleDefaultFullArity"), out.classesDir, kotlinStdlibJar),
            "kettle.consumer.defaults.MiddleDefaultFullArity",
            "run",
        )
        assertEquals(6, result, "expected middleDefault(1, 2, 3) = 6; got: $result")
    }

    @Test
    fun `a non-trailing defaulted parameter can be omitted POSITIONALLY`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MiddleDefaultPositional",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.middleDefault

            object MiddleDefaultPositional:
              def run: Int = middleDefault(1, 3)
            """.trimIndent(),
        )
        // 4 would mean b leaked through as 0 (a dummy, not the real default); 6 would mean the arguments
        // were permuted. Exactly 5 = a(1) + real default b(1) + c(3).
        assertEquals(5, result, "expected middleDefault(1, 3) = 1 + real default 1 + 3 = 5; got: $result")
    }

    @Test
    fun `a non-trailing defaulted parameter can be omitted BY NAME`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MiddleDefaultNamed",
            //language=Scala
            """
            package kettle.consumer.defaults
            import kettle.sample.middleDefault

            object MiddleDefaultNamed:
              def run: Int = middleDefault(a = 1, c = 3)
            """.trimIndent(),
        )
        assertEquals(5, result, "expected middleDefault(a = 1, c = 3) = 5; got: $result")
    }

    @Test
    fun `the interleaved dummy lands at the dropped parameter's original position -- non-commutative proof`(
        @TempDir tmp: Path,
    ) {
        // With three same-typed Int parameters a positional swap can pass by luck; "a-z" can only be
        // produced if prefix="a", the real default sep="-" was interleaved in the MIDDLE, and suffix="z"
        // landed last. A wrong-order call yields "az-" or similar.
        val result = run(
            tmp,
            "TagOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object TagOmitted:
              def run: String = kettle.sample.tag("a", "z")
            """.trimIndent(),
        )
        assertEquals("a-z", result, "expected tag(\"a\", \"z\") = \"a\" + real default \"-\" + \"z\"; got: $result")
    }

    @Test
    fun `the full-arity call for the new fixture still works`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "TagFullArity",
            //language=Scala
            """
            package kettle.consumer.defaults

            object TagFullArity:
              def run: String = kettle.sample.tag("a", "+", "z")
            """.trimIndent(),
        )
        assertEquals("a+z", result, "expected tag(\"a\", \"+\", \"z\") = \"a+z\"; got: $result")
    }

    @Test
    fun `a leading defaulted parameter before a function-typed parameter can be omitted`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "LabelledOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object LabelledOmitted:
              def run: String = kettle.sample.labelled((x: Int) => x + 1)
            """.trimIndent(),
            MIXED_FIXTURE_SOURCE,
        )
        assertEquals(
            "L:3",
            result,
            "expected labelled(f) = real default \"L\" + \":\" + f(2) = \"L:3\"; got: $result",
        )
    }

    @Test
    fun `a leading defaulted function-typed parameter can be omitted`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ScaledOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object ScaledOmitted:
              def run: Int = kettle.sample.scaled(4)
            """.trimIndent(),
            MIXED_FIXTURE_SOURCE,
        )
        assertEquals(
            40,
            result,
            "expected scaled(x) = real default f = { it * 10 } applied to 4 = 40; got: $result",
        )
    }

    @Test
    fun `a middle defaulted parameter between differently-typed parameters can be omitted`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "DescribeOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object DescribeOmitted:
              def run: String = kettle.sample.describe(5, (n: Int) => "n" + n)
            """.trimIndent(),
            MIXED_FIXTURE_SOURCE,
        )
        assertEquals(
            "n5/5",
            result,
            "expected describe(count, render) = render(5) + real default \"/\" + 5 = \"n5/5\"; got: $result",
        )
    }

    @Test
    fun `an instance method's leading defaulted parameter of a different type than the kept one can be omitted`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "TagWithOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object TagWithOmitted:
              def run: String = new kettle.sample.Tagger("b").tagWith(7)
            """.trimIndent(),
            MIXED_FIXTURE_SOURCE,
        )
        assertEquals(
            "pb7",
            result,
            "expected tagWith(n) = real default prefix \"p\" + base \"b\" + 7 = \"pb7\"; got: $result",
        )
    }

    @Test
    fun `the full-arity call on the mixed-type fixture still works`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "LabelledFullArity",
            //language=Scala
            """
            package kettle.consumer.defaults

            object LabelledFullArity:
              def run: String = kettle.sample.labelled("X", (x: Int) => x * 3)
            """.trimIndent(),
            MIXED_FIXTURE_SOURCE,
        )
        assertEquals("X:6", result, "expected labelled(\"X\", x => x*3) = \"X\" + \":\" + (2*3) = \"X:6\"; got: $result")
    }

    @Test
    fun `two non-adjacent non-trailing defaults can be omitted together by name`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MultiDropNamed",
            //language=Scala
            """
            package kettle.consumer.defaults

            object MultiDropNamed:
              def run: String = kettle.sample.multi(a = 1, c = "x", e = 9L)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5,9",
            result,
            "expected multi(a = 1, c = \"x\", e = 9L) = a(1) + real default b(true) + c(x) + real default " +
                "d(2.5) + e(9); got: $result",
        )
    }

    @Test
    fun `two non-adjacent non-trailing defaults can be omitted together positionally`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MultiDropPositional",
            //language=Scala
            """
            package kettle.consumer.defaults

            object MultiDropPositional:
              def run: String = kettle.sample.multi(1, "x", 9L)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5,9",
            result,
            "expected multi(1, \"x\", 9L) = a(1) + real default b(true) + c(x) + real default d(2.5) + " +
                "e(9); got: $result",
        )
    }

    @Test
    fun `a non-trailing and a trailing default can be omitted in the same call`(
        @TempDir tmp: Path,
    ) {
        val named = run(
            tmp,
            "MultiTailNamed",
            //language=Scala
            """
            package kettle.consumer.defaults

            object MultiTailNamed:
              def run: String = kettle.sample.multiTail(a = 1, c = "x")
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5",
            named,
            "expected multiTail(a = 1, c = \"x\") = a(1) + real default b(true) + c(x) + real default " +
                "d(2.5); got: $named",
        )

        // An already-shipped trailing-only sibling (drop only d, the trailing default) must not become
        // ambiguous now that a non-trailing-plus-trailing combo sibling also exists.
        val trailingOnly = run(
            tmp,
            "MultiTailTrailingOnly",
            //language=Scala
            """
            package kettle.consumer.defaults

            object MultiTailTrailingOnly:
              def run: String = kettle.sample.multiTail(1, false, "x")
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,false,x,2.5",
            trailingOnly,
            "expected multiTail(1, false, \"x\") = a(1) + explicit b(false) + c(x) + real default d(2.5); " +
                "got: $trailingOnly",
        )
    }

    @Test
    fun `three non-trailing defaults can be omitted together, and any two of them`(
        @TempDir tmp: Path,
    ) {
        val three = run(
            tmp,
            "TripleDropThree",
            //language=Scala
            """
            package kettle.consumer.defaults

            object TripleDropThree:
              def run: String = kettle.sample.triple(a = 1, c = "x", e = 2L, g = 3.toShort)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5,2,z,3",
            three,
            "expected triple(a = 1, c = \"x\", e = 2L, g = 3) = a(1) + real default b(true) + c(x) + real " +
                "default d(2.5) + e(2) + real default f(z) + g(3); got: $three",
        )

        val two = run(
            tmp,
            "TripleDropTwo",
            //language=Scala
            """
            package kettle.consumer.defaults

            object TripleDropTwo:
              def run: String = kettle.sample.triple(a = 1, b = false, c = "x", e = 2L, g = 3.toShort)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,false,x,2.5,2,z,3",
            two,
            "expected triple(a = 1, b = false, c = \"x\", e = 2L, g = 3) = a(1) + explicit b(false) + c(x) " +
                "+ real default d(2.5) + e(2) + real default f(z) + g(3); got: $two",
        )
    }

    @Test
    fun `an instance method omits two non-adjacent defaults by name on a real instance`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "FormatterOmitted",
            //language=Scala
            """
            package kettle.consumer.defaults

            object FormatterOmitted:
              def run: String = new kettle.sample.Formatter("B").fmt(x = 1, y = "y", z = 0.5)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "B1/y70.5",
            result,
            "expected fmt(x = 1, y = \"y\", z = 0.5) = base(B) + x(1) + real default sep(/) + y(y) + real " +
                "default pad(7) + z(0.5); got: $result",
        )
    }

    @Test
    fun `the full-arity call on the multi-drop fixture still works`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "MultiFullArity",
            //language=Scala
            """
            package kettle.consumer.defaults

            object MultiFullArity:
              def run: String = kettle.sample.multi(1, false, "x", 1.0, 2L)
            """.trimIndent(),
            MULTI_DROP_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,false,x,1.0,2",
            result,
            "expected multi(1, false, \"x\", 1.0, 2L) = a(1) + explicit b(false) + c(x) + explicit d(1.0) " +
                "+ e(2); got: $result",
        )
    }
}
