package halotukozak.kettle.runtime

import halotukozak.kettle.runtime.fixture.{ResultFixtureKt, ResultSink}

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import scala.util.{Failure, Success}

class ResultTest:
  private val boom = new IllegalStateException("boom")

  @Test
  def `a success reads as its bare value`(): Unit =
    val result = Result.success(1)
    assertTrue(result.isSuccess)
    assertFalse(result.isFailure)
    assertNull(result.exceptionOrNull)
    assertEquals(1, result.getOrThrow)
    assertEquals(Success(1), result.toTry)
    assertEquals(Right(1), result.toEither)

  @Test
  def `a failure reads as its exception`(): Unit =
    val result = Result.failure[Int](boom)
    assertTrue(result.isFailure)
    assertFalse(result.isSuccess)
    assertSame(boom, result.exceptionOrNull)
    assertSame(boom, assertThrows(classOf[IllegalStateException], () => { result.getOrThrow; () }))
    assertEquals(Failure(boom), result.toTry)
    assertEquals(Left(boom), result.toEither)

  @Test
  def `a null value of a nullable type is a success`(): Unit =
    val result = Result.success[String | Null](null)
    assertTrue(result.isSuccess)
    assertEquals(Success(null), result.toTry)

  @Test
  def `fromTry keeps both outcomes`(): Unit =
    assertEquals(Success("x"), Result.fromTry(Success("x")).toTry)
    assertEquals(Failure(boom), Result.fromTry(Failure(boom)).toTry)

  @Test
  def `wrap unboxes a boxed kotlin Result`(): Unit =
    assertEquals(Success(7), Result.wrap(boxed(ResultFixtureKt.boxedSuccess(7))).toTry)
    assertEquals(Failure(boom), Result.wrap(boxed(ResultFixtureKt.boxedFailure(boom))).toTry)

  @Test
  def `box round-trips through wrap`(): Unit =
    assertEquals(Success(7), Result.wrap(Result.box(Result.success(7))).toTry)
    assertEquals(Failure(boom), Result.wrap(Result.box(Result.failure[Int](boom))).toTry)

  @Test
  def `a boxed Result held as the successful value stays boxed`(): Unit =
    val inner = ResultFixtureKt.boxedSuccess(7)
    assertSame(inner, Result.success(inner).getOrThrow)

  private def boxed(result: Object): kotlin.Result[Int] = result.asInstanceOf[kotlin.Result[Int]]

  private trait Signatures:
    def text(result: Result[String]): Unit
    def number(result: Result[Int]): Unit
    def boxed(result: Result[java.lang.Long]): Unit

  @Test
  def `erases to Object whatever the value type`(): Unit =
    val erased = classOf[Signatures].getDeclaredMethods.flatMap(_.getParameterTypes).distinct
    assertEquals(List[Class[?]](classOf[Object]), erased.toList)

  @Test
  def `a Scala lambda receives the raw value Kotlin passes`(): Unit =
    var received = Result.success(0)
    val sink: ResultSink = raw => received = raw.asInstanceOf[Result[Int]]
    ResultFixtureKt.deliver(5, null, sink)
    assertEquals(Success(5), received.toTry)
    ResultFixtureKt.deliver(5, boom, sink)
    assertEquals(Failure(boom), received.toTry)

  @Test
  def `Kotlin reads the value Scala passes`(): Unit =
    def describe(result: Result[Int]): String = ResultFixtureKt.getDescriber.describe(result.asInstanceOf[Object])
    assertEquals("Success(5)", describe(Result.success(5)))
    assertEquals(s"Failure($boom)", describe(Result.failure(boom)))
    assertEquals("Success(7)", describe(Result.wrap(boxed(ResultFixtureKt.boxedSuccess(7)))))
