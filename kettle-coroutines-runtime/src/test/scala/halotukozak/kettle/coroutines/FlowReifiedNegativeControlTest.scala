package halotukozak.kettle.coroutines

import halotukozak.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.io.File
import java.nio.file.{Files, Path}
import java.util.Collections
import scala.jdk.CollectionConverters.*

class FlowReifiedNegativeControlTest:

  private def testClasspath: java.util.List[Path] =
    System
      .getProperty("kettle.coroutines.testClasspath")
      .split(File.pathSeparator)
      .filter(_.nonEmpty)
      .map(s => Path.of(s))
      .toList
      .asJava

  @Test
  def `FlowKt filterIsInstance's 0-arg reified overload is unreachable from Scala source`(): Unit =
    val outDir = Files.createTempDirectory("flow-reified-probe-out")
    val source =
      """object Probe:
        |  def run(flow: kotlinx.coroutines.flow.Flow[?]): Unit =
        |    kotlinx.coroutines.flow.FlowKt.filterIsInstance(flow)
        |    ()
        |""".stripMargin
    val result = ScalaOracle.INSTANCE.compile(
      Collections.singletonMap("Probe.scala", source),
      outDir,
      testClasspath,
      Collections.emptyList(),
    )
    assertFalse(result.getSuccess, s"expected a compile error, got clean output:\n${result.getOutput}")
    assertTrue(result.getOutput.contains("not enough arguments"), result.getOutput)
