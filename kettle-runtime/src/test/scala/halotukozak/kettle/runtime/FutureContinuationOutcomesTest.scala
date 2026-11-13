package halotukozak.kettle.runtime

import halotukozak.kettle.runtime.fixture.SuspendFixtureKt
import kotlin.coroutines.{Continuation, EmptyCoroutineContext}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt
import scala.util.Success

// SC3: each real CPS outcome gets its own dedicated test, against the compiled fixtures from 50-02.
class FutureContinuationOutcomesTest:
  private def await[T](future: scala.concurrent.Future[T]): T =
    scala.concurrent.Await.result(future, 5.seconds)

  // Reads the raw stored value through a Future[Any]-typed expression. Reading it through a Unit-typed
  // expression instead would let Scala's own Unit-adaptation silently substitute BoxedUnit.UNIT regardless
  // of what object is actually stored, producing a false green.
  private def rawValue(future: Future[?]): Any =
    scala.concurrent.Await.ready(future, 5.seconds)
    (future: Future[Any]).value.get.get

  @Test
  def `implements the real kotlin Continuation interface`(): Unit =
    assertTrue(classOf[Continuation[Any]].isAssignableFrom(classOf[FutureContinuation[Any]]))
    assertSame(EmptyCoroutineContext, new FutureContinuation[Int]().context)

  @Test
  def `synchronous success completes before fromSuspend returns`(): Unit = {
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt.syncSuccess(41, c).asInstanceOf[Integer | CoroutineSuspended]

    assertTrue(future.isCompleted)
    val result: Int = await[Integer](future)
    assertEquals(42, result)
  }

  @Test
  def `synchronous throw fails the future with the original exception`(): Unit = {
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt.syncThrow(c).asInstanceOf[Integer | CoroutineSuspended]

    assertTrue(future.isCompleted)
    val thrown = assertThrows(classOf[IllegalStateException], () => await(future))
    assertEquals("boom", thrown.getMessage)
  }

  @Test
  def `suspension then success on another thread`(): Unit = {
    val gate = new CountDownLatch(1)
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt.asyncSuccess(42, gate, resumer, c).asInstanceOf[Integer | CoroutineSuspended]

    assertFalse(future.isCompleted)
    gate.countDown()
    val result: Int = await[Integer](future)
    assertEquals(84, result)
    assertNotSame(Thread.currentThread(), resumer.get())
  }

  @Test
  def `suspension then failure on another thread`(): Unit = {
    val gate = new CountDownLatch(1)
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt.asyncFailure(gate, resumer, c).asInstanceOf[Integer | CoroutineSuspended]

    assertFalse(future.isCompleted)
    gate.countDown()
    val thrown = assertThrows(classOf[RuntimeException], () => await(future))
    assertEquals("async boom", thrown.getMessage)
    assertNotSame(Thread.currentThread(), resumer.get())
  }

  @Test
  def `synchronous crash under a Result-declared return type still fails the future`(): Unit = {
    val future = Future.fromSuspend[kotlin.Result[Integer]]: c ?=>
      SuspendFixtureKt.resultCrashSync(c).asInstanceOf[kotlin.Result[Integer] | CoroutineSuspended]

    assertTrue(future.isCompleted)
    val thrown = assertThrows(classOf[IllegalStateException], () => await(future))
    assertEquals("sync result crash", thrown.getMessage)
  }

  @Test
  def `suspension then crash on another thread under a Result-declared return type still fails the future`(): Unit = {
    val gate = new CountDownLatch(1)
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend[kotlin.Result[Integer]]: c ?=>
      SuspendFixtureKt.resultCrashAsync(gate, resumer, c).asInstanceOf[kotlin.Result[Integer] | CoroutineSuspended]

    assertFalse(future.isCompleted)
    gate.countDown()
    val thrown = assertThrows(classOf[RuntimeException], () => await(future))
    assertEquals("async result crash", thrown.getMessage)
    assertNotSame(Thread.currentThread(), resumer.get())
  }

  @Test
  def `synchronous Unit success resumes with Scala's unit singleton, not kotlin Unit`(): Unit = {
    val future = Future.fromSuspend[kotlin.Unit.type]: c ?=>
      SuspendFixtureKt
        .syncUnit(c.asInstanceOf[kotlin.coroutines.Continuation[Any]])
        .asInstanceOf[kotlin.Unit.type | CoroutineSuspended]

    assertTrue(future.isCompleted)
    val raw = rawValue(future)
    assertSame(scala.runtime.BoxedUnit.UNIT, raw)
    assertNotSame(kotlin.Unit, raw)
  }

  @Test
  def `suspended Unit success resumed on another thread resumes with Scala's unit singleton`(): Unit = {
    val gate = new CountDownLatch(1)
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend[kotlin.Unit.type]: c ?=>
      SuspendFixtureKt
        .asyncUnit(gate, resumer, c.asInstanceOf[kotlin.coroutines.Continuation[Any]])
        .asInstanceOf[kotlin.Unit.type | CoroutineSuspended]

    assertFalse(future.isCompleted)
    gate.countDown()
    val raw = rawValue(future)
    assertSame(scala.runtime.BoxedUnit.UNIT, raw)
    assertNotSame(kotlin.Unit, raw)
    assertNotSame(Thread.currentThread(), resumer.get())
  }

  @Test
  def `only the kotlin Unit singleton itself is converted, not a value that merely equals it`(): Unit =
    object alwaysEqual:
      override def equals(other: Any): Boolean = true
      override def hashCode: Int = 0
    val continuation = new FutureContinuation[Any]()
    continuation.complete(Success(alwaysEqual))
    assertSame(alwaysEqual, rawValue(continuation.future))
