package halotukozak.kettle.coroutines

import halotukozak.kettle.runtime.{foreach as _, *}
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.JobKt
import kotlinx.coroutines.flow.{Flow, FlowCollector, FlowKt}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util.concurrent.atomic.AtomicInteger
import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

class FlowOpsTest:

  @Test
  def `collectAll gathers every element into a Scala List`(): Unit =
    val flow: Flow[Int] = FlowKt.flowOf(1, 2, 3)
    val result = Await.result(Future.fromSuspend[List[Int]](flow.collectAll), 5.seconds)
    assertEquals(List(1, 2, 3), result)

  @Test
  def `collectAll on an empty flow returns Nil`(): Unit =
    val flow: Flow[Int] = FlowKt.emptyFlow()
    val result = Await.result(Future.fromSuspend[List[Int]](flow.collectAll), 5.seconds)
    assertEquals(Nil, result)

  @Test
  def `foreach sees every element in order`(): Unit =
    val flow: Flow[Int] = FlowKt.flowOf(1, 2, 3)
    val seen = ListBuffer[Int]()
    Await.result(Future.fromSuspend[Unit](flow.foreach(v => seen += v)), 5.seconds)
    assertEquals(List(1, 2, 3), seen.toList)

  @Test
  def `fold accumulates across the flow`(): Unit =
    val flow: Flow[Int] = FlowKt.flowOf(1, 2, 3, 4)
    val result = Await.result(Future.fromSuspend[Int](flow.fold(0)((acc, v) => acc + v)), 5.seconds)
    assertEquals(10, result)

  @Test
  def `an exception thrown by the body surfaces as a failed Future`(): Unit =
    val flow: Flow[Int] = FlowKt.flowOf(1, 2, 3)
    val future = Future.fromSuspend[Unit](flow.foreach(_ => throw new IllegalStateException("boom")))
    val failure = assertThrows(classOf[IllegalStateException], () => Await.result(future, 5.seconds))
    assertEquals("boom", failure.getMessage)

  @Test
  def `cancelling the enclosing job stops the terminal operation`(): Unit =
    val job = JobKt.Job(null)
    given CoroutineContext = job
    val source = new java.util.ArrayList[Int]()
    (1 to 1000).foreach(i => source.add(i))
    val flow: Flow[Int] = FlowKt.cancellable(FlowKt.asFlow(source))
    val emitted = AtomicInteger(0)
    val future = Future.fromSuspend[Unit](flow.foreach { v =>
      emitted.incrementAndGet()
      if v == 3 then job.cancel(null)
    })
    assertThrows(classOf[java.util.concurrent.CancellationException], () => Await.result(future, 5.seconds))
    assertEquals(3, emitted.get())
