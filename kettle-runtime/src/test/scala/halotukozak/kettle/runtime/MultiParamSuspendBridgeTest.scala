package halotukozak.kettle.runtime

import halotukozak.kettle.runtime.fixture.SuspendFixtureKt
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.atomic.AtomicReference
import scala.concurrent.{Future, Promise}
import scala.concurrent.duration.DurationInt

// suspend2/suspend3 are suspend[T,R]'s own bridge mechanism extended to two/three value parameters --
// the real Function3/Function4 CPS shape kotlinc compiles for e.g. FlowKt.scan's accumulator or a
// 3-flow Flow.combine's transform. SuspendFixtureKt.callSuspend2/callSuspend3 are real Kotlin suspend
// higher-order functions with that exact parameter shape.
class MultiParamSuspendBridgeTest:
  private def await[T](future: Future[T]): T =
    scala.concurrent.Await.result(future, 5.seconds)

  @Test
  def `suspend2 bridges a two-value-parameter suspend lambda to a real Function3 call site`(): Unit = {
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt
        .callSuspend2(3, 4, suspend2[Integer, Integer, Integer]((a, b) => a.intValue() + b.intValue()), c)
        .asInstanceOf[Integer | CoroutineSuspended]

    assertTrue(future.isCompleted)
    assertEquals(7, await[Integer](future))
  }

  @Test
  def `suspend3 bridges a three-value-parameter suspend lambda to a real Function4 call site`(): Unit = {
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt
        .callSuspend3(
          3,
          4,
          5,
          suspend3[Integer, Integer, Integer, Integer]((a, b, c) => a.intValue() + b.intValue() + c.intValue()),
          c,
        )
        .asInstanceOf[Integer | CoroutineSuspended]

    assertTrue(future.isCompleted)
    assertEquals(12, await[Integer](future))
  }

  @Test
  def `a suspend2 block that genuinely suspends still resumes correctly, on the completing thread`(): Unit = {
    val promise = Promise[Integer]()
    val resumer = new AtomicReference[Thread]()
    val future = Future.fromSuspend[Integer]: c ?=>
      SuspendFixtureKt
        .callSuspend2(0, 0, suspend2[Integer, Integer, Integer]((_, _) => promise.future.toSuspend), c)
        .asInstanceOf[Integer | CoroutineSuspended]

    assertFalse(future.isCompleted)
    new Thread(() => {
      resumer.set(Thread.currentThread())
      promise.success(55)
      ()
    }).start()
    assertEquals(55, await[Integer](future))
    assertNotSame(Thread.currentThread(), resumer.get())
  }
