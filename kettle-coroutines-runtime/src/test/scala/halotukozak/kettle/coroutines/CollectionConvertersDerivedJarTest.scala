package halotukozak.kettle.coroutines

import halotukozak.kettle.runtime.*
import halotukozak.kettle.testkit.ScalaOracle
import kotlin.coroutines.Continuation
import kotlinx.coroutines.flow.{Flow, FlowKt}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.io.File
import java.nio.file.{Files, Path}
import java.util.Collections
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*

class CollectionConvertersDerivedJarTest:

  private def testClasspath: java.util.List[Path] =
    System
      .getProperty("kettle.coroutines.testClasspath")
      .split(File.pathSeparator)
      .filter(_.nonEmpty)
      .map(s => Path.of(s))
      .toList
      .asJava

  private def compile(source: String) =
    ScalaOracle.INSTANCE.compile(
      Collections.singletonMap("Probe.scala", source),
      Files.createTempDirectory("collections-probe-out"),
      testClasspath,
      Collections.emptyList(),
    )

  @Test
  def `a Scala List converts to a java List the derived API accepts and the derived result converts back`(): Unit =
    val flow: Flow[Int] = FlowKt.asFlow(List(1, 2, 3).toKotlinList)
    val collected = Await.result(
      Future.fromSuspend[java.util.List[? <: Int]](
        FlowKt
          .toList(flow, new java.util.ArrayList[Int](), summon[Continuation[java.util.List[? <: Int]]])
          .asInstanceOf[java.util.List[? <: Int] | CoroutineSuspended]
      ),
      5.seconds,
    )
    assertEquals(List(1, 2, 3), collected.toScalaList)

  @Test
  def `without the opt-in import a java List does not convert to a Scala List implicitly`(): Unit =
    val result = compile(
      """import halotukozak.kettle.runtime.*
        |object Probe:
        |  def take(xs: List[Int]): Int = xs.size
        |  def run(j: java.util.List[Int]): Int = take(j)
        |""".stripMargin
    )
    assertFalse(result.getSuccess, s"expected a compile error, got clean output:\n${result.getOutput}")

  @Test
  def `with the opt-in import a java List converts to a Scala List implicitly`(): Unit =
    val result = compile(
      """import halotukozak.kettle.runtime.*
        |import halotukozak.kettle.runtime.collections.given
        |import scala.language.implicitConversions
        |object Probe:
        |  def take(xs: List[Int]): Int = xs.size
        |  def run(j: java.util.List[Int]): Int = take(j)
        |""".stripMargin
    )
    assertTrue(result.getSuccess, result.getOutput)
