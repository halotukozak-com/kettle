package kettle.consumer.coroutines

import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation
import kotlinx.coroutines.flow.{Flow, FlowCollector, flowOf, onEach}

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object OnEachSuspendProbe:
  def run: String =
    val seen = ListBuffer[Int]()
    val decorated: Flow[Int] = flowOf(1, 2, 3).onEach(suspend { (v: Int) =>
      seen += v
      ()
    })
    val received = ListBuffer[Int]()
    val future = Future.fromSuspend[Unit]:
      decorated.collect(new FlowCollector[Int]:
        override def emit(value: Int)(using Continuation[Unit]): Unit | CoroutineSuspended =
          received += value
          ())
    Await.result(future, 5.seconds)
    seen.mkString(",") + "|" + received.mkString(",")
