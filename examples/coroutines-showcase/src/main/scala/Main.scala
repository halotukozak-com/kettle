package kettle.coroutines.showcase

import halotukozak.kettle.runtime.{fromSuspend, suspend, CoroutineSuspended}
import kotlin.coroutines.Continuation
import kotlinx.coroutines.{CompletableDeferredKt, Dispatchers, JobKt}
import kotlinx.coroutines.flow.{Flow, FlowCollector, FlowKt}

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

// A real, published Kotlin library (kotlinx-coroutines-core, straight from Maven Central) substituted with
// a Kettle-derived, TASTY-carrying jar by the one addSbtPlugin line in project/plugins.sbt -- same mechanism
// as ../consumer-showcase's Arrow/http4k/kotlinx-datetime/OkHttp, applied to a library built almost entirely
// on `suspend fun`.
object Main:

  private final class RecordingCollector[T](received: ListBuffer[T]) extends FlowCollector[T]:
    override def emit(value: T)(using Continuation[Unit]): Unit | CoroutineSuspended =
      received += value
      ()

  def main(args: Array[String]): Unit = {
    println("=== Job / Dispatchers: plain derived types, no suspend involved ===")
    val job = JobKt.Job(null)
    println(s"job.isActive = ${job.isActive}")
    job.complete()
    println(s"job.isCompleted after complete() = ${job.isCompleted}")
    println(s"Dispatchers.Default = ${Dispatchers.Default}")
    println(s"Dispatchers.IO = ${Dispatchers.IO}")

    println("\n=== Deferred: a value produced elsewhere, read back ===")
    val deferred = CompletableDeferredKt.CompletableDeferred("done")
    println(s"deferred.isCompleted = ${deferred.isCompleted}")
    println(s"deferred.getCompleted() = ${deferred.getCompleted()}")

    println("\n=== Flow.onEach + a real suspend-shaped FlowCollector, bridged from plain Scala ===")
    val flow: Flow[Integer] = FlowKt.flowOf(1, 2, 3)
    val seen = ListBuffer[Int]()
    // suspend[T,R] builds the raw Function2 CPS shape FlowKt.onEach's `action` parameter expects -- a
    // Scala function becomes a real Kotlin suspend lambda, with no cast needed at this call site (the
    // bridge's own return type already carries the matching contravariant wildcard bounds).
    val decorated: Flow[Integer] = FlowKt.onEach(
      flow,
      suspend[Integer, kotlin.Unit] { v =>
        seen += v.intValue()
        kotlin.Unit.INSTANCE
      },
    )

    val received = ListBuffer[Integer]()
    // Future.fromSuspend drives a raw CPS call from plain Scala code, completing a real scala.concurrent.Future
    // either synchronously or via a later resumeWith -- the one place a Scala caller crosses INTO a real
    // suspend call chain. decorated.collect(...) is itself a derived suspend member; its trailing Continuation
    // resolves from fromSuspend's own ambient one.
    val future = Future.fromSuspend[Unit]:
      decorated.collect(RecordingCollector(received))

    Await.result(future, 5.seconds)
    println(s"onEach observed: ${seen.toList}")
    println(s"collected:        ${received.toList.map(_.intValue())}")

    println("\nDone.")
  }
