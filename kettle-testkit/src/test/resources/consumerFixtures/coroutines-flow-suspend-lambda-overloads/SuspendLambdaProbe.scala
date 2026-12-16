package kettle.consumer.coroutines

import halotukozak.kettle.runtime.*
import kotlin.coroutines.Continuation
import kotlinx.coroutines.flow.{Flow, FlowCollector, filter, flowOf, map}

import scala.collection.mutable.ListBuffer
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object SuspendLambdaProbe:
  def run: String =
    val doubled: Flow[Int] = flowOf(1, 2, 3, 4).map(_ * 2)
    val evens: Flow[Int] = doubled.filter(_ % 4 == 0)
    val received = ListBuffer[Int]()
    val future = Future.fromSuspend[Unit]:
      evens.collect(new FlowCollector[Int]:
        override def emit(value: Int)(using Continuation[Unit]): Unit | CoroutineSuspended =
          received += value
          ())
    Await.result(future, 5.seconds)
    received.mkString(",")
