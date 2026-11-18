package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Measures, never gates: derives the pinned `arrow-core` census jar, has scalac reference every public member
 * that carries TASTY, and logs the per-cause counts. It asserts only facts that hold whatever the open
 * derivation gaps are, so a run reports the current surface without going red when a gap is still open.
 */
class DerivedSurfaceArrowCoreTest {
    private val census: List<Path> = System
        .getProperty("kettle.arrowCensus.arrow-core.files")
        .shouldNotBeNull()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    /** Derived signatures reference marker types that live in `kettle-runtime`, so scalac needs its jar. */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val coreJar: Path = census.single { it.fileName.toString().startsWith("arrow-core-jvm-") }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `every public member of the derived arrow-core jar is accounted for`(
        @TempDir tmp: Path,
    ) {
        val classpath = census - coreJar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(
                plainJar = coreJar,
                classpath = classpath,
                workRoot = tmp.resolve("work"),
                outJar = tmp.resolve("arrow-core-derived.jar"),
            ).jar

        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.shouldNotBeEmpty()
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        println("[DerivedSurfaceArrowCoreTest] ${coreJar.fileName}\n${report.summary()}")
        report.failed.forEach {
            println(
                "[DerivedSurfaceArrowCoreTest] FAILED ${it.member} [${it.cause}] ${it.detail}",
            )
        }
        report.unreferenced.forEach { println("[DerivedSurfaceArrowCoreTest] UNREFERENCED ${it.member}: ${it.reason}") }

        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.failed.forEach { it.cause.shouldNotBeBlank() }
    }
}
