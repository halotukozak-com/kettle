package dev.kettle.coroutines

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import dev.kettle.runtime.*
import dev.kettle.coroutines.TestCoroutines.*
import kotlinx.coroutines.{CoroutineScopeKt, JobKt}
import kotlinx.coroutines.flow.FlowKt

import java.util.concurrent.atomic.AtomicInteger
import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

// Purpose-built acceptance fixture, not a real library: a time-boxed real-library search (this phase's
// own research) found no small, real, permissively-licensed Kotlin library that naturally composes
// launch/async + Flow + cancellation in one realistic call path without pulling in additional,
// never-before-derived transitive dependencies -- matching v1.7's own SUSPEND-08 precedent (a
// purpose-built, honestly-labeled fixture is an accepted outcome, not a lesser one). Every mechanism this
// fixture exercises (FlowOperatorBlock, suspendThen, launch, collectFlow, Job.cancel) is a real,
// unmodified, already-proven Phases 65-68 symbol -- only the SCENARIO composing them is purpose-built.
class CoroutinesMilestoneAcceptanceTest:

  private def emitAll(collector: FlowCollector[Integer], values: List[Int])(using outer: Continuation[Unit])
      : Unit | CoroutineSuspended =
    values match
      case Nil => ()
      case v :: rest =>
        suspendThen[Unit, Unit](delay(5)) { _ =>
          suspendThen[Unit, Unit] {
            val step = summon[Continuation[Unit]]
            collector.emit(Integer.valueOf(v), step.asInstanceOf[Continuation[Any]]) match
              case CoroutineSuspended() => CoroutineSuspended.instance
              case _                    => ()
          } { _ => emitAll(collector, rest) }
        }

  @Test
  def `baseline -- a Scala-constructed Flow via FlowKt-flow delivers every value in order, no cancellation`()
      : Unit =
    val received = ListBuffer[Integer]()
    val builderBlock = FlowOperatorBlock[FlowCollector[Integer], Unit] { collector =>
      emitAll(collector, List(1, 2, 3))
    }
    val flow: Flow[Integer] = FlowKt.flow(builderBlock)
    val future = Future.fromSuspend[Unit](flow.collectFlow(v => received += v: Unit))
    Await.result(future, 5.seconds)
    assertEquals(List(1, 2, 3), received.toList.map(_.intValue()))

  @Test
  def `SC1 and SC2 -- a Scala-constructed Flow collected inside a launched child is genuinely cancelled mid-collection`()
      : Unit =
    val parentJob = JobKt.Job(null)
    val scope = CoroutineScopeKt.CoroutineScope(parentJob)
    val received = new AtomicInteger(0)
    val totalEmitted = 10000
    val builderBlock = FlowOperatorBlock[FlowCollector[Integer], Unit] { collector =>
      emitAll(collector, (1 to totalEmitted).toList)
    }
    val flow: Flow[Integer] = FlowKt.flow(builderBlock)
    val childJob = scope.launch() {
      flow.collectFlow(_ => received.incrementAndGet(): Unit)
    }
    Thread.sleep(40)
    parentJob.cancel()
    awaitCompletion(childJob)
    assertTrue(childJob.isCancelled)
    assertTrue(
      received.get() < totalEmitted,
      s"expected early termination well short of completion, received=${received.get()} of $totalEmitted",
    )
