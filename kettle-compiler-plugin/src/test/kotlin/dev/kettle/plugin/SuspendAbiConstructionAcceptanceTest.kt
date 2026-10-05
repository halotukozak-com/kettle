package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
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
 * Phase 51's closing acceptance proof (SUSPEND-02): `suspend fun` support, tested end to end -- real kotlinc
 * 2.4.0 -> real Kettle plugin -> real scalac -> real JVM, driven through `kettle-runtime`'s own real
 * `Future.fromSuspend` extension (Phase 50's output). Every prior 51-0N plan
 * (51-01 pickler primitives, 51-02 mapper wiring, 51-03 runtime backing) is proven only at the unit/golden-byte
 * level -- ROADMAP SC3/SC4 both require REAL execution, which is what this class proves.
 *
 * **SC3** (this project's own named highest-probability regression class -- forced boxing/erasure-descriptor
 * mismatch on a PRIMITIVE suspend return): `answer()`/`greetString()`/`triple(x)` below.
 *
 * **SC4** (all three compounding scenarios, independently measured, a named refusal an equally acceptable
 * outcome for any of them): suspend+context-param (`greetSuspend`, proven working), suspend+default-argument
 * (`greetDefault`, 51-02's mapper-unit-level refusal confirmed to reach a real end-to-end compile here too),
 * suspend+value-class-parameter (`addMeter`, measured against a real fixture -- see that test's own KDoc for
 * the real, quoted outcome).
 */
class SuspendAbiConstructionAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        // kettle-runtime is needed only on the CONSUMER's own classpath, to call Future.fromSuspend
        // -- never on the derived facade's own compile classpath (the trailing `using` clause references
        // kotlin.coroutines.Continuation[T] directly, per 51-CONTEXT.md's locked decision).
        val kettleRuntimeJar: Path by lazy {
            Paths.get(
                Class
                    .forName("dev.kettle.runtime.FutureContinuation")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kettleRuntimeDerivedStdlibJars: List<Path> by lazy {
            (System.getProperty("kettle.runtime.derivedStdlibJar") ?: "")
                .split(java.io.File.pathSeparator)
                .filter { it.isNotBlank() }
                .map(Paths::get)
        }

        // The clean, zero-refusal fixture: SC3's primitive/reference/non-zero-arity shapes plus SC4's
        // context+suspend compounding. Kept separate from the two deliberately-refusing/measured fixtures
        // Task 2 adds, so `out.kettleWarnings.isEmpty()` stays a meaningful assertion for every test using it.
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            interface Logger { fun log(msg: String) }

            suspend fun answer(): Int = 42

            suspend fun greetString(): String = "hi"

            suspend fun triple(x: Int): Int = x * 3

            context(logger: Logger)
            suspend fun greetSuspend(name: String): String {
                logger.log("hi " + name)
                return "hello " + name
            }
            """

        // SC4 scenario 1 of 3, end-to-end confirmation: 51-02's own mapper-unit-level
        // SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING refusal, now measured through a real compile.
        //language=kotlin
        const val DEFAULT_FIXTURE_SOURCE = """
            package kettle.sample

            suspend fun greetDefault(name: String, greeting: String = "hello"): String = greeting + ", " + name

            suspend fun otherDefaultFixtureFunction(): Int = 1
            """

        // SC4 scenario 3 of 3: measured, not assumed -- see `addMeter`'s own test KDoc for the real outcome.
        //language=kotlin
        const val VALUE_CLASS_FIXTURE_SOURCE = """
            package kettle.sample

            @JvmInline
            value class Meters(val value: Double)

            suspend fun addMeter(m: Meters): Meters = Meters(m.value + 1.0)

            suspend fun otherValueClassFixtureFunction(): Int = 1
            """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE
        ): KettleEmittedOutput = KettleEmittedClasspath.from(tmp, "Suspend.kt" to source.trimIndent())

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path,
            werror: Boolean = true,
        ): ScalaCompileResult {
            val consumerOut = Files.createDirectories(tmp.resolve(name))
            return ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(classesDir, kotlinStdlibJar, kettleRuntimeJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        }

        /** Real kotlinc -> real Kettle plugin -> real scalac -> real JVM, against the clean [FIXTURE_SOURCE]. */
        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
        ): Any? {
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped
                    .isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspend.$name",
                "run",
            )
        }
    }

    // ---- Task 1: SC3 primitive-return + SC4 suspend+context-param ----

    @Test
    fun `suspend fun answer() Int returns 42 on a real JVM via FutureContinuation`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "PrimitiveReturn",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.answer
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object PrimitiveReturn:
              def run: Int = Await.result(Future.fromSuspend(answer()), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(42, result, "expected suspend fun answer(): Int to return 42; got: $result")
    }

    @Test
    fun `suspend fun greetString() String returns hi -- the reference-return differential half of SC3`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ReferenceReturn",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.greetString
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ReferenceReturn:
              def run: String = Await.result(Future.fromSuspend(greetString()), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals("hi", result, "expected suspend fun greetString(): String to return \"hi\"; got: $result")
    }

    @Test
    fun `suspend fun triple(x) composes correctly with a non-empty ordinary param clause on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "NonZeroArity",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.triple
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object NonZeroArity:
              def run: Int = Await.result(Future.fromSuspend(triple(7)), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(21, result, "expected suspend fun triple(7): Int to return 7 * 3 = 21; got: $result")
    }

    @Test
    fun `SC4 scenario 2 -- a leading context parameter PLUS the trailing suspend continuation on the SAME function`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ContextSuspend",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.{Logger, greetSuspend}
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.Duration

            object ContextSuspend:
              def run: String =
                val l = new Logger { def log(msg: String): Unit = () }
                given Logger = l
                Await.result(Future.fromSuspend(greetSuspend("bob")), Duration.Inf)
            """.trimIndent(),
        )
        assertEquals(
            "hello bob",
            result,
            "expected the composed context+suspend call to return \"hello bob\"; got: $result",
        )
    }

    // ---- Task 2: SC4 scenarios 1 (end-to-end confirmation) and 3 (measurement) ----

    @Test
    fun `SC4 scenario 1 -- suspend plus default-argument's mapper-level refusal is confirmed through a real end-to-end compile`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, DEFAULT_FIXTURE_SOURCE)
        val warning = out.kettleWarnings.singleOrNull { it.contains("greetDefault") }
        assertTrue(
            warning != null,
            "expected a Kettle warning naming greetDefault; got: ${out.kettleWarnings}",
        )
        assertTrue(
            warning!!.contains("SUSPEND-02") && warning.contains("suspend function with a default-valued parameter"),
            "expected the warning to name SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING's own tracked-as/label text; got: $warning",
        )

        // greetDefault must be simply ABSENT from the derived facade -- no NoSuchMethodError, no broken shape,
        // it never got emitted at all. Proven by a real consumer failing to even resolve the reference.
        val consumerOut = Files.createDirectories(tmp.resolve("MissingGreetDefault"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "MissingGreetDefault.scala" to
                    //language=Scala
                    """
                    package kettle.consumer.suspend
                    import kettle.sample.greetDefault

                    object MissingGreetDefault:
                      def run: String = "unreachable"
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
            options = emptyList(),
        )
        assertFalse(
            compiled.success,
            "expected greetDefault to be entirely absent from the derived facade (import must fail to resolve):\n" +
                compiled.output,
        )
        assertTrue(
            compiled.output.contains("greetDefault"),
            "expected the diagnostic to name greetDefault:\n" + compiled.output,
        )
    }

    /**
     * SC4 scenario 3 of 3, measured (not assumed): `suspend fun addMeter(m: Meters): Meters`, a real
     * `@JvmInline value class` parameter+return on a suspend function.
     *
     * MEASURED (this test's own real, quoted evidence -- see the assertion messages below): a suspend
     * function's own `SuspendRuntimeBacking.verify` (51-03) performs an EXACT host-name/descriptor lookup
     * only -- it never consults `Forwarder.hostNameResolution`, unlike the ordinary-forwarder path. A
     * value-class-erased suspend function's real compiled host method name is kotlinc's own
     * `<name>-<hash>` mangled form, which the EXACT lookup cannot find, so the suspend forwarder is SKIPPED
     * (a real, located, "kettle: suspend forwarder ..." diagnostic -- never a crash, never wrong bytecode).
     * The mapper is therefore given a new, named refusal (mirroring 51-02's own
     * `SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` precedent exactly) so the whole function is excluded from TASTY
     * up front, with a located warning, instead of being emitted with no working forwarder behind it.
     */
    @Test
    fun `SC4 scenario 3 -- suspend plus value-class-parameter is measured and explicitly, newly refused`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_FIXTURE_SOURCE)
        val warning = out.kettleWarnings.singleOrNull { it.contains("addMeter") }
        assertTrue(
            warning != null,
            "expected a Kettle warning naming addMeter (the new SUSPEND_VALUE_CLASS_COMPOUNDING refusal); got: ${out.kettleWarnings}",
        )
        assertTrue(
            warning!!.contains("SUSPEND-02"),
            "expected the warning to be tracked as SUSPEND-02; got: $warning",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .none { it.contains("addMeter") },
            "expected NO runtime-backing skip for addMeter -- it must be refused up front at the mapper level, " +
                "never emitted with a broken/skipped forwarder behind it; skips were: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("MissingAddMeter"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "MissingAddMeter.scala" to
                    //language=Scala
                    """
                    package kettle.consumer.suspend
                    import kettle.sample.addMeter

                    object MissingAddMeter:
                      def run: String = "unreachable"
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
            options = emptyList(),
        )
        assertFalse(
            compiled.success,
            "expected addMeter to be entirely absent from the derived facade (import must fail to resolve):\n" +
                compiled.output,
        )
        assertTrue(
            compiled.output.contains("addMeter"),
            "expected the diagnostic to name addMeter:\n" + compiled.output,
        )
    }
}
