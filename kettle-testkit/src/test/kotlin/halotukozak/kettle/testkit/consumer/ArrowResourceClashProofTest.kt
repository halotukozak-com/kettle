package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * `arrow-fx-coroutines` declares the top-level function `resource` in `arrow.fx.coroutines` and a package
 * `arrow.fx.coroutines.resource`. Scala resolves `arrow.fx.coroutines.resource` to the package, so the function
 * is only reachable through its file facade; the surface reference has to use that spelling.
 */
class ArrowResourceClashProofTest {
    private val probeFiles: List<Path> = System
        .getProperty("kettle.arrowCensus.arrow-fx-coroutines.files")
        .shouldNotBeNull()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val fxJar: Path = probeFiles.single { it.fileName.toString().startsWith("arrow-fx-coroutines-jvm-") }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the resource functions next to the resource package compile and every member is accounted for`(
        @TempDir tmp: Path,
    ) {
        val classpath = probeFiles - fxJar + listOf(kettleRuntimeJar)
        val derived = DerivedJarAssembler
            .assemble(
                plainJar = fxJar,
                classpath = classpath,
                workRoot = tmp.resolve("work"),
                outJar = tmp.resolve("arrow-fx-coroutines-derived.jar"),
            ).jar

        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        val resourceFunctions = listOf(
            "arrow.fx.coroutines.Resource\$package.resource#1",
            "arrow.fx.coroutines.Resource\$package.resource#2",
        )
        withClue({ "failures on the resource functions: ${report.failed.filter { it.member in resourceFunctions }}" }) {
            report.failed.filter { it.member in resourceFunctions }.shouldBeEmpty()
        }
        report.failed.filter { "does not take parameters" in it.detail }.shouldBeEmpty()
        resourceFunctions.forEach { report.ok.map { ok -> ok.member } shouldContain it }
        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
    }
}
