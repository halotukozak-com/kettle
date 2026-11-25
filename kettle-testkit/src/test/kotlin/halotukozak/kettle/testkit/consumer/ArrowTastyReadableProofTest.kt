package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Derives published Arrow jars whose classes extend an applied generic class (`Some[T] : Option[T]`,
 * `Either`, `Ior`, `Eval`, ...) and proves that tasty-query reads every `.tasty` entry of the result: no member
 * fails with the `tasty-unreadable` cause, and every listed member is accounted for as referenced, unreferenced
 * or failed. It does not assert anything about other causes.
 */
class ArrowTastyReadableProofTest {
    /** Derived signatures reference marker types that live in `kettle-runtime`, so scalac needs its jar. */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private fun census(artifact: String): List<Path> = System
        .getProperty("kettle.arrowCensus.$artifact.files")
        .shouldNotBeNull()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    private fun proveReadable(artifact: String, tmp: Path) {
        val census = census(artifact)
        val jar = census.single { it.fileName.toString().startsWith("$artifact-jvm-") }
        val classpath = census - jar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(
                plainJar = jar,
                classpath = classpath,
                workRoot = tmp.resolve("work"),
                outJar = tmp.resolve("$artifact-derived.jar"),
            ).jar

        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.shouldNotBeEmpty()
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.failed.filter { it.cause == "tasty-unreadable" }.shouldBeEmpty()
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the derived arrow-eval jar has no unreadable TASTY entry`(
        @TempDir tmp: Path,
    ) {
        proveReadable("arrow-eval", tmp)
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the derived arrow-core jar has no unreadable TASTY entry`(
        @TempDir tmp: Path,
    ) {
        proveReadable("arrow-core", tmp)
    }
}
