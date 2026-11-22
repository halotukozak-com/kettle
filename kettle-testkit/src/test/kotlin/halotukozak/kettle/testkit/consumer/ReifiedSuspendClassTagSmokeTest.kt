package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private val moduleFiles: List<Path> = System
    .getProperty("kettle.arrowCensus.arrow-resilience.files")
    .split(File.pathSeparatorChar)
    .filter { it.isNotBlank() }
    .map { Path.of(it) }

private val resilienceJar: Path = moduleFiles.single { it.fileName.toString().startsWith("arrow-resilience-jvm-") }

private val siblings: List<Path> = moduleFiles.filter { it != resilienceJar }

private val kettleRuntimeJar: Path = Path.of(
    Class
        .forName("halotukozak.kettle.runtime.FutureContinuation")
        .protectionDomain.codeSource.location
        .toURI(),
)

private val derived: DerivedJarResult by lazy {
    val work = Files.createTempDirectory("kettle-suspend-classtag-smoke")
    Runtime.getRuntime().addShutdownHook(Thread { work.toFile().deleteRecursively() })
    val assembled = DerivedJarAssembler.assemble(
        plainJar = resilienceJar,
        classpath = siblings + listOf(kettleRuntimeJar),
        workRoot = work.resolve("work"),
        outJar = work.resolve("arrow-resilience-derived.jar"),
    )
    DerivedJarResult(assembled.jar, assembled.skipped, siblings + listOf(kettleRuntimeJar))
}

// The jar's one unrelated skip (an operator the real class does not declare) must not stop the round trip below.
// `Future.fromSuspend` also needs the Scala-side kotlin.coroutines classes of the derived stdlib at run time.
private val derivedStdlibJar: Path = Path.of(
    System
        .getProperty("java.class.path")
        .split(File.pathSeparator)
        .single { Path.of(it).fileName.toString() == "kotlin-stdlib-derived.jar" },
)

private val derivedWithoutUnrelatedSkips: DerivedJarResult by lazy {
    derived.copy(skipped = [], extraRuntimeJars = derived.extraRuntimeJars + listOf(derivedStdlibJar))
}

/**
 * The reified `retry` functions of arrow-resilience are suspend functions whose host is a tail forwarder to a
 * non-reified overload. In the derived jar they take a trailing `using ClassTag` after the `Continuation`. Each
 * is called here from Scala through the suspend bridge, against the real arrow-resilience jar on a real JVM:
 * a failure of the tagged type is retried under the schedule, a failure of another type is not.
 */
class ReifiedSuspendClassTagSmokeTest {
    @Test
    fun `the derived jar carries the three suspend retry variants`() {
        val variants = ClassTagVariantScan.variants(derived.derivedJar)
        variants shouldEqual listOf(
            "Flow\$package\$.retry",
            "Schedule\$package\$.retryOrElse",
            "Schedule\$package\$.retryOrElseEither",
        )
    }

    @Test
    fun `retry runs from a Scala caller and honours the type tag`(
        @TempDir tmp: Path,
    ) {
        val source = """
            |package kettle.smoke.suspendtag
            |
            |import arrow.resilience.{Schedule, retry}
            |import halotukozak.kettle.runtime.fromSuspend
            |import kotlin.coroutines.Continuation
            |import scala.concurrent.{Await, Future}
            |import scala.concurrent.duration.DurationInt
            |import scala.reflect.ClassTag
            |
            |object SuspendRetry {
            |  private def attempt[E <: Throwable: ClassTag](error: Throwable): String = {
            |    var calls = 0
            |    val action: kotlin.jvm.functions.Function1[Continuation[String], Object] = _ => {
            |      calls += 1
            |      throw error
            |    }
            |    val outcome =
            |      try Await.result(Future.fromSuspend(retry[E, String](Schedule.recurs[E](2L).asInstanceOf[Schedule[E, Object]])(action)), 10.seconds)
            |      catch case t: Exception => t.getClass.getSimpleName
            |    outcome + "/" + calls
            |  }
            |
            |  def run(): String =
            |    attempt[IllegalStateException](new IllegalStateException("x")) + "," +
            |      attempt[IllegalStateException](new IllegalArgumentException("y"))
            |}
        """.trimMargin()
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("SuspendRetry.scala" to source),
            tmp.resolve("out"),
            derivedWithoutUnrelatedSkips,
            "kettle.smoke.suspendtag.SuspendRetry",
            "run",
            "IllegalStateException/3,IllegalArgumentException/1",
        )
        value shouldEqual "IllegalStateException/3,IllegalArgumentException/1"
    }

    @Test
    fun `retryOrElse runs from a Scala caller and falls back only for the tagged type`(
        @TempDir tmp: Path,
    ) {
        val source = """
            |package kettle.smoke.suspendtag
            |
            |import arrow.resilience.{Schedule, retryOrElse}
            |import halotukozak.kettle.runtime.fromSuspend
            |import kotlin.coroutines.Continuation
            |import scala.concurrent.{Await, Future}
            |import scala.concurrent.duration.DurationInt
            |import scala.reflect.ClassTag
            |
            |object SuspendRetryOrElse {
            |  private def attempt[E <: Throwable: ClassTag](error: Throwable): String = {
            |    var calls = 0
            |    val action: kotlin.jvm.functions.Function1[Continuation[String], Object] = _ => {
            |      calls += 1
            |      throw error
            |    }
            |    val orElse: kotlin.jvm.functions.Function3[Throwable, Object, Continuation[String], Object] =
            |      (t, _, _) => "fallback " + t.getClass.getSimpleName
            |    val schedule = Schedule.recurs[E](2L).asInstanceOf[Schedule[E, Object]]
            |    val outcome =
            |      try Await.result(Future.fromSuspend(retryOrElse[E, String, Object](schedule)(action, orElse)), 10.seconds)
            |      catch case t: Exception => t.getClass.getSimpleName
            |    outcome + "/" + calls
            |  }
            |
            |  def run(): String =
            |    attempt[IllegalStateException](new IllegalStateException("x")) + "," +
            |      attempt[IllegalStateException](new IllegalArgumentException("y"))
            |}
        """.trimMargin()
        val expected = "fallback IllegalStateException/3,IllegalArgumentException/1"
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("SuspendRetryOrElse.scala" to source),
            tmp.resolve("out"),
            derivedWithoutUnrelatedSkips,
            "kettle.smoke.suspendtag.SuspendRetryOrElse",
            "run",
            expected,
        )
        value shouldEqual expected
    }
}
