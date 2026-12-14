package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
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
 * The real, unmodified `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0` jar is derived through the real production
 * [DerivedJarAssembler], and real Scala 3 consumers drive its sealed-shaped `ExitCase` hierarchy (including the
 * companion factory), its generic multi-branch suspend `parZip`, and the suspend `CountDownLatch.await` class
 * member through Kettle's `Future.fromSuspend` bridge.
 *
 * The consumers call the derived Scala surface; `kettle-runtime` rides along on the classpath because a derived
 * suspend-shaped signature references `CoroutineSuspended`.
 */
class ArrowFxCoroutinesRealLibraryConsumerProofTest {
    private val arrowFxFiles: List<Path> = withClue(
        "kettle.arrowFxCoroutinesJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.arrowFxCoroutinesJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path =
        withClue("expected exactly one arrow-fx-coroutines-jvm-2.3.0.jar (exact filename) in: $arrowFxFiles") {
            arrowFxFiles
                .singleOrNull { it.fileName.toString() == "arrow-fx-coroutines-jvm-2.3.0.jar" }
                .shouldNotBeNull()
        }

    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    private val siblings: List<Path> = arrowFxFiles.filterNot { it == libJar }

    /**
     * The derived kotlin-stdlib jar that `kettle-runtime` itself runs against: its Scala-side module classes
     * (such as `kotlin.coroutines.EmptyCoroutineContext$`) are needed by `Future.fromSuspend` at run time.
     */
    private val derivedStdlibJar: Path = withClue("expected exactly one kotlin-stdlib-derived.jar on java.class.path") {
        System
            .getProperty("java.class.path")
            .split(File.pathSeparator)
            .map { Path.of(it) }
            .singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
            .shouldNotBeNull()
    }

    private val consumerRuntime: List<Path> = siblings + listOf(kettleRuntimeJar, derivedStdlibJar)

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("arrowfx-work"),
            outJar = tmp.resolve("arrowfx-derived.jar"),
        )
        val prefix = "[ArrowFxCoroutinesRealLibraryConsumerProofTest]"
        println(
            buildString {
                appendLine("$prefix Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("$prefix plain jar: $libJar")
                appendLine("$prefix runtime jar: $kettleRuntimeJar")
                appendLine("$prefix classpath: $siblings")
                appendLine("$prefix derived jar: ${d.jar}")
                appendLine("$prefix frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("$prefix skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("$prefix mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("$prefix derived .tasty entries: ${DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()}")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and the entry points this test drives are not refused`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val refused = d.mapperUnsupported.map { it.declarationName.toString() }
        println("ARROWFX-SKIPPED: ${d.skipped.size}")
        println("ARROWFX-UNSUPPORTED: ${d.mapperUnsupported.size}")
        println("ARROWFX-FRONTEND-DIAGNOSTICS: ${d.frontEndDiagnostics.size}")
        println("ARROWFX-REFUSED-NAMES: ${refused.distinct().sorted()}")

        d.skipped.shouldBeEmpty()
        val entries = DerivedTastyInspector.tastyEntries(d.jar).keys
        entries shouldContainAll listOf(
            "arrow/fx/coroutines/ExitCase.tasty",
            "arrow/fx/coroutines/CountDownLatch.tasty",
        )
        // fixedRate's Duration overload keeps its own type next to the Long one.
        refused.shouldBeEmpty()
        val drivenSubjects =
            setOf("ExitCase", "arrow/fx/coroutines/ExitCase", "CountDownLatch", "arrow/fx/coroutines/CountDownLatch")
        d.frontEndDiagnostics.filter { it.subject.toString() in drivenSubjects }.shouldBeEmpty()
        d.frontEndDiagnostics.shouldNotBeEmpty()
        d.frontEndDiagnostics.forAll {
            (it.subject.toString() == "errorOrNull" || it.reason.contains("ANNOTATION_CLASS")).shouldBeTrue()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the ExitCase hierarchy is constructed and built through its companion factory`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "ExitCaseConsumer.scala" to """
                package kettle.consumer.arrowfx

                import arrow.fx.coroutines.ExitCase

                object ExitCaseConsumer {
                  def run(): String = {
                    val completed: ExitCase = ExitCase.Completed
                    val cancelled: ExitCase = new ExitCase.Cancelled(new java.util.concurrent.CancellationException("c"))
                    val failed: ExitCase = new ExitCase.Failure(new RuntimeException("boom"))
                    val viaCompanion: ExitCase = ExitCase.ExitCase(new RuntimeException("viaCompanion"))
                    val kinds = List(completed, cancelled, failed, viaCompanion).map(_.getClass.getSimpleName)
                    kinds.mkString(",") + "|" + cancelled.toString
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-exitcase-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.ExitCaseConsumer",
            methodName = "run",
            expected = EXIT_CASE_EXPECTED,
        )
        println("ARROWFX-EXITCASE: $value")
        value shouldEqual EXIT_CASE_EXPECTED
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `parZip runs two suspend branches and combines them through the bridge`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "ParZipConsumer.scala" to """
                package kettle.consumer.arrowfx

                import halotukozak.kettle.runtime.{CoroutineSuspended, fromSuspend, suspend, suspend3}
                import scala.concurrent.Future
                import kotlinx.coroutines.CoroutineScope

                object ParZipConsumer {
                  def run(): String = {
                    val branch1 = suspend[CoroutineScope, Integer](_ => Integer.valueOf(1))
                    val branch2 = suspend[CoroutineScope, Integer](_ => Integer.valueOf(2))
                    val combine = suspend3[CoroutineScope, Integer, Integer, Integer]((_, a, b) => Integer.valueOf(a.intValue() + b.intValue()))
                    val fut = Future.fromSuspend[Integer] { c ?=>
                      arrow.fx.coroutines.ParZipKt.parZip[Integer, Integer, Integer](branch1, branch2, combine, c)
                        .asInstanceOf[Integer | CoroutineSuspended]
                    }
                    scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(5).seconds).toString
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-parzip-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.ParZipConsumer",
            methodName = "run",
            expected = "3",
        )
        println("ARROWFX-PARZIP: $value")
        value shouldEqual "3"
    }

    /**
     * `raceN` and `parZip` declare one overload with and one without the `CoroutineContext` parameter, and the
     * Kotlin default for it resolves to the one without. Both arities run, and the winner and the sum are the
     * values the same Kotlin calls return.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `raceN and parZip run with and without the CoroutineContext argument`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "RaceParZipConsumer.scala" to """
                package kettle.consumer.arrowfx

                import halotukozak.kettle.runtime.{CoroutineSuspended, fromSuspend, suspend, suspend3}
                import kotlin.coroutines.{Continuation, EmptyCoroutineContext}
                import arrow.core.Either
                import kotlinx.coroutines.CoroutineScope
                import scala.concurrent.Future

                object RaceParZipConsumer {
                  private def await[T](call: Continuation[T] => Object): String =
                    scala.concurrent.Await.result(
                      Future.fromSuspend[T] { c ?=> call(c).asInstanceOf[T | CoroutineSuspended] },
                      scala.concurrent.duration.DurationInt(20).seconds,
                    ).toString

                  def run(): String = {
                    val fast = suspend[CoroutineScope, Integer](_ => Integer.valueOf(1))
                    val slow = suspend[CoroutineScope, Integer](_ => { Thread.sleep(300); Integer.valueOf(2) })
                    val one = suspend[CoroutineScope, Integer](_ => Integer.valueOf(1))
                    val two = suspend[CoroutineScope, Integer](_ => Integer.valueOf(2))
                    val sum = suspend3[CoroutineScope, Integer, Integer, Integer]((_, a, b) => Integer.valueOf(a.intValue() + b.intValue()))
                    List(
                      "race=" + await[Either[? <: Integer, ? <: Integer]](c => arrow.fx.coroutines.Race2Kt.raceN[Integer, Integer](fast, slow, c)),
                      "raceCtx=" + await[Either[? <: Integer, ? <: Integer]](c => arrow.fx.coroutines.Race2Kt.raceN[Integer, Integer](EmptyCoroutineContext.INSTANCE, fast, slow, c)),
                      "parZip=" + await[Integer](c => arrow.fx.coroutines.ParZipKt.parZip[Integer, Integer, Integer](one, two, sum, c)),
                      "parZipCtx=" + await[Integer](c => arrow.fx.coroutines.ParZipKt.parZip[Integer, Integer, Integer](EmptyCoroutineContext.INSTANCE, one, two, sum, c)),
                    ).mkString("|")
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-race-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.RaceParZipConsumer",
            methodName = "run",
            expected = RACE_PARZIP_EXPECTED,
        )
        println("ARROWFX-RACE-PARZIP: $value")
        value shouldEqual RACE_PARZIP_EXPECTED
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `CountDownLatch counts down and its suspend await completes through the bridge`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "CountDownLatchConsumer.scala" to """
                package kettle.consumer.arrowfx

                import halotukozak.kettle.runtime.fromSuspend
                import scala.concurrent.Future
                import arrow.fx.coroutines.CountDownLatch

                object CountDownLatchConsumer {
                  def run(): String = {
                    val latch = new CountDownLatch(2L)
                    val before = latch.count()
                    latch.countDown()
                    val afterOne = latch.count()
                    val fut = Future.fromSuspend[Unit] {
                      latch.countDown()
                      latch.await()
                    }
                    scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(5).seconds)
                    s"${'$'}before|${'$'}afterOne|${'$'}{latch.count()}"
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-latch-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.CountDownLatchConsumer",
            methodName = "run",
            expected = "2|1|0",
        )
        println("ARROWFX-LATCH: $value")
        value shouldEqual "2|1|0"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the contextual autoCloseable is called without its defaulted dispatcher and closes the resource`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "AutoCloseableConsumer.scala" to """
                package kettle.consumer.arrowfx

                import arrow.fx.coroutines.{resourceScope, ResourceScope}
                import arrow.fx.coroutines.resource.context.autoCloseable
                import halotukozak.kettle.runtime.{fromSuspend, suspend}
                import kotlin.coroutines.Continuation
                import scala.concurrent.Future

                object AutoCloseableConsumer {
                  def run(): String = {
                    var closed = false
                    val handle: AutoCloseable = () => closed = true
                    val body = suspend[ResourceScope, String] { scope =>
                      given ResourceScope = scope
                      // The acquisition returns at once, so this continuation is never resumed.
                      given Continuation[AutoCloseable] =
                        summon[Continuation[String]].asInstanceOf[Continuation[AutoCloseable]]
                      autoCloseable[AutoCloseable]((_: Continuation[AutoCloseable]) => handle)
                      "used"
                    }
                    val result = Future.fromSuspend[String] {
                      resourceScope[String](body)
                    }
                    val value = scala.concurrent.Await.result(result, scala.concurrent.duration.DurationInt(5).seconds)
                    s"${'$'}value|${'$'}closed"
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-autocloseable-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.AutoCloseableConsumer",
            methodName = "run",
            expected = "used|true",
        )
        println("ARROWFX-AUTOCLOSEABLE: $value")
        value shouldEqual "used|true"
    }

    /**
     * Both `fixedRate` overloads tick at their own period. A Duration of 100 ms reaching the Long host raw would
     * wait days, and 100 L reaching the Duration host raw would be 50 ns, so the elapsed time tells them apart.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `fixedRate ticks at its period through both the Duration and the Long overload`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = consumerRuntime)
        val sources = mapOf(
            "FixedRateConsumer.scala" to """
                package kettle.consumer.arrowfx

                import arrow.fx.coroutines.fixedRate
                import halotukozak.kettle.runtime.{CoroutineSuspended, fromSuspend}
                import kotlin.time.{DurationUnit, toDuration}
                import kotlinx.coroutines.flow.{Flow, FlowKt}
                import scala.concurrent.Future

                object FixedRateConsumer {
                  private def ticks(label: String, flow: Flow[Unit]): String = {
                    val start = System.nanoTime()
                    val fut = Future.fromSuspend[java.util.List[? <: Unit]] { c ?=>
                      FlowKt.toList(FlowKt.take(flow, 3), new java.util.ArrayList[Unit](), c)
                        .asInstanceOf[java.util.List[? <: Unit] | CoroutineSuspended]
                    }
                    val count = scala.concurrent.Await.result(fut, scala.concurrent.duration.DurationInt(30).seconds).size
                    val elapsedMillis = (System.nanoTime() - start) / 1000000L
                    s"${'$'}label:${'$'}count:${'$'}{elapsedMillis >= 250L && elapsedMillis < 20000L}"
                  }

                  def run(): String = {
                    val period = 100L.toDuration(DurationUnit.MILLISECONDS)
                    List(
                      ticks("duration", fixedRate(period)),
                      ticks("duration-undampened", fixedRate(period, false)),
                      ticks("long", fixedRate(100L)),
                    ).mkString("|")
                  }
                }
            """.trimIndent(),
        )
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("arrowfx-fixedrate-out"),
            derived = derived,
            objectFqn = "kettle.consumer.arrowfx.FixedRateConsumer",
            methodName = "run",
            expected = FIXED_RATE_EXPECTED,
        )
        println("ARROWFX-FIXEDRATE: $value")
        value shouldEqual FIXED_RATE_EXPECTED
    }

    private companion object {
        const val FIXED_RATE_EXPECTED = "duration:3:true|duration-undampened:3:true|long:3:true"

        const val RACE_PARZIP_EXPECTED = "race=Either.Left(1)|raceCtx=Either.Left(1)|parZip=3|parZipCtx=3"

        const val EXIT_CASE_EXPECTED =
            "Completed,Cancelled,Failure,Failure|Cancelled(exception=java.util.concurrent.CancellationException: c)"
    }
}
