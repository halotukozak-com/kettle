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
 * Derives the published Arrow jars that declare data classes nested in a sealed class or object (`Either.Left`,
 * `Eval.Now`, `ExitCase.Cancelled`, ...) and proves that scalac finds `copy` on the inferred type of every one of
 * them: no member fails with "is not defined in inferred type", and every listed member is accounted for as
 * referenced, unreferenced or failed. It does not assert anything about other causes.
 */
class ArrowNestedCopyProofTest {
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

    private fun proveCopyResolves(artifact: String, tmp: Path) {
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

        println("[ArrowNestedCopyProofTest] $artifact\n${report.summary()}")
        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.failed.filter { "is not defined in inferred type" in it.detail }.shouldBeEmpty()
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the derived arrow-eval jar resolves copy on every nested data class`(
        @TempDir tmp: Path,
    ) = proveCopyResolves("arrow-eval", tmp)

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the derived arrow-core jar resolves copy on every nested data class`(
        @TempDir tmp: Path,
    ) = proveCopyResolves("arrow-core", tmp)

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the derived arrow-fx-coroutines jar resolves copy on every nested data class`(
        @TempDir tmp: Path,
    ) = proveCopyResolves("arrow-fx-coroutines", tmp)
}
