package halotukozak.kettle.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.{Future, Promise}
import scala.concurrent.duration.DurationInt

// toSuspend is the mirror of Future.fromSuspend: it lets plain Scala code implement a derived suspend
// member by returning an existing Future instead of hand-writing raw CPS. Driven through Future.fromSuspend
// itself in every test below, the same ambient-Continuation-supplying mechanism FutureContinuationOutcomesTest
// exercises for real Kotlin suspend fixtures.
class ToSuspendTest:
  private def await[T](future: Future[T]): T =
    scala.concurrent.Await.result(future, 5.seconds)

  @Test
  def `completes synchronously from an already-successful Future`(): Unit =
    val future = Future.fromSuspend(Future.successful(42).toSuspend)
    assertTrue(future.isCompleted)
    assertEquals(42, await(future))

  @Test
  def `completes synchronously from an already-failed Future with the original exception`(): Unit =
    val boom = new RuntimeException("sync boom")
    val future = Future.fromSuspend(Future.failed[Int](boom).toSuspend)
    assertTrue(future.isCompleted)
    val thrown = assertThrows(classOf[RuntimeException], () => await(future))
    assertSame(boom, thrown)

  @Test
  def `suspends and resumes with success once the underlying Future later completes, on the completing thread`(): Unit = {
    val promise = Promise[Int]()
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend(promise.future.toSuspend)

    assertFalse(future.isCompleted)
    new Thread(() => {
      resumer.set(Thread.currentThread())
      promise.success(99)
      ()
    }).start()
    assertEquals(99, await(future))
    assertNotSame(Thread.currentThread(), resumer.get())
  }

  @Test
  def `suspends and resumes with failure once the underlying Future later fails, with the original exception`()
    : Unit = {
    val promise = Promise[Int]()
    val resumer = new AtomicReference[Thread]()
    val boom = new RuntimeException("async boom")
    val future = Future.fromSuspend(promise.future.toSuspend)

    assertFalse(future.isCompleted)
    new Thread(() => {
      resumer.set(Thread.currentThread())
      promise.failure(boom)
      ()
    }).start()
    val thrown = assertThrows(classOf[RuntimeException], () => await(future))
    assertSame(boom, thrown)
    assertNotSame(Thread.currentThread(), resumer.get())
  }
