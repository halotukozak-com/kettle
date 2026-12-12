package halotukozak.kettle.coroutines

import halotukozak.kettle.coroutines.fixture.UnitFixture
import halotukozak.kettle.runtime.*
import halotukozak.kettle.testkit.ScalaOracle
import kotlinx.coroutines.flow.{Flow, FlowKt}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.io.File
import java.nio.file.{Files, Path}
import java.util.Collections
import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*
import scala.jdk.CollectionConverters.*
import scala.language.implicitConversions

// Uses the opt-in conversion on classfile-read signatures: UnitFixture is compiled Kotlin, so its signatures say
// the class type kotlin.Unit.
class UnitConversionTest:

  private def testClasspath: java.util.List[Path] =
    System
      .getProperty("kettle.coroutines.rawViewClasspath")
      .split(File.pathSeparator)
      .filter(_.nonEmpty)
      .map(s => Path.of(s))
      .toList
      .asJava

  private def compile(source: String) =
    ScalaOracle.INSTANCE.compile(
      Collections.singletonMap("Probe.scala", source),
      Files.createTempDirectory("unit-probe-out"),
      testClasspath,
      Collections.emptyList(),
    )

  @Test
  def `a Scala unit value converts to the kotlin Unit singleton`(): Unit =
    val converted: kotlin.Unit = ()
    assertSame(kotlin.Unit.INSTANCE, converted)

  @Test
  def `a Scala lambda ending in unit is accepted as a Function1 returning kotlin Unit`(): Unit =
    val seen = ListBuffer[String]()
    val returnedSingleton = UnitFixture().run(
      "a",
      (s: String) => {
        seen += s
        ()
      },
    )
    assertTrue(returnedSingleton)
    assertEquals(List("a"), seen.toList)

  @Test
  def `a kotlin Unit parameter accepts a Scala unit`(): Unit =
    val fixture = UnitFixture()
    assertTrue(fixture.isUnitSingleton(()))

  @Test
  def `T = Unit sees the kotlin Unit singleton on the Kotlin side when the type argument is kotlin Unit`(): Unit =
    val fixture = UnitFixture()
    assertSame(kotlin.Unit.INSTANCE, fixture.echo[kotlin.Unit](()))
    assertTrue(fixture.echoIsUnit(()))

  @Test
  def `an inferred T = scala Unit reaches Kotlin as BoxedUnit, not the kotlin Unit singleton`(): Unit =
    // Documents the runtime risk: the conversion does not fire here because the target type is the type variable T.
    val echoed: Any = UnitFixture().echo(())
    assertSame(scala.runtime.BoxedUnit.UNIT, echoed)

  @Test
  def `suspend bridges a Scala function ending in unit into the derived FlowKt onEach`(): Unit =
    val flow: Flow[Int] = FlowKt.flowOf(1, 2, 3)
    val seen = ListBuffer[Int]()
    val decorated: Flow[Int] = FlowKt.onEach(
      flow,
      suspend[Int, kotlin.Unit] { v =>
        seen += v
        ()
      },
    )
    Await.result(Future.fromSuspend[List[Int]](decorated.collectAll), 5.seconds)
    assertEquals(List(1, 2, 3), seen.toList)

  @Test
  def `without the import a Scala unit does not convert to kotlin Unit`(): Unit =
    val result = compile(
      """object Probe:
        |  val x: kotlin.Unit = ()
        |""".stripMargin,
    )
    assertFalse(result.getSuccess, s"expected a compile error, got clean output:\n${result.getOutput}")

  @Test
  def `with the runtime conversions also in scope a Scala unit converts to kotlin Unit unambiguously`(): Unit =
    val result = compile(
      """import halotukozak.kettle.runtime.*
        |import halotukozak.kettle.coroutines.*
        |import scala.language.implicitConversions
        |object Probe:
        |  def take(u: kotlin.Unit): kotlin.Unit = u
        |  val x: kotlin.Unit = take(())
        |  val same: Boolean = x eq kotlin.Unit.INSTANCE
        |""".stripMargin,
    )
    assertTrue(result.getSuccess, result.getOutput)

  @Test
  def `with the import a Scala unit converts to kotlin Unit in a standalone compile`(): Unit =
    val result = compile(
      """import halotukozak.kettle.coroutines.*
        |import scala.language.implicitConversions
        |object Probe:
        |  val x: kotlin.Unit = ()
        |""".stripMargin,
    )
    assertTrue(result.getSuccess, result.getOutput)
