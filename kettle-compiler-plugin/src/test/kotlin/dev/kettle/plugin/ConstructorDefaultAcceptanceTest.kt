package dev.kettle.plugin

// aux ctor route: methods-list; secondary ctor scope: refuse

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.testkit.toKotlinList
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * "A Kotlin constructor / secondary constructor with default parameters is callable from Scala omitting the
 * defaulted parameters (`new Foo(1)`)."
 *
 * Rung-3 proof: real kotlinc 2.4.0 -> real Kettle plugin -> real scalac -> real JVM EXECUTION, on the FAST
 * matrix leg (`-PscalaTestVersion=3.8.4` -- the slow leg is fast-leg-only for now), under `-Werror`,
 * dual-channel (`out.kettleWarnings.isEmpty()` AND `out.attribution.runtimeBacking.skipped.isEmpty()`),
 * every positive assertion routed through a real `ScalaOracle.invokeObjectMethod`.
 *
 * LOCKED design: `ctor default abi: marker-mask`, `aux ctor route: methods-list`, `secondary ctor scope:
 * refuse`. Kettle appends one reduced-arity `Scala3DefDef(name = "<init>", ...)` per omittable defaulted
 * PRIMARY-constructor parameter set to `Scala3ClassDef.methods` -- an ORDINARY Scala overload through the
 * pre-existing generic `defDef()` pickler writer, so `Scala3TreePickler.kt` needed NO change. The overload's
 * runtime backing (`CtorDefaultForwarderRuntimeBacking`) `INVOKESPECIAL`s kotlinc's own real,
 * already-compiled marker+mask `<init>` -- that is bytecode Kettle authors, never TASTY Kettle emits.
 *
 * A Kotlin SECONDARY constructor is entirely invisible to Kettle's emitted model: representing/emitting one
 * at all is out of scope. A secondary constructor carrying a defaulted parameter (`Labeled`) is refused with
 * a located `DEFAULT_ARGUMENT` diagnostic instead of the previous silent, undiagnosed drop -- the module
 * still compiles and its PRIMARY constructor stays fully usable.
 *
 * Do NOT weaken an assertion, drop `-Werror`, or replace `invokeObjectMethod` with a typecheck-only
 * assertion -- a red test here is a production finding to triage.
 */
class ConstructorDefaultAcceptanceTest {
    private companion object {
        // A String-parameter Kotlin class's real body carries a kotlinc-inserted
        // Intrinsics.checkNotNullParameter call -- the execution classpath needs kotlin-stdlib too, exactly
        // like DefaultArgumentAcceptanceTest's/CopyPartialApplicationAcceptanceTest's own idiom.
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

            class Sized(val w: Int, val h: Int = 5) {
                fun area(): Int = w * h
            }

            class Middle(val a: Int, val b: Int = 1, val c: Int) {
                fun total(): Int = a + b + c
            }

            data class Point(val x: Int, val y: Int = 2)

            class Sibling(val tag: String) {
                fun read(): String = "sibling:" + tag
            }
            """

        //language=kotlin
        const val LABELED_FIXTURE_SOURCE = """
            package kettle.sample

            class Labeled(val tag: String, val count: Int) {
                constructor(tag: String, count: Int = 7, extra: Boolean) : this(tag, if (extra) count + 1 else count)

                fun render(): String = tag + ":" + count
            }
            """

        // A SEPARATE fixture, for the same reason DefaultArgumentAcceptanceTest's own MIXED_FIXTURE_SOURCE
        // is separate: multi-parameter constructor subset omission needs its own fixture with mixed JVM
        // types on every kept/dropped parameter.
        //language=kotlin
        const val MULTI_CTOR_FIXTURE_SOURCE = """
            package kettle.sample

            class Multi(val a: Int, val b: Boolean = true, val c: String, val d: Double = 2.5, val e: Long) {
                fun render(): String = a.toString() + "," + b.toString() + "," + c + "," + d.toString() + "," + e.toString()
            }

            class Tail(val a: Int, val b: Boolean = true, val c: String, val d: Double = 2.5) {
                fun render(): String = a.toString() + "," + b.toString() + "," + c + "," + d.toString()
            }
            """
    }

    private fun fixture(
        tmp: Path,
        fixtureSource: String = FIXTURE_SOURCE,
    ) = KettleEmittedClasspath.from(tmp, "Ctors.kt" to fixtureSource.trimIndent())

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
            "kettle.consumer.ctors.$name",
            "run",
        )
    }

    @Test
    fun `a Scala consumer constructs a Kotlin class omitting its trailing defaulted constructor parameter`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "CtorTrailing",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorTrailing:
              def run: Int = new kettle.sample.Sized(3).area()
            """.trimIndent(),
        )
        // 0 would mean a dummy leaked through instead of kotlinc's real default; 3 would mean h came back
        // as 1 (the dummy value). Exactly 15 = 3 * REAL Kotlin default 5.
        assertEquals(15, result, "expected new Sized(3).area() = 3 * real default 5 = 15; got: $result")
    }

    @Test
    fun `the full-arity constructor call still works unchanged -- regression`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "CtorFullArity",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorFullArity:
              def run: Int = new kettle.sample.Sized(3, 4).area()
            """.trimIndent(),
        )
        assertEquals(12, result, "expected new Sized(3, 4).area() = 3 * 4 = 12; got: $result")
    }

    @Test
    fun `a NON-trailing defaulted constructor parameter can be omitted, positionally and by name`(
        @TempDir tmp: Path,
    ) {
        val positional = run(
            tmp,
            "CtorMiddlePositional",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorMiddlePositional:
              def run: Int = new kettle.sample.Middle(1, 3).total()
            """.trimIndent(),
        )
        // 4 would mean b leaked through as 0 (a dummy); 6 would mean the arguments were permuted into
        // (1, 3, dummy). Exactly 5 = a(1) + real default b(1) + c(3).
        assertEquals(5, positional, "expected new Middle(1, 3).total() = 1 + real default 1 + 3 = 5; got: $positional")

        val named = run(
            tmp,
            "CtorMiddleNamed",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorMiddleNamed:
              def run: Int = new kettle.sample.Middle(a = 1, c = 3).total()
            """.trimIndent(),
        )
        assertEquals(5, named, "expected new Middle(a = 1, c = 3).total() = 5; got: $named")
    }

    @Test
    fun `a data class with a defaulted constructor parameter is constructible via new -- the companion apply form is a scoped gap`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        // DEFARG-03's own requirement text names `new Foo(1)` -- the `new` form -- and that is the one
        // shipped: the reduced-arity <init> overload lives on Scala3ClassDef.methods, exactly like the
        // `Sized`/`Middle` cases above.
        val newCompiled = compileConsumer(
            tmp,
            "CtorPointNew",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorPointNew:
              def run: Int =
                val p = new kettle.sample.Point(1)
                p.x + p.y
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(
            newCompiled.success,
            "new Point(1) must compile against Kettle-emitted TASTY:\n" + newCompiled.output,
        )
        val viaNew = ScalaOracle.invokeObjectMethod(
            listOf(tmp.resolve("CtorPointNew"), out.classesDir, kotlinStdlibJar),
            "kettle.consumer.ctors.CtorPointNew",
            "run",
        )
        assertEquals(3, viaNew, "expected new Point(1) then x + real default y(2) = 3; got: $viaNew")

        // MEASURED, scoped finding (not part of this test's shipped surface): the companion-apply form
        // `Point(1)` does NOT compile. CaseClassSynthesis.companionMembers' `apply` is a SEPARATE synthesized
        // member from the primary <init> this test touches -- partial-argument omission for a
        // Kettle-SYNTHESIZED member needs its own dedicated overload machinery (copyOverloads for `copy`);
        // `apply` never got that treatment and stays full-arity-only. Asserted explicitly, with the real
        // scalac output -- not silently
        // dropped.
        val applyFailure = compileConsumer(
            tmp,
            "CtorPointApply",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorPointApply:
              def run: Int =
                val p = kettle.sample.Point(1)
                p.x + p.y
            """.trimIndent(),
            out.classesDir,
        )
        assertFalse(
            applyFailure.success,
            "the companion-apply form Point(1) was expected to be a scoped gap (apply stays full-arity-only); " +
                "it now compiles, which means the gap has closed and this assertion should be inverted:\n" +
                applyFailure.output,
        )
        assertTrue(
            applyFailure.output.contains("missing argument for parameter y"),
            "expected scalac's real 'missing argument for parameter y' error; got:\n" + applyFailure.output,
        )
    }

    @Test
    fun `the emitted TASTY contains no DefaultConstructorMarker and no int mask`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)

        // The emitted DEFDEF/constructor parameter lists must contain no DefaultConstructorMarker and no
        // int mask -- proven by a real TASTY read-back (tasty-query), never a binary grep.
        listOf("kettle.sample.Sized" to 2, "kettle.sample.Middle" to 3).forEach { (fqn, primaryArity) ->
            val cls = inspector.topLevelClass(fqn)
            val ctors = cls
                .declarations(inspector.context)
                .toKotlinList()
                .filter { it.name().toString() == "<init>" }
                .map { it.asTerm() }
            assertTrue(
                ctors.size >= 2,
                "$fqn must declare at least the primary <init> plus one reduced-arity overload; declared: ${ctors.size}",
            )
            ctors.forEach { ctor ->
                val signature = ctor.signature(inspector.context)
                val rendered = signature.toDebugString()
                assertFalse(
                    rendered.contains("DefaultConstructorMarker"),
                    "$fqn's <init> must not carry a DefaultConstructorMarker parameter -- that would mean " +
                        "Kettle's OWN emitted TASTY leaked kotlinc's marker+mask ABI; decoded signature: $rendered",
                )
                assertTrue(
                    signature.paramsSig().toKotlinList().size <= primaryArity,
                    "$fqn's <init> must never declare more parameters than the primary constructor's own " +
                        "arity ($primaryArity) -- an extra trailing int mask would mean the marker+mask shape " +
                        "leaked into Kettle's own TASTY; decoded signature: $rendered",
                )
            }
        }
    }

    @Test
    fun `a secondary constructor WITH a default is refused, its primary constructor stays usable`(
        @TempDir tmp: Path,
    ) {
        // Deliberately its OWN separate KettleEmittedClasspath.from call, not routed through run(...): this
        // fixture PRODUCES a Kettle warning by design (secondary ctor scope: refuse), so run()'s own
        // kettleWarnings.isEmpty() assertion would be the wrong check here.
        val out = KettleEmittedClasspath.from(tmp, "Labeled.kt" to LABELED_FIXTURE_SOURCE.trimIndent())

        assertEquals(1, out.kettleWarnings.size, "expected exactly one Kettle warning; got: ${out.kettleWarnings}")
        val warning = out.kettleWarnings.single()
        assertTrue(warning.contains("Labeled"), "warning must name Labeled; got: $warning")
        assertTrue(warning.contains("Labeled.kt"), "warning must be located in Labeled.kt; got: $warning")
        assertTrue(
            warning.contains("[default argument; tracked as FIDELITY-01]"),
            "warning must carry the FIDELITY-01 tracking suffix; got: $warning",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the refusal is a mapper-level diagnostic, not a runtime-backing skip; got: ${out.attribution.runtimeBacking.skipped}",
        )

        // The refusal is scoped to the SECONDARY constructor only -- the module still compiles, and the
        // PRIMARY constructor (which carries no default at all) is unaffected and executes.
        val compiled = compileConsumer(
            tmp,
            "LabeledPrimary",
            //language=Scala
            """
            package kettle.consumer.ctors

            object LabeledPrimary:
              def run: String = new kettle.sample.Labeled("x", 2).render()
            """.trimIndent(),
            out.classesDir,
        )
        assertTrue(
            compiled.success,
            "the primary constructor must still compile against Kettle TASTY:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(tmp.resolve("LabeledPrimary"), out.classesDir, kotlinStdlibJar),
            "kettle.consumer.ctors.LabeledPrimary",
            "run",
        )
        assertEquals("x:2", result, "expected new Labeled(\"x\", 2).render() = \"x:2\"; got: $result")
    }

    @Test
    fun `a sibling declaration in the same file is unaffected`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "CtorSibling",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorSibling:
              def run: String = new kettle.sample.Sibling("x").read()
            """.trimIndent(),
        )
        assertEquals("sibling:x", result, "expected new Sibling(\"x\").read() = \"sibling:x\"; got: $result")
    }

    @Test
    fun `two non-adjacent non-trailing defaulted constructor parameters can be omitted together`(
        @TempDir tmp: Path,
    ) {
        val named = run(
            tmp,
            "CtorMultiDropNamed",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorMultiDropNamed:
              def run: String = new kettle.sample.Multi(a = 1, c = "x", e = 9L).render()
            """.trimIndent(),
            MULTI_CTOR_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5,9",
            named,
            "expected new Multi(a = 1, c = \"x\", e = 9L).render() = a(1) + real default b(true) + c(x) + " +
                "real default d(2.5) + e(9); got: $named",
        )

        val positional = run(
            tmp,
            "CtorMultiDropPositional",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorMultiDropPositional:
              def run: String = new kettle.sample.Multi(1, "x", 9L).render()
            """.trimIndent(),
            MULTI_CTOR_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5,9",
            positional,
            "expected new Multi(1, \"x\", 9L).render() = a(1) + real default b(true) + c(x) + real " +
                "default d(2.5) + e(9); got: $positional",
        )
    }

    @Test
    fun `a non-trailing and a trailing defaulted constructor parameter can be omitted together`(
        @TempDir tmp: Path,
    ) {
        val combo = run(
            tmp,
            "CtorTailDropNamed",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorTailDropNamed:
              def run: String = new kettle.sample.Tail(a = 1, c = "x").render()
            """.trimIndent(),
            MULTI_CTOR_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,true,x,2.5",
            combo,
            "expected new Tail(a = 1, c = \"x\").render() = a(1) + real default b(true) + c(x) + real " +
                "default d(2.5); got: $combo",
        )

        val fullArity = run(
            tmp,
            "CtorTailFullArity",
            //language=Scala
            """
            package kettle.consumer.ctors

            object CtorTailFullArity:
              def run: String = new kettle.sample.Tail(1, false, "x", 1.0).render()
            """.trimIndent(),
            MULTI_CTOR_FIXTURE_SOURCE,
        )
        assertEquals(
            "1,false,x,1.0",
            fullArity,
            "expected new Tail(1, false, \"x\", 1.0).render() = a(1) + explicit b(false) + c(x) + " +
                "explicit d(1.0); got: $fullArity",
        )
    }
}
