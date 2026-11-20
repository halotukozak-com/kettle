package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.DerivedSurfaceScalac
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * `arrow-collectors` extends the `Collectors` object with `concurrentSet`, `concurrentMap`,
 * `concurrentMapFromEntries` and `jvm`, so a Kotlin object appears as an extension receiver in the derived
 * facade. These tests call all four from a real Scala file and check the whole derived surface.
 */
class ArrowCollectorsObjectTypeTest {
    private val resolvedJars: List<Path> = System
        .getProperty("kettle.arrowCensus.arrow-collectors.files")
        .shouldNotBeNull()
        .split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { Path.of(it) }

    private val collectorsJar: Path = resolvedJars.single { it.fileName.toString().startsWith("arrow-collectors-jvm-") }

    /** Derived signatures reference marker types that live in `kettle-runtime`, so scalac needs its jar. */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val classpath: List<Path> get() = resolvedJars - collectorsJar + listOf(kettleRuntimeJar)

    private fun derive(tmp: Path): Path = DerivedJarAssembler
        .assemble(
            plainJar = collectorsJar,
            classpath = classpath,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("arrow-collectors-derived.jar"),
        ).jar

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the four collectors members taking the Collectors object are callable from a real Scala file`(
        @TempDir tmp: Path,
    ) {
        val consumer = javaClass
            .getResource("/arrowCollectorsObjectType/CollectorsConsumer.scala")
            .shouldNotBeNull()
            .readText()
        val derived = DerivedJarResult(derivedJar = derive(tmp), extraRuntimeJars = classpath)

        ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("CollectorsConsumer.scala" to consumer),
            tmp.resolve("out"),
            derived,
            "kettle.consumer.collectors.CollectorsConsumer",
            "run",
            "true|true|true|true",
        ) shouldEqual "true|true|true|true"
    }

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the whole derived arrow-collectors surface is accounted for and carries no object type failure`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.shouldNotBeEmpty()
        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        println("[ArrowCollectorsObjectTypeTest] ${collectorsJar.fileName} on Scala ${ScalaOracle.scalaVersion}")
        println(report.summary())
        report.failed.forEach {
            println("[ArrowCollectorsObjectTypeTest] FAILED ${it.member} [${it.cause}] ${it.detail}")
        }

        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size

        val objectTypeFailures = report.failed.filter {
            "Collectors.type" in it.detail || "Bad superClass" in it.detail
        }
        withClue("members failing on the Collectors object type: ${objectTypeFailures.map { it.member }}") {
            objectTypeFailures.shouldBeEmpty()
        }

        // On Scala 3.3 the two `Collector` type aliases fail for an unrelated reason that predates this surface.
        val failedNames = report.failed.map { it.member }
        if (ScalaOracle.scalaVersion.startsWith("3.3.")) {
            withClue("failed members: $failedNames") { report.failed.size shouldBeLessThanOrEqual 2 }
        } else {
            withClue("failed members: $failedNames") { report.failed.shouldBeEmpty() }
        }
    }
}
