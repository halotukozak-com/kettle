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
 * SC2 / KMP-03, compiler-plugin leg: a MONOMORPHIC `actual typealias` -- one expanding to a JDK platform
 * class (`Lock = ReentrantLock`, atomicfu's real shape) and one expanding to a Kotlin-authored class in the
 * same module (`Clock = FixedClock`, kotlinx-coroutines' real `CloseableCoroutineDispatcher` shape) --
 * derives through `kettle-compiler-plugin`, and a real Scala 3 consumer names both aliases, compiles
 * `-Werror`, and executes on a real JVM. Distinct from [TypeAliasAcceptanceTest]'s own monomorphic,
 * non-`actual` fixture and from the generic platform-class alias fixture (a different, already closed
 * requirement): this fixture's whole value is proving the `actual`-qualified case reuses the existing
 * TYPEALIAS-01/02 mechanism verbatim, confirmed via a tasty-set parity check against a plain, non-`actual`
 * typealias control.
 */
class ActualTypeAliasAcceptanceTest {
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
        const val COMMON_SOURCE = """
            package kettle.monoalias
            expect class Clock { fun now(): Long }
            expect class Lock { fun lock(); fun unlock(); fun isLocked(): Boolean }
            fun stamp(c: Clock): String = "t=" + c.now()
            """

        //language=kotlin
        const val JVM_SOURCE = """
            package kettle.monoalias
            import java.util.concurrent.locks.ReentrantLock
            class FixedClock { fun now(): Long = 42L }
            actual typealias Clock = FixedClock
            actual typealias Lock = ReentrantLock
            fun newClock(): Clock = FixedClock()
            fun newLock(): Lock = ReentrantLock()
            """
    }

    private fun writeKmpFixture(tmp: Path): Pair<Path, Path> {
        val common = Files.createDirectories(tmp.resolve("common")).resolve("Clock.kt")
        val jvm = Files.createDirectories(tmp.resolve("jvm")).resolve("ClockJvm.kt")
        Files.writeString(common, COMMON_SOURCE.trimIndent())
        Files.writeString(jvm, JVM_SOURCE.trimIndent())
        return common to jvm
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val (common, jvm) = writeKmpFixture(tmp)
        val out = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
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
            "kettle.consumer.monoalias.$name",
            "run",
        )
    }

    @Test
    fun `a monomorphic actual typealias is nameable and executable from Scala`(
        @TempDir tmp: Path,
    ) {
        val value = run(
            tmp,
            "MonoAliasProbe",
            //language=Scala
            """
            package kettle.consumer.monoalias
            object MonoAliasProbe:
              def run: String =
                val c: kettle.monoalias.Clock = kettle.monoalias.newClock()
                val l: kettle.monoalias.Lock = kettle.monoalias.newLock()
                l.lock()
                val held = l.isLocked()
                l.unlock()
                kettle.monoalias.stamp(c) + "|" + c.now() + "|" + held + "|" + l.isLocked()
            """.trimIndent(),
        )
        println("KMP-03-PLUGIN-E2E: $value")
        assertEquals("t=42|42|true|false", value)
    }

    @Test
    fun `an actual typealias produces no classfile of its own`(
        @TempDir tmp: Path,
    ) {
        val (common, jvm) = writeKmpFixture(tmp)
        val out = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))

        println("KMP-03-PLUGIN-TASTY: " + out.files.filter { it.endsWith(".tasty") })
        assertTrue(
            "kettle/monoalias/FixedClock.class" in out.files,
            "expected FixedClock.class to be produced; files: ${out.files}",
        )
        assertTrue(
            "kettle/monoalias/Clock.class" !in out.files,
            "expect class Clock, actualised by an alias, must not produce its own classfile; files: ${out.files}",
        )
        assertTrue(
            "kettle/monoalias/Lock.class" !in out.files,
            "expect class Lock, actualised by an alias, must not produce its own classfile; files: ${out.files}",
        )
    }

    @Test
    fun `the actual typealias derives the same tasty set as an ordinary typealias`(
        @TempDir tmp: Path,
    ) {
        val (common, jvm) = writeKmpFixture(tmp)
        val kmp = KettleEmittedClasspath.fromFiles(tmp, listOf(common, jvm))
        assertTrue(
            kmp.kettleWarnings.isEmpty(),
            "expected no Kettle warnings on the kmp leg; got: ${kmp.kettleWarnings}",
        )

        //language=kotlin
        val plainCommonSource = """
            package kettle.monoalias
            fun stamp(c: Clock): String = "t=" + c.now()
            """
        val plainJvmSource = JVM_SOURCE.trimIndent().replace("actual ", "")

        val plainDir = Files.createDirectories(tmp.resolve("plain"))
        val plainCommon = plainDir.resolve("Clock.kt")
        val plainJvm = plainDir.resolve("ClockJvm.kt")
        Files.writeString(plainCommon, plainCommonSource.trimIndent())
        Files.writeString(plainJvm, plainJvmSource)

        val plain = KettleEmittedClasspath.fromFiles(tmp.resolve("plain-out"), listOf(plainCommon, plainJvm))
        assertTrue(
            plain.kettleWarnings.isEmpty(),
            "expected no Kettle warnings on the plain-typealias control; got: ${plain.kettleWarnings}",
        )

        val kmpTasty = kmp.files.filter { it.endsWith(".tasty") }.sorted()
        val plainTasty = plain.files.filter { it.endsWith(".tasty") }.sorted()
        println("KMP-03-PLUGIN-PARITY: kmp=$kmpTasty plain=$plainTasty")
        assertEquals(
            plainTasty,
            kmpTasty,
            "expected the actual-typealias tasty set to equal the plain-typealias control's",
        )
    }
}
