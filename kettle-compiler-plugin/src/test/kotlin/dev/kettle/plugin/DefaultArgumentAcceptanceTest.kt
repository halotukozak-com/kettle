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
 * FIDELITY-01 (`.planning/FEATURE-PARITY.md`), the DEFAULT-VALUE half only (`NamedArgumentAcceptanceTest`
 * covers the NAMED-argument half already shipped in `4353a7f`). Real pipeline, executed (not just
 * typechecked): real kotlinc 2.4.0 -> real Kettle plugin -> real scalac -> real JVM.
 *
 * Scope, matching `KotlinToScala3Mapper.mapFunction`'s own KDoc: for a Kotlin function/method whose LAST K
 * value parameters (a strict trailing run, K >= 1) all carry a Kotlin default, Kettle emits K additional
 * REAL, EXECUTABLE Scala-callable overloads alongside the unchanged full-arity method -- each one loads the
 * supplied leading parameters, pushes a dummy for each dropped trailing parameter, computes kotlinc's own
 * `<name>$default` mask, and `INVOKESTATIC`s it (`DefaultArgumentGroundTruthTest` freezes that ABI).
 * DEFARG-02 shipped scope: exactly ONE non-trailing defaulted parameter may be omitted per call, by
 * position or by name (`middleDefault(1, 3)` / `middleDefault(a = 1, c = 3)`), with `b` holding kotlinc's
 * real default. A defaulted parameter INSIDE the trailing run is covered by the trailing-run overloads and
 * gets no single-drop sibling; an erased-signature collision is refused with a located diagnostic (see
 * `DefaultArgumentCollisionAcceptanceTest`). Arbitrary-subset omission still needs a real default-getter
 * translator, deferred v2+. Constructors/`copy()` and abstract members are out of scope here.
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            fun greet(name: String, greeting: String = "hello"): String = greeting + ", " + name

            fun sum3(a: Int, b: Int = 10, c: Int = 100): Int = a + b + c

            class Box(val width: Int, val height: Int) {
                fun resize(newWidth: Int, newHeight: Int = 5): Int = newWidth + newHeight
            }

            fun middleDefault(a: Int, b: Int = 1, c: Int): Int = a + b + c

            fun tag(prefix: String, sep: String = "-", suffix: String): String = prefix + sep + suffix
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Defaults.kt" to FIXTURE_SOURCE.trimIndent())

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
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        // Found 2026-08-29 (feature-showcase example): facadeForwarders' ordinary `methodForwarders` loop
        // used to walk EVERY objectDef.methods entry, including a default-forward overload's own SYNTHETIC
        // reduced-arity def (e.g. greet(String), alongside the real greet(String,String)) -- producing a
        // spurious "expected DefaultsKt.greet(String)..., but that host declares under 'greet': [...]"
        // runtime-backing skip for every top-level defaulted function, even though the CORRECT forwarder
        // (built separately, from `defaultForwarders`) still gets emitted right after and the fixture still
        // executes correctly either way. Silent in every earlier acceptance test here because none asserted
        // on `out.attribution.runtimeBacking.skipped` -- only on `out.kettleWarnings` (a different,
        // compiler-plugin-side diagnostic channel). Fixed in RuntimeBackingSpec.facadeForwarders.
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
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
        val result =
            run(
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
        val result =
            run(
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
        val result =
            run(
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
        val result =
            run(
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
        // Box's own PLAIN_ACCESSORS spec (width/height) and its own DEFAULT_FORWARD spec (resize's
        // reduced-arity overload) share the SAME rootInternalName ("kettle/sample/Box") -- before the
        // sidecar-collision fix, Scala3TastyEmitter.writeTo named every sidecar solely after its
        // rootInternalName, so only the LAST-written spec's sidecar survived on disk and
        // RuntimeBackingPass never saw the other. Measured via javap on the real emitted class BEFORE this
        // fix: `resize(int)` present, `width()`/`height()` entirely absent. The existing "instance method
        // with a trailing default" test above only ever called `resize`, never `width`/`height`, so it
        // never caught this. This test calls all three together on the SAME instance.
        val result =
            run(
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
     * The full-arity call for a function with a non-trailing default is unchanged. Before DEFARG-02 this
     * test also asserted that `middleDefault(1, 3)` was rejected by scalac — that negative assertion WAS
     * DEFARG-02's own scope boundary and is deliberately replaced by the positive positional / named tests
     * below (see `.planning/phases/14-default-argument-values-full/14-02-PLAN.md`).
     */
    @Test
    fun `a full-arity call with a non-trailing default still works unchanged -- regression`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

        val fullArityCompiled =
            compileConsumer(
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
        val result =
            ScalaOracle.invokeObjectMethod(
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
        val result =
            run(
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
        val result =
            run(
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
        val result =
            run(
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
        val result =
            run(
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
}
