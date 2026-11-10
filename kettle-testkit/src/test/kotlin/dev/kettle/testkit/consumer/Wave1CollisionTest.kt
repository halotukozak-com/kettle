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
import kotlin.io.path.toPath

/** The artifact identity of a jar file name, with its trailing `-<version>.jar` suffix stripped. */
private fun artifactKey(fileName: String): String {
    val withoutExt = fileName.removeSuffix(".jar")
    val match = Regex("^(.*?)-\\d.*$").matchEntire(withoutExt)
    return match?.groupValues?.get(1) ?: withoutExt
}

/** De-duplicates [paths] to one entry per [artifactKey], keeping the lexicographically highest file name. */
private fun dedupeByHighestVersion(paths: List<Path>): List<Path> = paths
    .distinct()
    .groupBy { artifactKey(it.fileName.toString()) }
    .map { [_, group] -> group.maxByOrNull { it.fileName.toString() }!! }

/**
 * Checks the headline jars of Ktor server core, MockK, clikt and arrow-fx-coroutines together, something no
 * single-library proof test can show on its own: whether deriving all four into separate jars and loading
 * them on ONE shared classpath makes Scala 3 merge two pickled `$package` facades that each contribute the
 * same top-level name to one package (Dotty's "Toplevel definition ... is defined in ... and also in ..."
 * package-merge limit), or makes two jars ship the very same `.class`/`.tasty` entry path and shadow each
 * other.
 *
 * Scope: only these four libraries are combined here. A broader check that adds the libraries of the
 * neighbouring sweep wave is a separate, later job and is deliberately not attempted by this class.
 */
class Wave1CollisionTest {
    /**
     * The `kettle-runtime` jar, which carries `FutureContinuation`; the arrow-fx-coroutines suspend facade
     * only resolves against it.
     */
    private val kettleRuntimeJar: Path =
        Class.forName("dev.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI()
            .toPath()

    /**
     * The derived kotlin-stdlib jar that `kettle-runtime` itself runs against: its Scala-side module classes
     * (such as `kotlin.coroutines.EmptyCoroutineContext$`) are needed by `Future.fromSuspend` at run time.
     */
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

    @Test
    @Timeout(value = 40, unit = TimeUnit.MINUTES)
    fun `the four derived jars are checked together for namespace collision and a combined consumer compiles`(
        @TempDir tmp: Path,
    ) {
        val ktorCoreFiles = filesFor("kettle.ktorServerCoreJvm.files")
        val ktorTestHostFiles = filesFor("kettle.ktorServerTestHostJvm.files")
        val ktorLib = selectHeadline(ktorCoreFiles, "ktor-server-core-jvm-3.6.1.jar")
        val ktorSiblings = (ktorCoreFiles + ktorTestHostFiles).distinct().filterNot { it == ktorLib }
        val ktorGlueFixtureJar = Path.of(
            System.getProperty("kettle.ktorGlueFixture.jar")
                ?: error("kettle.ktorGlueFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
        )

        val mockkFiles = filesFor("kettle.mockkJvm.files")
        val mockkLib = selectHeadline(mockkFiles, "mockk-jvm-1.14.11.jar")
        val mockkSiblings = mockkFiles.filterNot { it == mockkLib }

        val cliktFiles = filesFor("kettle.cliktJvm.files")
        val cliktLib = selectHeadline(cliktFiles, "clikt-mordant-jvm.jar")
        val cliktSiblings = cliktFiles.filterNot { it == cliktLib }

        val arrowFxFiles = filesFor("kettle.arrowFxCoroutinesJvm.files")
        val arrowFxLib = selectHeadline(arrowFxFiles, "arrow-fx-coroutines-jvm-2.3.0.jar")
        val arrowFxSiblings = arrowFxFiles.filterNot { it == arrowFxLib }

        val ktorDerived = DerivedJarAssembler.assemble(
            plainJar = ktorLib,
            classpath = ktorSiblings,
            workRoot = tmp.resolve("ktor-work"),
            outJar = tmp.resolve("ktor-derived.jar"),
        )
        val mockkDerived = DerivedJarAssembler.assemble(
            plainJar = mockkLib,
            classpath = mockkSiblings,
            workRoot = tmp.resolve("mockk-work"),
            outJar = tmp.resolve("mockk-derived.jar"),
        )
        val cliktDerived = DerivedJarAssembler.assemble(
            plainJar = cliktLib,
            classpath = cliktSiblings,
            workRoot = tmp.resolve("clikt-work"),
            outJar = tmp.resolve("clikt-derived.jar"),
        )
        val arrowFxDerived = DerivedJarAssembler.assemble(
            plainJar = arrowFxLib,
            classpath = arrowFxSiblings,
            workRoot = tmp.resolve("arrowfx-work"),
            outJar = tmp.resolve("arrowfx-derived.jar"),
        )

        val derivedJars = [ktorDerived.jar, mockkDerived.jar, cliktDerived.jar, arrowFxDerived.jar]
        println("WAVE1-DERIVED-JARS: $derivedJars")

        val duplicateEntries = derivedJars.map(::classAndTastyEntries)
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE1-DUPLICATE-ENTRIES: $duplicateEntries")

        val sharedFacadePackages = derivedJars.map(::packageFacadeDirectories)
            .flatten()
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .sorted()
        println("WAVE1-SHARED-FACADE-PACKAGES: $sharedFacadePackages")

        assertTrue(duplicateEntries.isEmpty(), "duplicate .class/.tasty entries across derived jars: $duplicateEntries")
        assertTrue(
            sharedFacadePackages.isEmpty(),
            $$"Scala packages receiving a $package facade from more than one jar: $$sharedFacadePackages",
        )

        // The union of every library's own siblings, de-duplicated to one jar per artifact at its highest
        // version. kotlinx-coroutines-core-jvm resolves at 1.10.2 on the MockK probe and at 1.11.0 on the
        // Ktor and arrow-fx-coroutines probes, so the union keeps 1.11.0. The MockK entry points called
        // below (internalMockkClass, internalEvery, internalVerify) never call into kotlinx-coroutines-core
        // themselves; a failure traceable only to this version choice would be a transitive-dependency
        // scope note, not a namespace collision between the derived jars.
        val unionSiblings = dedupeByHighestVersion(
            ktorSiblings + mockkSiblings + cliktSiblings + arrowFxSiblings,
        )
        println("WAVE1-UNION-SIBLINGS: $unionSiblings")

        // Already-passing calls taken from each library's own proof test: Ktor's direct derived route call
        // and its glue round trip, MockK's internalMockkClass/internalEvery/internalVerify round trip,
        // clikt's argument()/option()/parse() round trip, arrow-fx-coroutines' ExitCase hierarchy and
        // CountDownLatch.
        //language=Scala
        val combinedSrc = """
            package kettle.consumer.wave1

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

            object Combined:
              def run: String =
                KtorCombinedProbe.direct + "|" + KtorCombinedProbe.glue + "||" + MockkCombinedProbe.run + "||" +
                  CliktCombinedProbe.run + "||" + ArrowFxCombinedProbe.run
        """.trimIndent()

        val outDir = tmp.resolve("out")
        val runtimeJars = unionSiblings + listOf(ktorGlueFixtureJar, kettleRuntimeJar, derivedStdlibJar)
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("Combined.scala" to combinedSrc),
            outDir,
            derivedJars + runtimeJars,
        )
        println("[Wave1CollisionTest] combined compile result.success=${result.success}")
        println("[Wave1CollisionTest] combined compiler output:\n${result.output}")
        assertTrue(result.success, "expected the combined -Werror compile to succeed\n\n${result.output}")
        // "Toplevel definition" is Dotty's own wording for the package-merge collision this check exists to
        // catch; its absence from a successful compile is the positive result.
        assertTrue(
            "Toplevel definition" !in result.output,
            "expected zero package-merge collisions; compiler output:\n\n${result.output}",
        )

        val value = ScalaOracle.invokeObjectMethod(
            listOf(outDir) + derivedJars + runtimeJars,
            "kettle.consumer.wave1.Combined",
            "run",
        )
        println("WAVE1-COMBINED-E2E: $value")
        assertEquals(
            "admin|hello, kettle||stubbed-value|verifyFailed=false|wrongCountFailed=true||kettle|hi|smoke||" +
                $$"ExitCase$Completed$,Cancelled,Failure,Failure|" +
                "Cancelled(exception=java.util.concurrent.CancellationException: c)|2,1,0",
            value,
            "the concatenation of each library's own already-passing call, run together on one shared classpath",
        )
    }
}
