package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Derives the headline jars of Ktor server core, MockK, clikt, arrow-fx-coroutines, Kotest assertions, Okio,
 * SQLDelight runtime and kotlinx-io together and loads them on ONE shared classpath. The two four-library
 * collision tests only see their own half; this one shows whether any pair across the two halves ships the
 * same `.class`/`.tasty` entry, gets a `$package` facade in the same Scala package (Dotty's "Toplevel
 * definition ... is defined in ... and also in ..." package-merge limit), or shadows a plain sibling jar.
 *
 * The sibling union drops every headline artifact: a library that is a headline here (kotlinx-io-core-jvm
 * 0.9.2) must not appear a second time as a plain jar of another version (Ktor's 0.9.1).
 *
 * Verdicts are for the Scala 3.9.0 compiler this suite runs.
 */
class Community2AllEightCollisionTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("dev.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val derivedStdlibJar: Path = System.getProperty("java.class.path")
        .split(File.pathSeparator)
        .map { Path.of(it) }
        .singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
        ?: error("expected exactly one kotlin-stdlib-derived.jar on java.class.path")

    private fun filesFor(systemProperty: String): List<Path> = (
        System.getProperty(systemProperty)
            ?: error("$systemProperty is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private fun selectHeadline(files: List<Path>, exactFileName: String): Path =
        files.singleOrNull { it.fileName.toString() == exactFileName }
            ?: error("expected exactly one $exactFileName in the resolved file list: $files")

    private class Probe(val label: String, val headline: Path, val siblings: List<Path>)

    private fun probe(label: String, systemProperty: String, headlineFileName: String): Probe {
        val files = filesFor(systemProperty)
        val headline = selectHeadline(files, headlineFileName)
        return Probe(label, headline, files.filterNot { it == headline })
    }

    private fun sharedKeys(sets: List<Set<String>>): List<String> = sets.flatten()
        .groupingBy { it }
        .eachCount()
        .filterValues { it > 1 }
        .keys
        .sorted()

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `the eight derived jars are checked together for namespace collision and a combined consumer compiles`(
        @TempDir tmp: Path,
    ) {
        val ktorCoreFiles = filesFor("kettle.ktorServerCoreJvm.files")
        val ktorTestHostFiles = filesFor("kettle.ktorServerTestHostJvm.files")
        val ktorLib = selectHeadline(ktorCoreFiles, "ktor-server-core-jvm-3.6.1.jar")
        val ktor = Probe("ktor", ktorLib, (ktorCoreFiles + ktorTestHostFiles).distinct().filterNot { it == ktorLib })
        val ktorGlueFixtureJar = Path.of(
            System.getProperty("kettle.ktorGlueFixture.jar")
                ?: error("kettle.ktorGlueFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )

        val probes = [
            ktor,
            probe("mockk", "kettle.mockkJvm.files", "mockk-jvm-1.14.11.jar"),
            probe("clikt", "kettle.cliktJvm.files", "clikt-mordant-jvm.jar"),
            probe("arrowfx", "kettle.arrowFxCoroutinesJvm.files", "arrow-fx-coroutines-jvm-2.3.0.jar"),
            probe("kotest", "kettle.kotestAssertionsCoreJvm.files", "kotest-assertions-core-jvm-6.2.6.jar"),
            probe("okio", "kettle.okioJvm.files", "okio-jvm-3.18.2.jar"),
            probe("sqldelight", "kettle.sqldelightRuntimeJvm.files", "runtime-jvm-2.4.1.jar"),
            probe("kotlinx-io", "kettle.kotlinxIoCoreJvm.files", "kotlinx-io-core-jvm-0.9.2.jar"),
        ]

        val derivedJars = probes.map { p ->
            DerivedJarAssembler.assemble(
                plainJar = p.headline,
                classpath = p.siblings,
                workRoot = tmp.resolve("${p.label}-work"),
                outJar = tmp.resolve("${p.label}-derived.jar"),
            ).jar
        }
        println("COMMUNITY2-DERIVED-JARS: $derivedJars")

        val duplicateEntries = sharedKeys(derivedJars.map(::classAndTastyEntries))
        println("COMMUNITY2-DUPLICATE-ENTRIES: $duplicateEntries")

        val sharedFacadePackages = sharedKeys(derivedJars.map(::packageFacadeDirectories))
        println("COMMUNITY2-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        val allSiblings = collisionDedupeByHighestVersion(probes.flatMap { it.siblings })
        println("COMMUNITY2-UNION-SIBLINGS-UNFILTERED: $allSiblings")
        val headlineKeys = probes.map { collisionArtifactKey(it.headline.fileName.toString()) }.toSet()
        val unionSiblings = allSiblings.filterNot { collisionArtifactKey(it.fileName.toString()) in headlineKeys }
        println("COMMUNITY2-UNION-SIBLINGS: $unionSiblings")

        val siblingEntries = unionSiblings
            .filterNot { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
            .associateWith(::classAndTastyEntries)
        val derivedVsSibling = derivedJars.flatMap { derived ->
            val entries = classAndTastyEntries(derived)
            siblingEntries.flatMap { (sibling, sibEntries) ->
                (entries intersect sibEntries).map { "${derived.fileName} / ${sibling.fileName}: $it" }
            }
        }.sorted()
        println("COMMUNITY2-DERIVED-VS-SIBLING-DUPLICATES: $derivedVsSibling")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            $$"Scala packages receiving a $package facade from more than one jar: $$sharedFacadePackages",
        )
        assertTrue(derivedVsSibling.isEmpty(), "derived jar entries shadowed by a sibling jar: $derivedVsSibling")

        //language=Scala
        val combinedSrc = """
            package kettle.consumer.community2

            import java.util.function.Supplier
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import io.ktor.server.engine.ApplicationEnvironmentBuilder
            import io.ktor.server.routing.{RootRouteSelector, Route, RoutingNode, route}
            import io.mockk.{MockK, MockKDsl, MockKMatcherScope, MockKVerificationScope, Ordering}
            import com.github.ajalt.clikt.core.{CliktCommand, CoreCliktCommandKt}
            import com.github.ajalt.clikt.parameters.arguments.ArgumentKt
            import com.github.ajalt.clikt.parameters.options.OptionWithValuesKt
            import arrow.fx.coroutines.{CountDownLatch, ExitCase}

            enum Suit extends java.lang.Enum[Suit]:
              case Hearts, Spades

            object KtorCombinedProbe:
              def direct: String =
                val environment = new ApplicationEnvironmentBuilder().build()
                val root: Route = new RoutingNode(null, new RootRouteSelector(""), false, environment)
                val admin = root.route("/admin", (r: Route) => ())
                admin.selector.toString()

              def glue: String = kettle.ktorglue.KtorGlueKt.runRoutingSmokeTest()

            object MockkCombinedProbe:
              private def verifyFails(mock: Supplier[String], exactly: Int): Boolean =
                try
                  MockKDsl.INSTANCE.internalVerify(
                    Ordering.UNORDERED, false, 1, Integer.MAX_VALUE, exactly, 0L,
                    (_: MockKVerificationScope) => { mock.get(); kotlin.Unit.INSTANCE })
                  false
                catch case _: AssertionError => true

              def run: String = MockK.useImpl[String](() => {
                val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Supplier[String]])
                val mock: Supplier[String] = MockKDsl.INSTANCE.internalMockkClass(
                  kClass, null, false, Array.empty, false, (_: Supplier[String]) => kotlin.Unit.INSTANCE)
                MockKDsl.INSTANCE
                  .internalEvery[String]((_: MockKMatcherScope) => mock.get())
                  .returns("stubbed-value")
                val value = mock.get()
                value + "|verifyFailed=" + verifyFails(mock, -1) + "|wrongCountFailed=" + verifyFails(mock, 3)
              })

            object Props:
              def of(name: String): kotlin.reflect.KProperty[?] =
                kotlin.jvm.internal.Reflection.property1(
                  new kotlin.jvm.internal.PropertyReference1Impl(classOf[CliktSmokeCommand], name, "get" + name, 0))

            class CliktSmokeCommand extends CliktCommand("smoke"):
              val nameArg =
                ArgumentKt.argument(this, "name", "a name", java.util.Map.of(), null).provideDelegate(this, Props.of("nameArg"))
              val greetingOpt =
                OptionWithValuesKt.option(this, Array("--greeting"), "a greeting prefix", null, false, null,
                  java.util.Map.of(), null, null, false).provideDelegate(this, Props.of("greetingOpt"))

              override def run(): Unit = ()

            object CliktCombinedProbe:
              def run: String =
                val cmd = new CliktSmokeCommand()
                CoreCliktCommandKt.parse(cmd, Array("kettle", "--greeting", "hi"))
                cmd.nameArg.getValue(cmd, Props.of("nameArg")) + "|" + cmd.greetingOpt.getValue(cmd, Props.of("greetingOpt")) + "|" + cmd.getCommandName()

            object ArrowFxCombinedProbe:
              def run: String =
                val completed: ExitCase = ExitCase.Completed
                val cancelled: ExitCase = new ExitCase.Cancelled(new java.util.concurrent.CancellationException("c"))
                val failed: ExitCase = new ExitCase.Failure(new RuntimeException("boom"))
                val viaCompanion: ExitCase = ExitCase.ExitCase(new RuntimeException("viaCompanion"))
                val kinds = List(completed, cancelled, failed, viaCompanion).map(_.getClass.getSimpleName)
                val latch = new CountDownLatch(2L)
                val before = latch.count()
                latch.countDown()
                val afterOne = latch.count()
                val fut = Future.fromSuspend[Unit]:
                  latch.countDown()
                  latch.await()
                scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(5).seconds)
                kinds.mkString(",") + "|" + cancelled.toString + "|" + before + "," + afterOne + "," + latch.count()

            object KotestCombinedProbe:
              def run: String =
                import io.kotest.matchers.*
                import io.kotest.matchers.string.*
                val base = "alpha"
                val r1 = base.shouldBe("alpha")
                val r2 = base.shouldContain("lph")
                r1 + "," + r2

            object OkioCombinedProbe:
              def run: String =
                val b = new okio.Buffer()
                b.writeUtf8("hello")
                val size = b.size
                val text = b.readUtf8()
                size.toString + "," + text

            object SqldelightCombinedProbe:
              def run: String =
                val adapter = new app.cash.sqldelight.EnumColumnAdapter[Suit](Array(Suit.Hearts, Suit.Spades))
                val encoded = adapter.encode(Suit.Hearts)
                val decoded = adapter.decode("Spades")
                encoded + "," + decoded.name()

            object KotlinxIoCombinedProbe:
              def run: String =
                val buf = kotlinx.io.Buffer()
                buf.writeByte(65)
                val b = buf.readByte()
                val empty = buf.exhausted()
                b.toInt.toString + "," + empty.toString

            object Combined:
              def run: String =
                KtorCombinedProbe.direct + "|" + KtorCombinedProbe.glue + "||" + MockkCombinedProbe.run + "||" +
                  CliktCombinedProbe.run + "||" + ArrowFxCombinedProbe.run + "||" +
                  KotestCombinedProbe.run + "|" + OkioCombinedProbe.run + "|" +
                  SqldelightCombinedProbe.run + "|" + KotlinxIoCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val runtimeJars = unionSiblings + listOf(ktorGlueFixtureJar, kettleRuntimeJar, derivedStdlibJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            derivedJars + runtimeJars,
        )
        println("[Community2AllEightCollisionTest] combined compile result.success=${result.success}")
        println("[Community2AllEightCollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        assertTrue(
            "Toplevel definition" !in result.output,
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + derivedJars + runtimeJars,
            "kettle.consumer.community2.Combined",
            "run",
        )
        println("COMMUNITY2-COMBINED-E2E: $value")
        assertEquals(
            "admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||" +
                $$"ExitCase$Completed$,Cancelled,Failure,Failure|" +
                "Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0||" +
                "alpha,alpha|5,hello|Hearts,Spades|65,true",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
