package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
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
 * FIDELITY-04 (`.planning/FEATURE-PARITY.md`): a Kotlin delegated property (`val x by lazy { ... }`, a
 * custom delegate) is usable from Scala 3.
 *
 * Verification-first probe (the MIRROR-01/FIDELITY-03/06/FUTURE-07/10/11 precedent): Kotlin compiles a
 * delegated property's accessor methods (`getX()`, and `setX(...)` for a `var`) to ORDINARY real methods
 * whose BODY internally calls into the delegate's own `getValue`/`setValue` -- the delegation mechanism is
 * entirely hidden inside the already-compiled method body, invisible at the JVM signature level (measured
 * by javap below in the class KDoc's own investigation). Kettle already forwards to a class's real
 * `getX()`/`setX(...)` methods for EVERY property uniformly (`RuntimeBackingKind.PLAIN_ACCESSORS`, module
 * facade value forwarders) without ever needing to understand what is INSIDE that method body -- exactly
 * the same "body-less DEFDEF, dispatch to kotlinc's own real bytecode" principle BODY-01 established for
 * ordinary method bodies.
 *
 * **Measured, not assumed**: the FIRST version of this test found a real gap, not a free win --
 * `PlainAccessorRuntimeBacking` assumed a body property's backing field is always named exactly the
 * property name (true for a trivial body property, false for a delegated one: `val x by lazy {...}`
 * compiles a field literally named `x$delegate`, holding the WRAPPED `Lazy<T>` instance). Fixed by falling
 * back to `INVOKEVIRTUAL`ing the real JavaBean-style getter method when no same-named field exists.
 *
 * **Scope**: this class proves BOTH halves of FIDELITY-04's literal text — a `val` delegated property is
 * readable from Scala (standard `by lazy` and a custom read-only delegate), and a `var` delegated property
 * is BOTH readable AND writable from Scala through the real getter/setter, with the write mutating the real
 * instance. FIDELITY-04 is therefore self-contained here. `MutablePropertyAcceptanceTest` (FIDELITY-14) is
 * the counterpart for a NON-delegated class-body `var` property — a different pickled shape, not this
 * class's missing proof. Row 26 in `.planning/FEATURE-PARITY.md`.
 */
class DelegatedPropertyAcceptanceTest {
    private companion object {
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

            class LazyHolder {
                val value: String by lazy { "computed" }
            }

            class ReadOnlyDelegate(private val value: Int) {
                operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): Int = value
            }

            class Box(initial: Int) {
                val tracked: Int by ReadOnlyDelegate(initial)
            }

            class MutableDelegate(private var backing: String) {
                operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): String = backing
                operator fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: String) { backing = value }
            }

            class Slot {
                var current: String by MutableDelegate("start")
            }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Delegated.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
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
            "kettle.consumer.delegated.$name",
            "run",
        )
    }

    @Test
    fun `a val property delegated to the standard lazy delegate is readable from Scala and returns the computed value`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "LazyConsumer",
                //language=Scala
                """
                package kettle.consumer.delegated
                import kettle.sample.LazyHolder

                object LazyConsumer:
                  def run: String =
                    val h = new LazyHolder()
                    h.value
                """.trimIndent(),
            )
        assertEquals("computed", result, "expected LazyHolder().value = \"computed\"; got: $result")
    }

    @Test
    fun `a val property delegated to a custom (non-lazy) delegate class is readable from Scala`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CustomDelegateConsumer",
                //language=Scala
                """
                package kettle.consumer.delegated
                import kettle.sample.Box

                object CustomDelegateConsumer:
                  def run: Int =
                    val b = new Box(42)
                    b.tracked
                """.trimIndent(),
            )
        assertEquals(42, result, "expected tracked = 42; got: $result")
    }

    @Test
    fun `a var property delegated to a custom read-write delegate is readable AND writable from Scala`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "MutableDelegateConsumer",
                //language=Scala
                """
                package kettle.consumer.delegated
                import kettle.sample.Slot

                object MutableDelegateConsumer:
                  def run: String =
                    val s = new Slot()
                    val before = s.current
                    s.current = "changed"
                    before + "->" + s.current
                """.trimIndent(),
            )
        assertEquals(
            "start->changed",
            result,
            "expected the delegated var to read back the written value; got: $result",
        )
    }
}
