package halotukozak.kettle.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.nio.file.{Files, Paths}
import scala.jdk.CollectionConverters.*

// Every stdlib member Kettle declares but cannot back with a JVM method is skipped with a reason, and a Scala call to
// it compiles and then throws NoSuchMethodError. The skips are pinned so that a new one is a failing test to triage,
// not a line in a report nobody reads. Regenerate the file with -Dkettle.updateKnownSkips=true after a skip is fixed.
class DerivedStdlibSkipsTest:
  private val skipPrefix = "Kettle: skipped kettle: "

  @Test
  def `the stdlib skips are exactly the known ones`(): Unit =
    val report = Paths.get(System.getProperty("kettle.runtime.derivationReport"))
    val actual = Files
      .readAllLines(report)
      .asScala
      .toList
      .filter(_.startsWith(skipPrefix))
      .map(_.stripPrefix(skipPrefix).takeWhile(_ != ','))
      .map(_.take(240))
      .distinct
      .sorted
    val known = Paths.get(System.getProperty("kettle.runtime.knownSkips"))
    if System.getProperty("kettle.updateKnownSkips") == "true" then Files.write(known, actual.asJava)
    else
      val expected = Files.readAllLines(known).asScala.toList
      assertEquals(
        expected.mkString("\n"),
        actual.mkString("\n"),
        "a stdlib member lost or gained its JVM backing; fix it or update known-skips.txt",
      )
